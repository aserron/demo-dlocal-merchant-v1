package com.dlocal.simulator.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SimulatorMetricsTest {

    @Test
    @SuppressWarnings("unchecked")
    void tracksSalesDuplicatesErrorsAndStatusCounts() {
        SimulatorMetrics metrics = new SimulatorMetrics();
        metrics.recordSaleOk("m1|tx1", "id-1", false, 10, "sale 1");
        metrics.recordSaleOk("m1|tx1", "id-1", true, 20, "dup match");
        metrics.recordSaleOk("m1|tx1", "id-wrong", true, 30, "dup mismatch");
        metrics.record422(40, "unknown merchant");
        metrics.recordError(100, "timeout");

        metrics.updateTransactionStatus("id-1", "PAID");

        Map<String, Object> snap = metrics.snapshot(true);
        assertEquals(5L, snap.get("totalSent"));
        assertEquals(3L, snap.get("ok200"));
        assertEquals(1L, snap.get("duplicatesMatched"));
        assertEquals(1L, snap.get("duplicateMismatches"));
        assertEquals(1L, snap.get("unprocessable422"));
        assertEquals(1L, snap.get("errors"));
        assertEquals(40L, snap.get("avgLatencyMs"));
        assertEquals(100L, snap.get("p95LatencyMs"));

        Map<String, Long> statuses = (Map<String, Long>) snap.get("statusCounts");
        assertEquals(1L, statuses.get("PAID"));
        assertEquals(0L, statuses.get("PENDING"));
    }

    @Test
    void resetsAllCountersAndTrackedTransactions() {
        SimulatorMetrics metrics = new SimulatorMetrics();
        metrics.recordSaleOk("m1|tx1", "id-1", false, 15, "sale");
        metrics.reset();

        Map<String, Object> snap = metrics.snapshot(false);
        assertEquals(0L, snap.get("totalSent"));
        assertEquals(0, metrics.getTrackedIds().size());
    }
}
