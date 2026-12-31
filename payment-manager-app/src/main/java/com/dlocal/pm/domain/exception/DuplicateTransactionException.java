package com.dlocal.pm.domain.exception;

public class DuplicateTransactionException extends DomainException {
    public DuplicateTransactionException(String message, Throwable cause) {
        super(message, cause);
    }
}
