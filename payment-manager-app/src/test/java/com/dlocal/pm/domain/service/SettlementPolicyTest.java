package com.dlocal.pm.domain.service;

import com.dlocal.pm.domain.model.TransactionStatus;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementPolicyTest {

    @Test
    void returnsPaidBelowThresholdAndRejectedAtOrAboveThreshold() {
        assertEquals(TransactionStatus.PAID, new SettlementPolicy(() -> 0.0).decideNextStatus());
        assertEquals(TransactionStatus.PAID, new SettlementPolicy(() -> 0.6999).decideNextStatus());
        assertEquals(TransactionStatus.REJECTED, new SettlementPolicy(() -> 0.7).decideNextStatus());
        assertEquals(TransactionStatus.REJECTED, new SettlementPolicy(() -> 0.9999).decideNextStatus());
    }

    @Test
    void approximatesSeventyThirtyDistribution() {
        Random seeded = new Random(42L);
        SettlementPolicy policy = new SettlementPolicy(seeded::nextDouble);

        int total = 10_000;
        int paid = 0;
        for (int i = 0; i < total; i++) {
            if (policy.decideNextStatus() == TransactionStatus.PAID) {
                paid++;
            }
        }
        double paidRatio = (double) paid / total;
        assertTrue(paidRatio > 0.68 && paidRatio < 0.72,
                "Expected paid ratio around 0.70, got " + paidRatio);
    }

    @Test
    void rejectsOutOfRangeProbability() {
        assertThrows(IllegalArgumentException.class, () -> new SettlementPolicy(-0.1, () -> 0.5));
        assertThrows(IllegalArgumentException.class, () -> new SettlementPolicy(1.1, () -> 0.5));
    }
}
