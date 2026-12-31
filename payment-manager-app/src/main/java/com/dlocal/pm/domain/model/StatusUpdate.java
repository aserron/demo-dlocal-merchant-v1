package com.dlocal.pm.domain.model;

import java.util.Objects;

public final class StatusUpdate {
    private final TransactionId id;
    private final TransactionStatus newStatus;

    public StatusUpdate(TransactionId id, TransactionStatus newStatus) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.newStatus = Objects.requireNonNull(newStatus, "newStatus is required");
    }

    public TransactionId getId() {
        return id;
    }

    public TransactionStatus getNewStatus() {
        return newStatus;
    }
}
