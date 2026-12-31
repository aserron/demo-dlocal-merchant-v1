package com.dlocal.pm.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public class BalanceResponse {
    @JsonProperty("total_paid")
    private final BigDecimal totalPaid;
    @JsonProperty("total_pending")
    private final BigDecimal totalPending;
    @JsonProperty("total_rejected")
    private final BigDecimal totalRejected;

    public BalanceResponse(BigDecimal totalPaid, BigDecimal totalPending, BigDecimal totalRejected) {
        this.totalPaid = totalPaid;
        this.totalPending = totalPending;
        this.totalRejected = totalRejected;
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
