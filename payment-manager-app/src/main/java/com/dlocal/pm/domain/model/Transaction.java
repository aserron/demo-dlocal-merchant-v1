package com.dlocal.pm.domain.model;

import java.time.Instant;
import java.util.Objects;

public final class Transaction {
    private final TransactionId id;
    private final MerchantId merchantId;
    private final ExternalTransactionId externalTransactionId;
    private final Money amountUsd;
    private final TransactionStatus status;
    private final Instant createdAt;

    private Transaction(TransactionId id,
                        MerchantId merchantId,
                        ExternalTransactionId externalTransactionId,
                        Money amountUsd,
                        TransactionStatus status,
                        Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.merchantId = Objects.requireNonNull(merchantId, "merchantId is required");
        this.externalTransactionId = Objects.requireNonNull(externalTransactionId, "externalTransactionId is required");
        this.amountUsd = Objects.requireNonNull(amountUsd, "amountUsd is required");
        this.status = Objects.requireNonNull(status, "status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public static Transaction createPending(TransactionId id,
                                            MerchantId merchantId,
                                            ExternalTransactionId externalTransactionId,
                                            Money amountUsd,
                                            Instant createdAt) {
        return new Transaction(id, merchantId, externalTransactionId, amountUsd, TransactionStatus.PENDING, createdAt);
    }

    public static Transaction reconstitute(TransactionId id,
                                           MerchantId merchantId,
                                           ExternalTransactionId externalTransactionId,
                                           Money amountUsd,
                                           TransactionStatus status,
                                           Instant createdAt) {
        return new Transaction(id, merchantId, externalTransactionId, amountUsd, status, createdAt);
    }

    public TransactionId getId() {
        return id;
    }

    public MerchantId getMerchantId() {
        return merchantId;
    }

    public ExternalTransactionId getExternalTransactionId() {
        return externalTransactionId;
    }

    public Money getAmountUsd() {
        return amountUsd;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
