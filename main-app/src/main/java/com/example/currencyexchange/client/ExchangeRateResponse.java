package com.example.currencyexchange.client;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Response from exchange rate API.
 */
@Data
public class ExchangeRateResponse {
    private Map<String, BigDecimal> rates;
    private String base;
    private String source;
}
