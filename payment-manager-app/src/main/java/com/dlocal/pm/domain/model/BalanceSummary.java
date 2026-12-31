package com.dlocal.pm.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class BalanceSummary {
    private final BigDecimal totalPaid;
    private final BigDecimal totalPending;
    private final BigDecimal totalRejected;

    public BalanceSummary(BigDecimal totalPaid, BigDecimal totalPending, BigDecimal totalRejected) {
        this.totalPaid = normalize(totalPaid);
        this.totalPending = normalize(totalPending);
        this.totalRejected = normalize(totalRejected);
    }

    private static BigDecimal normalize(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTotalPaid() {
        return totalPaid;
    }

    public BigDecimal getTotalPending() {
        return totalPending;
    }

    public BigDecimal getTotalRejected() {
        return totalRejected;
    }
}
