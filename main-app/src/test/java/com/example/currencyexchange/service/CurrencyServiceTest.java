package com.example.currencyexchange.service;

import com.example.currencyexchange.dto.ExchangeRateDto;
import com.example.currencyexchange.dto.TrendDto;
import com.example.currencyexchange.exception.CurrencyNotFoundException;
import com.example.currencyexchange.exception.ExchangeRateNotFoundException;
import com.example.currencyexchange.exception.InvalidPeriodException;
import com.example.currencyexchange.model.Currency;
import com.example.currencyexchange.model.ExchangeRate;
import com.example.currencyexchange.repository.CurrencyRepository;
import com.example.currencyexchange.repository.ExchangeRateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for CurrencyService.
 */
@ExtendWith(MockitoExtension.class)
class CurrencyServiceTest {

    @Mock
    private CurrencyRepository currencyRepository;

    @Mock
    private ExchangeRateRepository exchangeRateRepository;

    @Mock
    private RedisCacheService redisCacheService;

    @InjectMocks
    private CurrencyService currencyService;

    private Currency usdCurrency;
    private Currency eurCurrency;
    private Currency gbpCurrency;

    @BeforeEach
    void setUp() {
        usdCurrency = Currency.builder()
            .id(1L)
            .code("USD")
            .active(true)
            .build();

        eurCurrency = Currency.builder()
            .id(2L)
            .code("EUR")
            .active(true)
            .build();

        gbpCurrency = Currency.builder()
            .id(3L)
            .code("GBP")
            .active(true)
            .build();
    }

    // ========== getAllCurrencies tests ==========

    @Test
    void getAllCurrenciesSuccess() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency, gbpCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        // Act
        var result = currencyService.getAllCurrencies();

        // Assert
        assertNotNull(result);
        assertEquals(3, result.size());
        assertEquals("USD", result.get(0).getCode());
        assertEquals("EUR", result.get(1).getCode());
        assertEquals("GBP", result.get(2).getCode());

