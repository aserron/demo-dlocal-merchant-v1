package com.dlocal.simulator.service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class SimulatorMetrics {
    private static final int MAX_LATENCIES = 500;
    private static final int MAX_LOGS = 80;

    private final AtomicLong totalSent = new AtomicLong();
    private final AtomicLong ok200 = new AtomicLong();
    private final AtomicLong duplicatesMatched = new AtomicLong();
    private final AtomicLong duplicateMismatches = new AtomicLong();
    private final AtomicLong unprocessable422 = new AtomicLong();
    private final AtomicLong errors = new AtomicLong();

    private final Deque<Long> latenciesMs = new ArrayDeque<>(MAX_LATENCIES);
    private final Deque<LogEntry> logs = new ArrayDeque<>(MAX_LOGS);

    private final Map<String, String> trackedStatuses = new ConcurrentHashMap<>();
    private final Map<String, String> sentTxToId = new ConcurrentHashMap<>();
    private final List<SaleKey> recentKeys = Collections.synchronizedList(new ArrayList<>());

    public void recordSaleOk(String key, String returnedId, boolean wasDuplicate, long latencyMs, String detail) {
        totalSent.incrementAndGet();
        ok200.incrementAndGet();
        recordLatency(latencyMs);

        if (wasDuplicate) {
            String previousId = sentTxToId.get(key);
            if (previousId != null && previousId.equals(returnedId)) {
                duplicatesMatched.incrementAndGet();
                addLog("DUP_OK", detail + " -> id=" + returnedId + " (" + latencyMs + "ms)");
            } else {
                duplicateMismatches.incrementAndGet();
                addLog("DUP_ERR", detail + " -> expected=" + previousId + " got=" + returnedId);
            }
        } else {
            sentTxToId.put(key, returnedId);
            trackedStatuses.putIfAbsent(returnedId, "PENDING");
            String[] parts = key.split("\\|", 2);
            if (parts.length == 2) {
                synchronized (recentKeys) {
                    recentKeys.add(new SaleKey(parts[0], parts[1]));
                    if (recentKeys.size() > 500) {
                        recentKeys.remove(0);
                    }
                }
            }
            addLog("200", detail + " -> id=" + returnedId + " (" + latencyMs + "ms)");
        }
    }

    public void record422(long latencyMs, String detail) {
        totalSent.incrementAndGet();
        unprocessable422.incrementAndGet();
        recordLatency(latencyMs);
        addLog("422", detail + " (" + latencyMs + "ms)");
    }

    public void recordError(long latencyMs, String detail) {
        totalSent.incrementAndGet();
        errors.incrementAndGet();
        recordLatency(latencyMs);
        addLog("ERR", detail + " (" + latencyMs + "ms)");
    }

    public void updateTransactionStatus(String id, String status) {
        if (id != null && status != null) {
            trackedStatuses.put(id, status);
        }
    }

    public List<String> getTrackedIds() {
        return new ArrayList<>(trackedStatuses.keySet());
    }

    public SaleKey randomRecentKey(int index) {
        synchronized (recentKeys) {
            if (recentKeys.isEmpty()) {
                return null;
            }
            return recentKeys.get(Math.abs(index) % recentKeys.size());
        }
    }

    public synchronized void reset() {
        totalSent.set(0);
        ok200.set(0);
        duplicatesMatched.set(0);
        duplicateMismatches.set(0);
        unprocessable422.set(0);
        errors.set(0);
        latenciesMs.clear();
        logs.clear();
        trackedStatuses.clear();
        sentTxToId.clear();
        recentKeys.clear();
    }

    public Map<String, Object> snapshot(boolean running) {
        long minLatency = 0;
        long p50Latency = 0;
        long avgLatency = 0;
        long p95Latency = 0;
        long p99Latency = 0;
        long maxLatency = 0;
        int sampleCount = 0;
        synchronized (latenciesMs) {
            if (!latenciesMs.isEmpty()) {
                long[] arr = new long[latenciesMs.size()];
                int i = 0;
                long sum = 0;
                for (Long v : latenciesMs) {
                    arr[i++] = v;
                    sum += v;
                }
                Arrays.sort(arr);
                sampleCount = arr.length;
                minLatency = arr[0];
                maxLatency = arr[arr.length - 1];
                avgLatency = sum / arr.length;
                p50Latency = percentile(arr, 0.50);
                p95Latency = percentile(arr, 0.95);
                p99Latency = percentile(arr, 0.99);
            }
        }

        long pending = 0;
        long paid = 0;
        long rejected = 0;
        for (String status : trackedStatuses.values()) {
            if ("PAID".equals(status)) {
                paid++;
            } else if ("REJECTED".equals(status)) {
                rejected++;
            } else {
                pending++;
            }
        }

        List<LogEntry> recentLogs;
        synchronized (logs) {
            recentLogs = new ArrayList<>(logs);
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("running", running);
        map.put("totalSent", totalSent.get());
        map.put("ok200", ok200.get());
        map.put("duplicatesMatched", duplicatesMatched.get());
        map.put("duplicateMismatches", duplicateMismatches.get());
        map.put("unprocessable422", unprocessable422.get());
        map.put("errors", errors.get());
        map.put("latencySampleCount", sampleCount);
        map.put("minLatencyMs", minLatency);
        map.put("p50LatencyMs", p50Latency);
        map.put("avgLatencyMs", avgLatency);
        map.put("p95LatencyMs", p95Latency);
        map.put("p99LatencyMs", p99Latency);
        map.put("maxLatencyMs", maxLatency);
        map.put("statusCounts", createStatusMap(pending, paid, rejected));
        map.put("logs", recentLogs);
        return map;
    }

    private static long percentile(long[] sorted, double p) {
        int index = (int) Math.ceil(sorted.length * p) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, index))];
    }

    private Map<String, Long> createStatusMap(long pending, long paid, long rejected) {
        Map<String, Long> statuses = new LinkedHashMap<>();
        statuses.put("PENDING", pending);
        statuses.put("PAID", paid);
        statuses.put("REJECTED", rejected);
        return statuses;
    }

    private void recordLatency(long latencyMs) {
        synchronized (latenciesMs) {
            if (latenciesMs.size() >= MAX_LATENCIES) {
                latenciesMs.removeFirst();
            }
            latenciesMs.addLast(Math.max(0, latencyMs));
        }
    }

    private void addLog(String code, String message) {
        synchronized (logs) {
            if (logs.size() >= MAX_LOGS) {
                logs.removeLast();
            }
            logs.addFirst(new LogEntry(Instant.now().toString(), code, message));
        }
    }

    public static final class SaleKey {
        public final String merchantId;
        public final String transactionId;

        public SaleKey(String merchantId, String transactionId) {
            this.merchantId = merchantId;
            this.transactionId = transactionId;
        }
    }

    public static final class LogEntry {
        public final String time;
        public final String code;
        public final String message;

        public LogEntry(String time, String code, String message) {
            this.time = time;
            this.code = code;
            this.message = message;
        }
    }
}
