package com.dlocal.pm.domain.event;

import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.TransactionId;
import java.time.Instant;

public final class SaleCreatedEvent {
    private final TransactionId transactionId;
    private final MerchantId merchantId;
    private final ExternalTransactionId externalTransactionId;
    private final Money amountUsd;
    private final Instant occurredAt;

    public SaleCreatedEvent(TransactionId transactionId,
                            MerchantId merchantId,
                            ExternalTransactionId externalTransactionId,
                            Money amountUsd,
                            Instant occurredAt) {
        this.transactionId = transactionId;
        this.merchantId = merchantId;
        this.externalTransactionId = externalTransactionId;
        this.amountUsd = amountUsd;
        this.occurredAt = occurredAt;
    }

    public TransactionId getTransactionId() {
        return transactionId;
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

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
