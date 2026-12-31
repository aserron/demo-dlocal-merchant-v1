package com.dlocal.pm.domain.service;

import com.dlocal.pm.domain.model.TransactionStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SettlementPolicyTest {

    @Test
    void returnsPaidBelowThreshold() {
        assertEquals(TransactionStatus.PAID, new SettlementPolicy(() -> 0.0d).decideOutcome());
        assertEquals(TransactionStatus.PAID, new SettlementPolicy(() -> 0.6999d).decideOutcome());
    }

    @Test
    void returnsRejectedAtOrAboveThreshold() {
        assertEquals(TransactionStatus.REJECTED, new SettlementPolicy(() -> 0.7d).decideOutcome());
        assertEquals(TransactionStatus.REJECTED, new SettlementPolicy(() -> 0.9999d).decideOutcome());
    }
}
