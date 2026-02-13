package com.example.currencyexchange.service;

import com.example.currencyexchange.client.ExchangeRateResponse;
import com.example.currencyexchange.client.ExchangeRatesApiClient;
import com.example.currencyexchange.client.FixerClient;
import com.example.currencyexchange.client.MockService1Client;
import com.example.currencyexchange.client.MockService2Client;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Service for aggregating and updating exchange rates.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeRateService {

    private final FixerClient fixerClient;
    private final ExchangeRatesApiClient exchangeRatesApiClient;
    private final MockService1Client mockService1Client;
    private final MockService2Client mockService2Client;
    private final CurrencyRepository currencyRepository;
    private final ExchangeRateRepository exchangeRateRepository;
    private final RedisCacheService redisCacheService;

    @Transactional
    public void updateExchangeRates() {
        log.info("Starting exchange rate update");
        
        List<Currency> activeCurrencies = currencyRepository.findByActiveTrue();
        if (activeCurrencies.isEmpty()) {
            log.warn("No active currencies found");
            return;
        }
        
        // Fetch rates from all sources in parallel
        CompletableFuture<Optional<ExchangeRateResponse>> fixer = 
            CompletableFuture.supplyAsync(fixerClient::fetchRates);
        CompletableFuture<Optional<ExchangeRateResponse>> exchangeRates = 
            CompletableFuture.supplyAsync(exchangeRatesApiClient::fetchRates);
        CompletableFuture<Optional<ExchangeRateResponse>> mock1 = 
            CompletableFuture.supplyAsync(mockService1Client::fetchRates);
        CompletableFuture<Optional<ExchangeRateResponse>> mock2 = 
            CompletableFuture.supplyAsync(mockService2Client::fetchRates);
        
        CompletableFuture.allOf(fixer, exchangeRates, mock1, mock2).join();
        
        List<ExchangeRateResponse> responses = List.of(fixer, exchangeRates, mock1, mock2).stream()
            .map(CompletableFuture::join)
            .filter(Optional::isPresent)
            .map(Optional::get)
            .collect(Collectors.toList());
        
        if (responses.isEmpty()) {
            log.error("No exchange rate responses received from any source");
            return;
        }
        
        log.info("Received {} successful responses", responses.size());
        
        // Process rates for each currency pair
        LocalDateTime timestamp = LocalDateTime.now();
        Currency baseCurrency = activeCurrencies.get(0); // Use first as base or USD
        
        for (Currency targetCurrency : activeCurrencies) {
            if (baseCurrency.equals(targetCurrency)) {
                continue;
            }
            
            List<BigDecimal> ratesForPair = new ArrayList<>();
            for (ExchangeRateResponse response : responses) {
                BigDecimal rate = response.getRates().get(targetCurrency.getCode());
                if (rate != null) {
                    ratesForPair.add(rate);
                }
            }
            
            if (!ratesForPair.isEmpty()) {
                BigDecimal aggregatedRate = aggregateRates(ratesForPair);
                
                // Save to database
                ExchangeRate exchangeRate = ExchangeRate.builder()
                    .baseCurrency(baseCurrency)
                    .targetCurrency(targetCurrency)
                    .rate(aggregatedRate)
                    .timestamp(timestamp)
                    .build();
                exchangeRateRepository.save(exchangeRate);
                
                // Update Redis cache
                redisCacheService.saveRate(
                    baseCurrency.getCode(),
                    targetCurrency.getCode(),
                    aggregatedRate
                );
                
                log.debug("Updated rate: {} -> {} = {}", 
                    baseCurrency.getCode(), targetCurrency.getCode(), aggregatedRate);
            }
        }
        
        log.info("Exchange rate update completed");
    }

    private BigDecimal aggregateRates(List<BigDecimal> rates) {
        if (rates.size() == 1) {
            return rates.get(0);
        }
        
        // Calculate median
        List<BigDecimal> sortedRates = new ArrayList<>(rates);
        sortedRates.sort(BigDecimal::compareTo);
        BigDecimal median = sortedRates.get(sortedRates.size() / 2);
        
        // Filter out outliers (values that differ more than 10% from median)
        BigDecimal threshold = median.multiply(BigDecimal.valueOf(0.10));
        List<BigDecimal> filteredRates = rates.stream()
            .filter(rate -> rate.subtract(median).abs().compareTo(threshold) <= 0)
            .collect(Collectors.toList());
        
        if (filteredRates.isEmpty()) {
            filteredRates = rates; // Fallback to all rates if all are outliers
        }
        
        // Calculate average
        BigDecimal sum = filteredRates.stream()
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        return sum.divide(BigDecimal.valueOf(filteredRates.size()), 6, RoundingMode.HALF_UP);
    }
}