        verify(currencyRepository).findByActiveTrue();
    }

    @Test
    void getAllCurrenciesEmptyList() {
        // Arrange
        when(currencyRepository.findByActiveTrue()).thenReturn(List.of());

        // Act
        var result = currencyService.getAllCurrencies();

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(currencyRepository).findByActiveTrue();
    }

    // ========== addCurrency tests ==========

    @Test
    void addCurrencySuccess() {
        // Arrange
        String code = "GBP";
        Currency currency = Currency.builder()
            .id(3L)
            .code(code)
            .active(true)
            .build();

        when(currencyRepository.existsByCode(code)).thenReturn(false);
        when(currencyRepository.save(any(Currency.class))).thenReturn(currency);

        // Act
        var result = currencyService.addCurrency(code);

        // Assert
        assertNotNull(result);
        assertEquals(code, result.getCode());
        assertTrue(result.getActive());

        verify(currencyRepository).existsByCode(code);
        verify(currencyRepository).save(any(Currency.class));
    }

    @Test
    void addCurrencyAlreadyExists() {
        // Arrange
        when(currencyRepository.existsByCode("USD")).thenReturn(true);

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
            () -> currencyService.addCurrency("USD"));

        verify(currencyRepository).existsByCode("USD");
        verify(currencyRepository, never()).save(any());
    }

    @Test
    void addCurrencyConvertsToUppercase() {
        // Arrange
        String code = "jpy";
        Currency currency = Currency.builder()
            .id(4L)
            .code("JPY")
            .active(true)
            .build();

        when(currencyRepository.existsByCode("jpy")).thenReturn(false);
        when(currencyRepository.save(any(Currency.class))).thenReturn(currency);

        // Act
        var result = currencyService.addCurrency(code);

        // Assert
        assertNotNull(result);
        assertEquals("JPY", result.getCode());

        verify(currencyRepository).existsByCode("jpy");
        verify(currencyRepository).save(any(Currency.class));
    }

    // ========== getExchangeRate tests ==========

    @Test
    void getExchangeRateSuccess() {
        // Arrange
        BigDecimal rate = new BigDecimal("0.92");
        BigDecimal amount = new BigDecimal("100");
        
        when(redisCacheService.getRate("USD", "EUR")).thenReturn(Optional.of(rate));

        // Act
        ExchangeRateDto result = currencyService.getExchangeRate("USD", "EUR", amount);

        // Assert
        assertNotNull(result);
        assertEquals("USD", result.getFrom());
        assertEquals("EUR", result.getTo());
        assertEquals(rate, result.getRate());
        assertEquals(amount, result.getAmount());
        assertEquals(new BigDecimal("92.00"), result.getResult());
        
        verify(redisCacheService).getRate("USD", "EUR");
    }

    @Test
    void getExchangeRateNotFound() {
        // Arrange
        when(redisCacheService.getRate(anyString(), anyString())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ExchangeRateNotFoundException.class, 
            () -> currencyService.getExchangeRate("USD", "EUR", BigDecimal.TEN));
        
        verify(redisCacheService, atLeastOnce()).getRate(anyString(), anyString());
    }

    @Test
    void getExchangeRateWithInverseRate() {
        // Arrange
        BigDecimal inverseRate = new BigDecimal("1.09");
        BigDecimal amount = new BigDecimal("100");

        when(redisCacheService.getRate("EUR", "USD")).thenReturn(Optional.empty());
        when(redisCacheService.getRate("USD", "EUR")).thenReturn(Optional.of(inverseRate));

        // Act
        ExchangeRateDto result = currencyService.getExchangeRate("EUR", "USD", amount);

        // Assert
        assertNotNull(result);
        assertEquals("EUR", result.getFrom());
        assertEquals("USD", result.getTo());
        // Rate should be inverted: 1 / 1.09 ≈ 0.917431
        assertTrue(result.getRate().compareTo(new BigDecimal("0.917431")) == 0);
        assertEquals(amount, result.getAmount());

        verify(redisCacheService).getRate("EUR", "USD");
        verify(redisCacheService).getRate("USD", "EUR");
    }

    @Test
    void getExchangeRateWithCrossRateThroughUSD() {
        // Arrange
        BigDecimal eurToUsd = new BigDecimal("1.10");
        BigDecimal usdToGbp = new BigDecimal("0.78");
        BigDecimal amount = new BigDecimal("100");

        when(redisCacheService.getRate("EUR", "GBP")).thenReturn(Optional.empty());
        when(redisCacheService.getRate("GBP", "EUR")).thenReturn(Optional.empty());
        when(redisCacheService.getRate("EUR", "USD")).thenReturn(Optional.of(eurToUsd));
        when(redisCacheService.getRate("USD", "GBP")).thenReturn(Optional.of(usdToGbp));

        // Act
        ExchangeRateDto result = currencyService.getExchangeRate("EUR", "GBP", amount);

        // Assert
        assertNotNull(result);
        assertEquals("EUR", result.getFrom());
        assertEquals("GBP", result.getTo());
        // Rate should be: 1.10 * 0.78 = 0.858
        assertTrue(result.getRate().compareTo(new BigDecimal("0.858")) == 0);

        verify(redisCacheService).getRate("EUR", "GBP");
        verify(redisCacheService).getRate("GBP", "EUR");
        verify(redisCacheService).getRate("EUR", "USD");
        verify(redisCacheService).getRate("USD", "GBP");
    }

    @Test
    void getExchangeRateAllMethodsFail() {
        // Arrange
        when(redisCacheService.getRate(anyString(), anyString())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ExchangeRateNotFoundException.class,
            () -> currencyService.getExchangeRate("EUR", "GBP", BigDecimal.TEN));
    }

    // ========== getTrend tests ==========

    @Test
    void getTrendSuccess() {
        // Arrange
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekAgo = now.minusDays(7);

        ExchangeRate historicalRate = ExchangeRate.builder()
            .baseCurrency(usdCurrency)
            .targetCurrency(eurCurrency)
            .rate(new BigDecimal("0.90"))
            .timestamp(weekAgo)
            .build();

        when(currencyRepository.findByCode("USD")).thenReturn(Optional.of(usdCurrency));
        when(currencyRepository.findByCode("EUR")).thenReturn(Optional.of(eurCurrency));
        when(exchangeRateRepository.findClosestToTimestamp(any(), any(), any()))
            .thenReturn(Optional.of(historicalRate));
        when(redisCacheService.getRate("USD", "EUR")).thenReturn(Optional.of(new BigDecimal("0.92")));

        // Act
        TrendDto result = currencyService.getTrend("USD", "EUR", "7D");

        // Assert
        assertNotNull(result);
        assertEquals("USD", result.getFrom());
        assertEquals("EUR", result.getTo());
        assertEquals(new BigDecimal("0.92"), result.getCurrentRate());
        assertEquals(new BigDecimal("0.90"), result.getHistoricalRate());
        // Change: (0.92 - 0.90) / 0.90 * 100 = 2.22%
        assertEquals(new BigDecimal("2.22"), result.getChangePercentage());
        assertFalse(result.getApproximate());

        verify(currencyRepository).findByCode("USD");
        verify(currencyRepository).findByCode("EUR");
        verify(exchangeRateRepository).findClosestToTimestamp(any(), any(), any());
    }

    @Test
    void getTrendWithInverseHistoricalRate() {
        // Arrange
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime monthAgo = now.minusDays(30);

        ExchangeRate inverseHistoricalRate = ExchangeRate.builder()
            .baseCurrency(eurCurrency)
            .targetCurrency(usdCurrency)
            .rate(new BigDecimal("1.09"))
            .timestamp(monthAgo)
            .build();

        when(currencyRepository.findByCode("USD")).thenReturn(Optional.of(usdCurrency));
        when(currencyRepository.findByCode("EUR")).thenReturn(Optional.of(eurCurrency));
        when(exchangeRateRepository.findClosestToTimestamp(eq(usdCurrency), eq(eurCurrency), any()))
            .thenReturn(Optional.empty());
        when(exchangeRateRepository.findClosestToTimestamp(eq(eurCurrency), eq(usdCurrency), any()))
            .thenReturn(Optional.of(inverseHistoricalRate));
        when(redisCacheService.getRate("USD", "EUR")).thenReturn(Optional.of(new BigDecimal("0.92")));

        // Act
        TrendDto result = currencyService.getTrend("USD", "EUR", "1M");

        // Assert
        assertNotNull(result);
        assertEquals("USD", result.getFrom());
        assertEquals("EUR", result.getTo());
        // Historical rate should be inverted: 1 / 1.09 ≈ 0.917431
        assertTrue(result.getHistoricalRate().compareTo(new BigDecimal("0.917431")) == 0);

        verify(currencyRepository).findByCode("USD");
        verify(currencyRepository).findByCode("EUR");
        verify(exchangeRateRepository).findClosestToTimestamp(eq(usdCurrency), eq(eurCurrency), any());
        verify(exchangeRateRepository).findClosestToTimestamp(eq(eurCurrency), eq(usdCurrency), any());
    }

    @Test
    void getTrendCurrencyNotFound() {
        // Arrange
        when(currencyRepository.findByCode("USD")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(CurrencyNotFoundException.class,
            () -> currencyService.getTrend("USD", "EUR", "7D"));

        verify(currencyRepository).findByCode("USD");
    }

    @Test
    void getTrendNoHistoricalData() {
        // Arrange
        when(currencyRepository.findByCode("USD")).thenReturn(Optional.of(usdCurrency));
        when(currencyRepository.findByCode("EUR")).thenReturn(Optional.of(eurCurrency));
        when(exchangeRateRepository.findClosestToTimestamp(any(), any(), any()))
            .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ExchangeRateNotFoundException.class,
            () -> currencyService.getTrend("USD", "EUR", "7D"));

        verify(exchangeRateRepository, times(2)).findClosestToTimestamp(any(), any(), any());
    }

    @Test
    void getTrendInvalidPeriodFormat() {
        // Arrange
        when(currencyRepository.findByCode("USD")).thenReturn(Optional.of(usdCurrency));
        when(currencyRepository.findByCode("EUR")).thenReturn(Optional.of(eurCurrency));
        
        // Act & Assert
        assertThrows(InvalidPeriodException.class,
            () -> currencyService.getTrend("USD", "EUR", "invalid"));
    }

    @Test
    void getTrendPeriodTooShort() {
        // Arrange
        when(currencyRepository.findByCode("USD")).thenReturn(Optional.of(usdCurrency));
        when(currencyRepository.findByCode("EUR")).thenReturn(Optional.of(eurCurrency));
        
        // Act & Assert
        assertThrows(InvalidPeriodException.class,
            () -> currencyService.getTrend("USD", "EUR", "5H"));
    }

    @Test
    void getTrendValidPeriods() {
        // Arrange
        LocalDateTime now = LocalDateTime.now();
        ExchangeRate historicalRate = ExchangeRate.builder()
            .baseCurrency(usdCurrency)
            .targetCurrency(eurCurrency)
            .rate(new BigDecimal("0.90"))
            .timestamp(now.minusDays(1))
            .build();

        when(currencyRepository.findByCode(anyString())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return switch (code) {
                case "USD" -> Optional.of(usdCurrency);
                case "EUR" -> Optional.of(eurCurrency);
                default -> Optional.empty();
            };
        });
        when(exchangeRateRepository.findClosestToTimestamp(any(), any(), any()))
            .thenReturn(Optional.of(historicalRate));
        when(redisCacheService.getRate(anyString(), anyString()))
            .thenReturn(Optional.of(new BigDecimal("0.92")));

        // Act & Assert - should not throw exceptions
        assertDoesNotThrow(() -> currencyService.getTrend("USD", "EUR", "12H"));
        assertDoesNotThrow(() -> currencyService.getTrend("USD", "EUR", "1D"));
        assertDoesNotThrow(() -> currencyService.getTrend("USD", "EUR", "7D"));
        assertDoesNotThrow(() -> currencyService.getTrend("USD", "EUR", "1M"));
        assertDoesNotThrow(() -> currencyService.getTrend("USD", "EUR", "3M"));
        assertDoesNotThrow(() -> currencyService.getTrend("USD", "EUR", "1Y"));
    }
}