package com.dlocal.merchant.domain.port.out;

import com.dlocal.merchant.domain.model.MerchantId;

public interface MerchantRepository {
    boolean existsById(MerchantId id);
}
