package com.example.mockservice1.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Controller for mock exchange rates.
 */
@RestController
@Slf4j
public class RatesController {

    private static final Map<String, BigDecimal> BASE_RATES = Map.of(
        "USD", BigDecimal.ONE,
        "EUR", new BigDecimal("0.92"),
        "GBP", new BigDecimal("0.79"),
        "JPY", new BigDecimal("110.0"),
        "PLN", new BigDecimal("3.95")
    );

    @GetMapping("/rates")
    public Map<String, BigDecimal> getRates() {
        Map<String, BigDecimal> rates = new HashMap<>();
        
        BASE_RATES.forEach((currency, baseRate) -> {
            double variation = ThreadLocalRandom.current().nextDouble(0.95, 1.05);
            BigDecimal rate = baseRate.multiply(BigDecimal.valueOf(variation))
                .setScale(6, RoundingMode.HALF_UP);
            rates.put(currency, rate);
        });
        
        log.info("Generated mock rates: {}", rates);
        return rates;
    }
}
