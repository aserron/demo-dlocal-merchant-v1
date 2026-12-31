package com.dlocal.pm.domain.event;

import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.model.TransactionStatus;
import java.time.Instant;

public final class TransactionSettledEvent {
    private final TransactionId transactionId;
    private final TransactionStatus newStatus;
    private final Instant occurredAt;

    public TransactionSettledEvent(TransactionId transactionId, TransactionStatus newStatus, Instant occurredAt) {
        this.transactionId = transactionId;
        this.newStatus = newStatus;
        this.occurredAt = occurredAt;
    }

    public TransactionId getTransactionId() {
        return transactionId;
    }

    public TransactionStatus getNewStatus() {
        return newStatus;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
