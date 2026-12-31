package com.dlocal.merchant.application.service;

import com.dlocal.merchant.application.port.in.CheckMerchantUseCase;
import com.dlocal.merchant.domain.model.MerchantId;
import com.dlocal.merchant.domain.port.out.MerchantRepository;
import java.util.Objects;

public class CheckMerchantService implements CheckMerchantUseCase {
    private final MerchantRepository merchantRepository;

    public CheckMerchantService(MerchantRepository merchantRepository) {
        this.merchantRepository = Objects.requireNonNull(merchantRepository, "merchantRepository is required");
    }

    @Override
    public boolean exists(String merchantId) {
        return merchantRepository.existsById(MerchantId.of(merchantId));
    }
}
