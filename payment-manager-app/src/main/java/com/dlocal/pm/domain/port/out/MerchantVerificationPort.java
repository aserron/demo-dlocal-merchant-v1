package com.dlocal.pm.domain.port.out;

import com.dlocal.pm.domain.model.MerchantId;

public interface MerchantVerificationPort {
    boolean exists(MerchantId merchantId);
}
