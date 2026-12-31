package com.dlocal.merchant.domain.exception;

public class InvalidMerchantIdException extends RuntimeException {
    public InvalidMerchantIdException(String message) {
        super(message);
    }
}
