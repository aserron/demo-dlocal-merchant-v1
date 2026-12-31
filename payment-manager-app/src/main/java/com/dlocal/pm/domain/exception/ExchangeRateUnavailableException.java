package com.dlocal.pm.domain.exception;

public class ExchangeRateUnavailableException extends DomainException {
    public ExchangeRateUnavailableException(String message) {
        super(message);
    }

    public ExchangeRateUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
