package com.dlocal.pm.application.service;

import com.dlocal.pm.application.port.in.GetBalanceUseCase;
import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.port.out.TransactionRepository;

import java.util.Objects;

public class GetBalanceService implements GetBalanceUseCase {
    private final TransactionRepository transactionRepository;

    public GetBalanceService(TransactionRepository transactionRepository) {
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
    }

    @Override
    public BalanceSummary getBalance(String rawMerchantId, DateRange range) {
        MerchantId merchantId = MerchantId.of(rawMerchantId);
        Objects.requireNonNull(range, "range is required");
        return transactionRepository.getBalance(merchantId, range);
    }
}
