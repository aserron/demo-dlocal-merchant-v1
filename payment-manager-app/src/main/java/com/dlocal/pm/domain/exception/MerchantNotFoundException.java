package com.dlocal.pm.domain.exception;

public class MerchantNotFoundException extends DomainException {
    public MerchantNotFoundException(String merchantId) {
        super("Merchant not found: " + merchantId);
    }
}
