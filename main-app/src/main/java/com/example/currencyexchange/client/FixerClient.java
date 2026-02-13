package com.example.currencyexchange.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/**
 * Client for Fixer.io API.
 */
@Component
@Slf4j
public class FixerClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;
    private final String accessKey;

    public FixerClient(RestTemplate restTemplate,
                       @Value("${exchange.api.fixer.url}") String apiUrl,
                       @Value("${exchange.api.fixer.access-key}") String accessKey) {
        this.restTemplate = restTemplate;
        this.apiUrl = apiUrl;
        this.accessKey = accessKey;
    }

    @Retry(name = "exchangeRateClient", fallbackMethod = "fallback")
    @CircuitBreaker(name = "exchangeRateClient", fallbackMethod = "fallback")
    public Optional<ExchangeRateResponse> fetchRates() {
        try {
            String url = apiUrl + "?access_key=" + accessKey;
            ExchangeRateResponse response = restTemplate.getForObject(url, ExchangeRateResponse.class);
            
            if (response != null && response.getRates() != null) {
                response.setSource("fixer.io");
                log.info("Fetched rates from Fixer.io: {} currencies", response.getRates().size());
                return Optional.of(response);
            }
            return Optional.empty();
        } catch (RestClientException ex) {
            log.error("Error fetching rates from Fixer.io", ex);
            return Optional.empty();
        }
    }

    @SuppressWarnings("unused")
    private Optional<ExchangeRateResponse> fallback(Throwable throwable) {
        log.warn("Fallback triggered for Fixer.io: {}", throwable.getMessage());
        return Optional.empty();
    }
}
