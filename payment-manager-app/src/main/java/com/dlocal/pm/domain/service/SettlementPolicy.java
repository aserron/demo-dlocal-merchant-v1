package com.dlocal.pm.domain.service;

import com.dlocal.pm.domain.model.TransactionStatus;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Pure domain rule deciding the terminal status of a PENDING transaction:
 * 70% probability PAID, 30% probability REJECTED.
 */
public class SettlementPolicy {
    public static final double APPROVAL_THRESHOLD = 0.7d;

    private final DoubleSupplier randomSupplier;

    public SettlementPolicy() {
        this(() -> ThreadLocalRandom.current().nextDouble());
    }

    public SettlementPolicy(DoubleSupplier randomSupplier) {
        this.randomSupplier = Objects.requireNonNull(randomSupplier, "randomSupplier is required");
    }

    public TransactionStatus decideOutcome() {
        return randomSupplier.getAsDouble() < APPROVAL_THRESHOLD
                ? TransactionStatus.PAID
                : TransactionStatus.REJECTED;
    }
}
