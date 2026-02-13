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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ExchangeRateService.
 */
@ExtendWith(MockitoExtension.class)
class ExchangeRateServiceTest {

    @Mock
    private FixerClient fixerClient;

    @Mock
    private ExchangeRatesApiClient exchangeRatesApiClient;

    @Mock
    private MockService1Client mockService1Client;

    @Mock
    private MockService2Client mockService2Client;

    @Mock
    private CurrencyRepository currencyRepository;

    @Mock
    private ExchangeRateRepository exchangeRateRepository;

    @Mock
    private RedisCacheService redisCacheService;

    @InjectMocks
    private ExchangeRateService exchangeRateService;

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

    @Test
    void updateExchangeRatesSuccessAllSourcesRespond() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency, gbpCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        ExchangeRateResponse fixerResponse = createResponse(Map.of("EUR", "0.92", "GBP", "0.78"));
        ExchangeRateResponse exchangeRatesResponse = createResponse(Map.of("EUR", "0.93", "GBP", "0.79"));
        ExchangeRateResponse mock1Response = createResponse(Map.of("EUR", "0.91", "GBP", "0.77"));
        ExchangeRateResponse mock2Response = createResponse(Map.of("EUR", "0.92", "GBP", "0.78"));

        when(fixerClient.fetchRates()).thenReturn(Optional.of(fixerResponse));
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.of(exchangeRatesResponse));
        when(mockService1Client.fetchRates()).thenReturn(Optional.of(mock1Response));
        when(mockService2Client.fetchRates()).thenReturn(Optional.of(mock2Response));

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert
        verify(currencyRepository).findByActiveTrue();
        verify(fixerClient).fetchRates();
        verify(exchangeRatesApiClient).fetchRates();
        verify(mockService1Client).fetchRates();
        verify(mockService2Client).fetchRates();

        // Should save 2 exchange rates (USD->EUR and USD->GBP)
        verify(exchangeRateRepository, times(2)).save(any(ExchangeRate.class));
        verify(redisCacheService, times(2)).saveRate(anyString(), anyString(), any(BigDecimal.class));

        // Verify EUR rate is aggregated (average of 0.92, 0.93, 0.91, 0.92 ≈ 0.92)
        ArgumentCaptor<ExchangeRate> rateCaptor = ArgumentCaptor.forClass(ExchangeRate.class);
        verify(exchangeRateRepository, times(2)).save(rateCaptor.capture());

        List<ExchangeRate> savedRates = rateCaptor.getAllValues();
        ExchangeRate eurRate = savedRates.stream()
            .filter(r -> r.getTargetCurrency().getCode().equals("EUR"))
            .findFirst()
            .orElseThrow();
        
        assertTrue(eurRate.getRate().compareTo(new BigDecimal("0.90")) > 0);
        assertTrue(eurRate.getRate().compareTo(new BigDecimal("0.95")) < 0);
    }

    @Test
    void updateExchangeRatesNoActiveCurrencies() {
        // Arrange
        when(currencyRepository.findByActiveTrue()).thenReturn(List.of());

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert
        verify(currencyRepository).findByActiveTrue();
        verify(fixerClient, never()).fetchRates();
        verify(exchangeRateRepository, never()).save(any());
        verify(redisCacheService, never()).saveRate(anyString(), anyString(), any());
    }

    @Test
    void updateExchangeRatesNoSourcesRespond() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        when(fixerClient.fetchRates()).thenReturn(Optional.empty());
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.empty());
        when(mockService1Client.fetchRates()).thenReturn(Optional.empty());
        when(mockService2Client.fetchRates()).thenReturn(Optional.empty());

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert
        verify(currencyRepository).findByActiveTrue();
        verify(fixerClient).fetchRates();
        verify(exchangeRatesApiClient).fetchRates();
        verify(mockService1Client).fetchRates();
        verify(mockService2Client).fetchRates();
        verify(exchangeRateRepository, never()).save(any());
        verify(redisCacheService, never()).saveRate(anyString(), anyString(), any());
    }

    @Test
    void updateExchangeRatesPartialSourcesRespond() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        ExchangeRateResponse fixerResponse = createResponse(Map.of("EUR", "0.92"));
        ExchangeRateResponse mock1Response = createResponse(Map.of("EUR", "0.91"));

        when(fixerClient.fetchRates()).thenReturn(Optional.of(fixerResponse));
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.empty());
        when(mockService1Client.fetchRates()).thenReturn(Optional.of(mock1Response));
        when(mockService2Client.fetchRates()).thenReturn(Optional.empty());

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert
        verify(exchangeRateRepository, times(1)).save(any(ExchangeRate.class));
        verify(redisCacheService, times(1)).saveRate(anyString(), anyString(), any(BigDecimal.class));
    }

    @Test
    void updateExchangeRatesSingleCurrencyNoRatesSaved() {
        // Arrange - only one currency, so no pairs to process
        List<Currency> currencies = List.of(usdCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        ExchangeRateResponse fixerResponse = createResponse(Map.of("EUR", "0.92"));
        when(fixerClient.fetchRates()).thenReturn(Optional.of(fixerResponse));
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.empty());
        when(mockService1Client.fetchRates()).thenReturn(Optional.empty());
        when(mockService2Client.fetchRates()).thenReturn(Optional.empty());

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert - no rates saved because base and target are the same
        verify(exchangeRateRepository, never()).save(any());
        verify(redisCacheService, never()).saveRate(anyString(), anyString(), any());
    }

    @Test
    void updateExchangeRatesMissingRatesForSomeCurrencies() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency, gbpCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        // Only EUR rates, no GBP rates
        ExchangeRateResponse fixerResponse = createResponse(Map.of("EUR", "0.92"));
        ExchangeRateResponse mock1Response = createResponse(Map.of("EUR", "0.91"));

        when(fixerClient.fetchRates()).thenReturn(Optional.of(fixerResponse));
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.empty());
        when(mockService1Client.fetchRates()).thenReturn(Optional.of(mock1Response));
        when(mockService2Client.fetchRates()).thenReturn(Optional.empty());

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert - only EUR rate should be saved, GBP should be skipped
        verify(exchangeRateRepository, times(1)).save(any(ExchangeRate.class));
        
        ArgumentCaptor<ExchangeRate> rateCaptor = ArgumentCaptor.forClass(ExchangeRate.class);
        verify(exchangeRateRepository).save(rateCaptor.capture());
        
        assertEquals("EUR", rateCaptor.getValue().getTargetCurrency().getCode());
    }

    @Test
    void updateExchangeRatesOutlierFiltering() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        // One outlier value (1.50) should be filtered out, others close to 0.92
        ExchangeRateResponse fixerResponse = createResponse(Map.of("EUR", "0.92"));
        ExchangeRateResponse exchangeRatesResponse = createResponse(Map.of("EUR", "0.93"));
        ExchangeRateResponse mock1Response = createResponse(Map.of("EUR", "1.50")); // Outlier
        ExchangeRateResponse mock2Response = createResponse(Map.of("EUR", "0.91"));

        when(fixerClient.fetchRates()).thenReturn(Optional.of(fixerResponse));
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.of(exchangeRatesResponse));
        when(mockService1Client.fetchRates()).thenReturn(Optional.of(mock1Response));
        when(mockService2Client.fetchRates()).thenReturn(Optional.of(mock2Response));

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert
        ArgumentCaptor<BigDecimal> rateCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(redisCacheService).saveRate(eq("USD"), eq("EUR"), rateCaptor.capture());

        // Aggregated rate should be close to 0.92 (without outlier 1.50)
        BigDecimal aggregatedRate = rateCaptor.getValue();
        assertTrue(aggregatedRate.compareTo(new BigDecimal("0.90")) > 0);
        assertTrue(aggregatedRate.compareTo(new BigDecimal("0.95")) < 0);
    }

    @Test
    void updateExchangeRatesSingleRateNoAggregation() {
        // Arrange
        List<Currency> currencies = List.of(usdCurrency, eurCurrency);
        when(currencyRepository.findByActiveTrue()).thenReturn(currencies);

        ExchangeRateResponse fixerResponse = createResponse(Map.of("EUR", "0.92"));

        when(fixerClient.fetchRates()).thenReturn(Optional.of(fixerResponse));
        when(exchangeRatesApiClient.fetchRates()).thenReturn(Optional.empty());
        when(mockService1Client.fetchRates()).thenReturn(Optional.empty());
        when(mockService2Client.fetchRates()).thenReturn(Optional.empty());

        // Act
        exchangeRateService.updateExchangeRates();

        // Assert
        ArgumentCaptor<BigDecimal> rateCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(redisCacheService).saveRate(eq("USD"), eq("EUR"), rateCaptor.capture());

        // With a single rate, it should be used as-is
        assertEquals(new BigDecimal("0.92"), rateCaptor.getValue());
    }

    private ExchangeRateResponse createResponse(Map<String, String> rates) {
        Map<String, BigDecimal> rateMap = rates.entrySet().stream()
            .collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey,
                e -> new BigDecimal(e.getValue())
            ));
        
        ExchangeRateResponse response = new ExchangeRateResponse();
        response.setBase("USD");
        response.setRates(rateMap);
        return response;
    }
}
