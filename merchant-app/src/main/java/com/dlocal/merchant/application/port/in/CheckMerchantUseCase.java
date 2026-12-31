package com.dlocal.merchant.application.port.in;

public interface CheckMerchantUseCase {
    boolean exists(String merchantId);
}
