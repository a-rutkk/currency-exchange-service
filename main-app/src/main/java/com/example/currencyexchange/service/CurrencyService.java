package com.example.currencyexchange.service;

import com.example.currencyexchange.dto.CurrencyDto;
import com.example.currencyexchange.dto.ExchangeRateDto;
import com.example.currencyexchange.dto.TrendDto;
import com.example.currencyexchange.exception.CurrencyNotFoundException;
import com.example.currencyexchange.exception.ExchangeRateNotFoundException;
import com.example.currencyexchange.exception.InvalidPeriodException;
import com.example.currencyexchange.model.Currency;
import com.example.currencyexchange.model.ExchangeRate;
import com.example.currencyexchange.repository.CurrencyRepository;
import com.example.currencyexchange.repository.ExchangeRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Service for currency operations.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CurrencyService {

    private final CurrencyRepository currencyRepository;
    private final ExchangeRateRepository exchangeRateRepository;
    private final RedisCacheService redisCacheService;
    
    private static final Pattern PERIOD_PATTERN = Pattern.compile("^(\\d+)([HDMY])$");

    @Transactional(readOnly = true)
    public List<CurrencyDto> getAllCurrencies() {
        return currencyRepository.findByActiveTrue().stream()
            .map(c -> new CurrencyDto(c.getCode(), c.getActive()))
            .collect(Collectors.toList());
    }

    @Transactional
    public CurrencyDto addCurrency(String code) {
        if (currencyRepository.existsByCode(code)) {
            throw new IllegalArgumentException("Currency already exists: " + code);
        }
        
        Currency currency = Currency.builder()
            .code(code.toUpperCase())
            .active(true)
            .build();
        
        currency = currencyRepository.save(currency);
        log.info("Added currency: {}", code);
        
        return new CurrencyDto(currency.getCode(), currency.getActive());
    }

    @Transactional(readOnly = true)
    public ExchangeRateDto getExchangeRate(String from, String to, BigDecimal amount) {
        // Try direct rate
        Optional<BigDecimal> directRate = redisCacheService.getRate(from, to);
        
        BigDecimal rate;
        if (directRate.isPresent()) {
            rate = directRate.get();
        } else {
            // Try inverse rate (e.g., EUR->USD if USD->EUR exists)
            Optional<BigDecimal> inverseRate = redisCacheService.getRate(to, from);
            if (inverseRate.isPresent()) {
                rate = BigDecimal.ONE.divide(inverseRate.get(), 6, RoundingMode.HALF_UP);
                log.debug("Using inverse rate for {} to {}", from, to);
            } else {
                // Try cross-rate through USD
                rate = calculateCrossRate(from, to)
                    .orElseThrow(() -> new ExchangeRateNotFoundException(
                        "Exchange rate not found for " + from + " to " + to));
                log.debug("Using cross rate for {} to {}", from, to);
            }
        }
        
        BigDecimal result = rate.multiply(amount).setScale(2, RoundingMode.HALF_UP);
        
        return ExchangeRateDto.builder()
            .from(from)
            .to(to)
            .rate(rate)
            .amount(amount)
            .result(result)
            .build();
    }
    
    private Optional<BigDecimal> calculateCrossRate(String from, String to) {
        // Try through USD: from->USD->to or to->USD->from
        Optional<BigDecimal> fromToUsd = redisCacheService.getRate(from, "USD");
        Optional<BigDecimal> usdToTarget = redisCacheService.getRate("USD", to);
        
        if (fromToUsd.isPresent() && usdToTarget.isPresent()) {
            return Optional.of(fromToUsd.get().multiply(usdToTarget.get())
                .setScale(6, RoundingMode.HALF_UP));
        }
        
        // Try inverse: USD->from and USD->to
        Optional<BigDecimal> usdToFrom = redisCacheService.getRate("USD", from);
        Optional<BigDecimal> usdToTo = redisCacheService.getRate("USD", to);
        
        if (usdToFrom.isPresent() && usdToTo.isPresent()) {
            return Optional.of(usdToTo.get().divide(usdToFrom.get(), 6, RoundingMode.HALF_UP));
        }
        
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public TrendDto getTrend(String from, String to, String period) {
        Currency fromCurrency = currencyRepository.findByCode(from)
            .orElseThrow(() -> new CurrencyNotFoundException("Currency not found: " + from));
        Currency toCurrency = currencyRepository.findByCode(to)
            .orElseThrow(() -> new CurrencyNotFoundException("Currency not found: " + to));
        
        LocalDateTime targetTime = LocalDateTime.now().minus(parsePeriod(period));
        LocalDateTime toleranceStart = targetTime
            .minus(Duration.ofHours(targetTime.getHour()).multipliedBy(10).dividedBy(100));
        LocalDateTime toleranceEnd = targetTime
            .plus(Duration.ofHours(targetTime.getHour()).multipliedBy(10).dividedBy(100));
        
        // Try to get historical rate - direct or inverse
        ExchangeRate historicalRate = exchangeRateRepository
            .findClosestToTimestamp(fromCurrency, toCurrency, targetTime)
            .orElse(null);
        
        BigDecimal historicalRateValue;
        boolean approximate;
        
        if (historicalRate != null) {
            historicalRateValue = historicalRate.getRate();
            approximate = historicalRate.getTimestamp().isBefore(toleranceStart)
                         || historicalRate.getTimestamp().isAfter(toleranceEnd);
        } else {
            // Try inverse historical rate
            ExchangeRate inverseHistoricalRate = exchangeRateRepository
                .findClosestToTimestamp(toCurrency, fromCurrency, targetTime)
                .orElseThrow(() -> new ExchangeRateNotFoundException(
                    "No historical data found for period: " + period));
            
            historicalRateValue = BigDecimal.ONE.divide(inverseHistoricalRate.getRate(), 6, RoundingMode.HALF_UP);
            approximate = inverseHistoricalRate.getTimestamp().isBefore(toleranceStart)
                         || inverseHistoricalRate.getTimestamp().isAfter(toleranceEnd);
        }
        
        // Get current rate using the same logic as getExchangeRate (with cross-rate support)
        BigDecimal currentRate = getCurrentRateWithCrossRate(from, to);
        
        BigDecimal changePercentage = currentRate.subtract(historicalRateValue)
            .divide(historicalRateValue, 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100))
            .setScale(2, RoundingMode.HALF_UP);
        
        return TrendDto.builder()
            .from(from)
            .to(to)
            .currentRate(currentRate)
            .historicalRate(historicalRateValue)
            .changePercentage(changePercentage)
            .approximate(approximate)
            .build();
    }
    
    private BigDecimal getCurrentRateWithCrossRate(String from, String to) {
        // Try direct rate
        Optional<BigDecimal> directRate = redisCacheService.getRate(from, to);
        if (directRate.isPresent()) {
            return directRate.get();
        }
        
        // Try inverse rate
        Optional<BigDecimal> inverseRate = redisCacheService.getRate(to, from);
        if (inverseRate.isPresent()) {
            return BigDecimal.ONE.divide(inverseRate.get(), 6, RoundingMode.HALF_UP);
        }
        
        // Try cross-rate
        return calculateCrossRate(from, to)
            .orElseThrow(() -> new ExchangeRateNotFoundException(
                "Current rate not found for " + from + " to " + to));
    }

    private Duration parsePeriod(String period) {
        Matcher matcher = PERIOD_PATTERN.matcher(period);
        if (!matcher.matches()) {
            throw new InvalidPeriodException("Invalid period format: " + period);
        }
        
        int value = Integer.parseInt(matcher.group(1));
        String unit = matcher.group(2);
        
        return switch (unit) {
            case "H" -> {
                if (value < 12) {
                    throw new InvalidPeriodException("Minimum period is 12H");
                }
                yield Duration.ofHours(value);
            }
            case "D" -> Duration.ofDays(value);
            case "M" -> Duration.ofDays(value * 30L);
            case "Y" -> Duration.ofDays(value * 365L);
            default -> throw new InvalidPeriodException("Invalid period unit: " + unit);
        };
    }
}
