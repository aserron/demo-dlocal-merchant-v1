package com.dlocal.simulator.service;

import com.dlocal.simulator.model.SimulatorConfig;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class SimulatorEngine {
    private final SimulatorMetrics metrics;
    private final RestTemplate restTemplate;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService workers = Executors.newFixedThreadPool(8);
    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile SimulatorConfig config = new SimulatorConfig();
    private ScheduledFuture<?> scheduledTask;

    public SimulatorEngine(SimulatorMetrics metrics) {
        this.metrics = metrics;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    public SimulatorConfig getConfig() {
        return config;
    }

    public synchronized void start(SimulatorConfig updatedConfig) {
        if (updatedConfig != null) {
            this.config = updatedConfig;
        }
        stop();
        running.set(true);
        long periodMs = Math.max(20L, 1000L / config.getRps());
        scheduledTask = scheduler.scheduleAtFixedRate(
                () -> workers.submit(this::executeOneSale), 0, periodMs, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        running.set(false);
        if (scheduledTask != null) {
            scheduledTask.cancel(false);
            scheduledTask = null;
        }
    }

    public void burst(int count, SimulatorConfig override) {
        if (override != null) {
            this.config = override;
        }
        int safeCount = Math.max(1, Math.min(200, count));
        for (int i = 0; i < safeCount; i++) {
            workers.submit(this::executeOneSale);
        }
    }

    public int refreshStatuses() {
        String baseUrl = config.getPmBaseUrl();
        List<String> ids = metrics.getTrackedIds();
        int checked = 0;
        for (String id : ids) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> body = restTemplate.getForObject(baseUrl + "/status/{id}", Map.class, id);
                if (body != null && body.get("status") != null) {
                    metrics.updateTransactionStatus(id, String.valueOf(body.get("status")));
                    checked++;
                }
            } catch (Exception ignored) {
                // Skip transient errors during status polling
            }
        }
        return checked;
    }

    public Map<String, Object> fetchBalances() {
        String baseUrl = config.getPmBaseUrl();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        String from = today.minusDays(1).toString();
        String to = today.plusDays(1).toString();
        Map<String, Object> result = new LinkedHashMap<>();
        for (String merchantId : config.getMerchants()) {
            try {
                Object balance = restTemplate.getForObject(
                        baseUrl + "/balance?merchant_id={m}&from={f}&to={t}",
                        Object.class, merchantId, from, to);
                result.put(merchantId, balance);
            } catch (Exception ex) {
                Map<String, String> err = new LinkedHashMap<>();
                err.put("error", ex.getMessage());
                result.put(merchantId, err);
            }
        }
        return result;
    }

    public Map<String, Object> snapshot() {
        Map<String, Object> snap = metrics.snapshot(running.get());
        snap.put("config", config);
        return snap;
    }

    public void reset() {
        metrics.reset();
    }

    public void shutdown() {
        stop();
        scheduler.shutdownNow();
        workers.shutdownNow();
    }

    private void executeOneSale() {
        SimulatorConfig cfg = config;
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        boolean sendUnknown = rng.nextInt(100) < cfg.getUnknownMerchantPercent();
        boolean sendDuplicate = !sendUnknown && rng.nextInt(100) < cfg.getDuplicatePercent();

        String merchantId;
        String txId;
        boolean isDuplicate = false;

        if (sendUnknown) {
            merchantId = "unknown-" + rng.nextInt(100, 999);
            txId = "sim-" + UUID.randomUUID();
        } else if (sendDuplicate) {
            SimulatorMetrics.SaleKey existing = metrics.randomRecentKey(rng.nextInt(0, Integer.MAX_VALUE));
            if (existing != null) {
                merchantId = existing.merchantId;
                txId = existing.transactionId;
                isDuplicate = true;
            } else {
                merchantId = pick(cfg.getMerchants(), rng);
                txId = "sim-" + UUID.randomUUID();
            }
        } else {
            merchantId = pick(cfg.getMerchants(), rng);
            txId = "sim-" + UUID.randomUUID();
        }

        String currency = pick(cfg.getCurrencies(), rng);
        BigDecimal amount = BigDecimal.valueOf(rng.nextDouble(5.0, 250.0)).setScale(2, RoundingMode.HALF_UP);
        String key = merchantId + "|" + txId;
        String detail = "POST /sale " + merchantId + " " + amount + " " + currency + " tx=" + shortId(txId);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("currency", currency);
        payload.put("amount", amount);
        payload.put("transaction_id", txId);
        payload.put("merchant_id", merchantId);

        long startNs = System.nanoTime();
        try {
            @SuppressWarnings("rawtypes")
            ResponseEntity<Map> response = restTemplate.postForEntity(cfg.getPmBaseUrl() + "/sale", payload, Map.class);
            long latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
            Object returnedId = response.getBody() == null ? null : response.getBody().get("id");
            metrics.recordSaleOk(key, String.valueOf(returnedId), isDuplicate, latencyMs, detail);
        } catch (HttpClientErrorException.UnprocessableEntity ex) {
            long latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
            metrics.record422(latencyMs, detail);
        } catch (Exception ex) {
            long latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
            metrics.recordError(latencyMs, detail + " -> " + ex.getClass().getSimpleName());
        }
    }

    private static String pick(List<String> list, ThreadLocalRandom rng) {
        return list.get(rng.nextInt(list.size()));
    }

    private static String shortId(String id) {
        return id.length() > 14 ? id.substring(0, 14) : id;
    }
}
