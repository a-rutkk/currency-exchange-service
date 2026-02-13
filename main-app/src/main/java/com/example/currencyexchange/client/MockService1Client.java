package com.example.currencyexchange.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Client for Mock Service 1.
 */
@Component
@Slf4j
public class MockService1Client {

    private final RestTemplate restTemplate;
    private final String apiUrl;

    public MockService1Client(RestTemplate restTemplate,
                              @Value("${exchange.api.mock1.url}") String apiUrl) {
        this.restTemplate = restTemplate;
        this.apiUrl = apiUrl;
    }

    @Retry(name = "exchangeRateClient", fallbackMethod = "fallback")
    @CircuitBreaker(name = "exchangeRateClient", fallbackMethod = "fallback")
    public Optional<ExchangeRateResponse> fetchRates() {
        try {
            ResponseEntity<Map<String, BigDecimal>> response = restTemplate.exchange(
                apiUrl,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, BigDecimal>>() { }
            );
            
            if (response.getBody() != null) {
                ExchangeRateResponse rateResponse = new ExchangeRateResponse();
                rateResponse.setRates(response.getBody());
                rateResponse.setSource("mock-service-1");
                log.info("Fetched rates from Mock Service 1: {} currencies", response.getBody().size());
                return Optional.of(rateResponse);
            }
            return Optional.empty();
        } catch (RestClientException ex) {
            log.error("Error fetching rates from Mock Service 1", ex);
            return Optional.empty();
        }
    }

    @SuppressWarnings("unused")
    private Optional<ExchangeRateResponse> fallback(Throwable throwable) {
        log.warn("Fallback triggered for Mock Service 1: {}", throwable.getMessage());
        return Optional.empty();
    }
}
