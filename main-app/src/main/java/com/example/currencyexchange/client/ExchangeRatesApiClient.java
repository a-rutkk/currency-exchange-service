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
 * Client for ExchangeRatesAPI.io.
 */
@Component
@Slf4j
public class ExchangeRatesApiClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;

    public ExchangeRatesApiClient(RestTemplate restTemplate,
                                  @Value("${exchange.api.exchangerates.url}") String apiUrl) {
        this.restTemplate = restTemplate;
        this.apiUrl = apiUrl;
    }

    @Retry(name = "exchangeRateClient", fallbackMethod = "fallback")
    @CircuitBreaker(name = "exchangeRateClient", fallbackMethod = "fallback")
    public Optional<ExchangeRateResponse> fetchRates() {
        try {
            ExchangeRateResponse response = restTemplate.getForObject(apiUrl, ExchangeRateResponse.class);
            
            if (response != null && response.getRates() != null) {
                response.setSource("exchangeratesapi.io");
                log.info("Fetched rates from ExchangeRatesAPI.io: {} currencies", response.getRates().size());
                return Optional.of(response);
            }
            return Optional.empty();
        } catch (RestClientException ex) {
            log.error("Error fetching rates from ExchangeRatesAPI.io", ex);
            return Optional.empty();
        }
    }

    @SuppressWarnings("unused")
    private Optional<ExchangeRateResponse> fallback(Throwable throwable) {
        log.warn("Fallback triggered for ExchangeRatesAPI.io: {}", throwable.getMessage());
        return Optional.empty();
    }
}
