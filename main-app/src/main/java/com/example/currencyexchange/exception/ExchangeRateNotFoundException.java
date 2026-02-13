package com.example.currencyexchange.exception;

/**
 * Exception for exchange rate not found.
 */
public class ExchangeRateNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ExchangeRateNotFoundException(String message) {
        super(message);
    }
}
