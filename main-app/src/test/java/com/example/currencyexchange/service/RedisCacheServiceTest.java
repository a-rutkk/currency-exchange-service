package com.example.currencyexchange.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for RedisCacheService.
 */
@ExtendWith(MockitoExtension.class)
class RedisCacheServiceTest {

    @Mock
    private RedisTemplate<String, BigDecimal> redisTemplate;

    @Mock
    private ValueOperations<String, BigDecimal> valueOperations;

    @InjectMocks
    private RedisCacheService redisCacheService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void saveRateSuccess() {
        // Arrange
        String from = "USD";
        String to = "EUR";
        BigDecimal rate = new BigDecimal("0.92");

        // Act
        redisCacheService.saveRate(from, to, rate);

        // Assert
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<BigDecimal> rateCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        
        verify(valueOperations).set(keyCaptor.capture(), rateCaptor.capture());
        
        assertEquals("rate:USD:EUR", keyCaptor.getValue());
        assertEquals(rate, rateCaptor.getValue());
    }

    @Test
    void saveRateDifferentCurrencyPair() {
        // Arrange
        String from = "GBP";
        String to = "JPY";
        BigDecimal rate = new BigDecimal("165.50");

        // Act
        redisCacheService.saveRate(from, to, rate);

        // Assert
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(keyCaptor.capture(), eq(rate));
        
        assertEquals("rate:GBP:JPY", keyCaptor.getValue());
    }

    @Test
    void getRateSuccess() {
        // Arrange
        String from = "USD";
        String to = "EUR";
        BigDecimal expectedRate = new BigDecimal("0.92");
        
        when(valueOperations.get("rate:USD:EUR")).thenReturn(expectedRate);

        // Act
        Optional<BigDecimal> result = redisCacheService.getRate(from, to);

        // Assert
        assertTrue(result.isPresent());
        assertEquals(expectedRate, result.get());
        verify(valueOperations).get("rate:USD:EUR");
    }

    @Test
    void getRateNotFound() {
        // Arrange
        String from = "USD";
        String to = "XYZ";
        
        when(valueOperations.get("rate:USD:XYZ")).thenReturn(null);

        // Act
        Optional<BigDecimal> result = redisCacheService.getRate(from, to);

        // Assert
        assertFalse(result.isPresent());
        verify(valueOperations).get("rate:USD:XYZ");
    }

    @Test
    void getRateDifferentCurrencyPair() {
        // Arrange
        String from = "EUR";
        String to = "GBP";
        BigDecimal expectedRate = new BigDecimal("0.85");
        
        when(valueOperations.get("rate:EUR:GBP")).thenReturn(expectedRate);

        // Act
        Optional<BigDecimal> result = redisCacheService.getRate(from, to);

        // Assert
        assertTrue(result.isPresent());
        assertEquals(expectedRate, result.get());
        verify(valueOperations).get("rate:EUR:GBP");
    }

    @Test
    void deleteRateSuccess() {
        // Arrange
        String from = "USD";
        String to = "EUR";

        // Act
        redisCacheService.deleteRate(from, to);

        // Assert
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(redisTemplate).delete(keyCaptor.capture());
        
        assertEquals("rate:USD:EUR", keyCaptor.getValue());
    }

    @Test
    void deleteRateDifferentCurrencyPair() {
        // Arrange
        String from = "JPY";
        String to = "CNY";

        // Act
        redisCacheService.deleteRate(from, to);

        // Assert
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(redisTemplate).delete(keyCaptor.capture());
        
        assertEquals("rate:JPY:CNY", keyCaptor.getValue());
    }

    @Test
    void keyFormatWithPrefix() {
        // Arrange & Act
        redisCacheService.saveRate("USD", "EUR", BigDecimal.ONE);

        // Assert
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(keyCaptor.capture(), any());
        
        String key = keyCaptor.getValue();
        assertTrue(key.startsWith("rate:"));
        assertTrue(key.contains("USD"));
        assertTrue(key.contains("EUR"));
    }

    @Test
    void saveAndGetIntegration() {
        // Arrange
        String from = "USD";
        String to = "EUR";
        BigDecimal rate = new BigDecimal("0.92");
        
        when(valueOperations.get("rate:USD:EUR")).thenReturn(rate);

        // Act
        redisCacheService.saveRate(from, to, rate);
        Optional<BigDecimal> result = redisCacheService.getRate(from, to);

        // Assert
        verify(valueOperations).set("rate:USD:EUR", rate);
        verify(valueOperations).get("rate:USD:EUR");
        assertTrue(result.isPresent());
        assertEquals(rate, result.get());
    }

    @Test
    void multipleOperationsVerifyInteractions() {
        // Arrange
        BigDecimal rate1 = new BigDecimal("0.92");
        BigDecimal rate2 = new BigDecimal("0.78");
        
        when(valueOperations.get(anyString())).thenReturn(rate1, rate2);

        // Act
        redisCacheService.saveRate("USD", "EUR", rate1);
        redisCacheService.saveRate("USD", "GBP", rate2);
        redisCacheService.getRate("USD", "EUR");
        redisCacheService.getRate("USD", "GBP");
        redisCacheService.deleteRate("USD", "EUR");

        // Assert
        verify(valueOperations, times(2)).set(anyString(), any(BigDecimal.class));
        verify(valueOperations, times(2)).get(anyString());
        verify(redisTemplate, times(1)).delete(anyString());
    }
}
