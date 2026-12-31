package com.dlocal.pm.application.service;

import com.dlocal.pm.application.port.in.GetTransactionStatusUseCase;
import com.dlocal.pm.domain.exception.TransactionNotFoundException;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.port.out.TransactionRepository;

import java.util.Objects;

public class GetTransactionStatusService implements GetTransactionStatusUseCase {
    private final TransactionRepository transactionRepository;

    public GetTransactionStatusService(TransactionRepository transactionRepository) {
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
    }

    @Override
    public Transaction getById(String rawId) {
        TransactionId id = TransactionId.fromString(rawId);
        return transactionRepository.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException(id.toString()));
    }
}
