package com.example.currencyexchange.exception;

/**
 * Exception for currency not found.
 */
public class CurrencyNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CurrencyNotFoundException(String message) {
        super(message);
    }
}
