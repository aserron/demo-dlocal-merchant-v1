package com.dlocal.pm.domain.exception;

public class TransactionNotFoundException extends DomainException {
    public TransactionNotFoundException(String id) {
        super("Transaction not found: " + id);
    }
}
