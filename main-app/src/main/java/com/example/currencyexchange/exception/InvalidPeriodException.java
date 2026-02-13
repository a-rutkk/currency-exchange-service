package com.example.currencyexchange.exception;

/**
 * Exception for invalid period format.
 */
public class InvalidPeriodException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidPeriodException(String message) {
        super(message);
    }
}
