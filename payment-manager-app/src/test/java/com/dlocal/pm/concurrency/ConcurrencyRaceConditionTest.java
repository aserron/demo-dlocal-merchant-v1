package com.dlocal.pm.concurrency;

import com.dlocal.pm.application.port.in.CreateSaleUseCase.CreateSaleCommand;
import com.dlocal.pm.application.service.CreateSaleService;
import com.dlocal.pm.application.service.ProcessPendingTransactionsService;
import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.port.out.DomainEventPublisher;
import com.dlocal.pm.domain.port.out.ExchangeRatePort;
import com.dlocal.pm.domain.port.out.MerchantVerificationPort;
import com.dlocal.pm.domain.service.SettlementPolicy;
import com.dlocal.pm.infrastructure.adapter.out.http.FixerExchangeRateAdapter;
import com.dlocal.pm.infrastructure.adapter.out.id.UuidV7Generator;
import com.dlocal.pm.infrastructure.adapter.out.persistence.JdbcTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * True multi-threaded concurrency tests using ExecutorService + CountDownLatch barriers.
 */
class ConcurrencyRaceConditionTest {

    @Test
    void fixerSingleFlightRefreshCallsApiOnceAndServesUpdatedValueToAllWaiters() throws Exception {
        int threads = 8;
        RestTemplate restTemplate = mock(RestTemplate.class);
        AtomicInteger apiCalls = new AtomicInteger(0);

        when(restTemplate.getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class)))
                .thenAnswer(invocation -> {
                    apiCalls.incrementAndGet();
                    Thread.sleep(150);
                    FixerExchangeRateAdapter.FixerResponse response = new FixerExchangeRateAdapter.FixerResponse();
                    response.success = true;
                    response.base = "EUR";
                    Map<String, BigDecimal> rates = new HashMap<>();
                    rates.put("EUR", BigDecimal.ONE);
                    rates.put("USD", new BigDecimal("1.25"));
                    response.rates = rates;
                    return response;
                });

        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "key",
                Duration.ofSeconds(30), Duration.ofSeconds(300), Duration.ofSeconds(10),
                Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC));

        List<BigDecimal> results = runConcurrently(threads,
                () -> adapter.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("10"))).amount());

        assertEquals(1, apiCalls.get(), "fixer.io must be called exactly once for simultaneous cache-miss waiters");
        for (BigDecimal amount : results) {
            assertEquals(new BigDecimal("12.50"), amount);
        }
    }

    @Test
    void uuidV7GeneratorProducesZeroDuplicatesUnderContention() throws Exception {
        int threads = 8;
        int perThread = 250;
        UuidV7Generator generator = new UuidV7Generator();

        List<Set<TransactionId>> batches = runConcurrently(threads, () -> {
            Set<TransactionId> ids = new HashSet<>();
            for (int i = 0; i < perThread; i++) {
                ids.add(generator.nextId());
            }
            return ids;
        });

        Set<TransactionId> all = new HashSet<>();
        for (Set<TransactionId> batch : batches) {
            all.addAll(batch);
        }
        assertEquals(threads * perThread, all.size());
    }

    @Test
    void concurrentDuplicateSalesInsertOnceAndReturnIdenticalId() throws Exception {
        JdbcTemplate jdbc = createInMemoryTxDb("pm_race_sale");
        JdbcTransactionRepository repository = new JdbcTransactionRepository(jdbc);
        MerchantVerificationPort merchantPort = merchantId -> true;
        ExchangeRatePort fxPort = (currency, amount) -> amount;
        DomainEventPublisher noOpPublisher = event -> { };
        CreateSaleService service = new CreateSaleService(
                merchantPort, repository, fxPort, new UuidV7Generator(), noOpPublisher,
                Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC));

        int threads = 8;
        List<TransactionId> returnedIds = runConcurrently(threads, () ->
                service.createSale(new CreateSaleCommand("USD", new BigDecimal("50.00"), "same-tx", "merchant-1")));

        assertEquals(1, new HashSet<>(returnedIds).size(), "All concurrent callers must receive the same UUIDv7");
        Integer rowCount = jdbc.queryForObject("SELECT COUNT(*) FROM transactions", Integer.class);
        assertEquals(1, rowCount);
    }

    @Test
    void concurrentBatchWorkersSettleEachPendingTransactionExactlyOnce() throws Exception {
        JdbcTemplate jdbc = createInMemoryTxDb("pm_race_batch");
        JdbcTransactionRepository repository = new JdbcTransactionRepository(jdbc);
        UuidV7Generator idGenerator = new UuidV7Generator();
        Instant now = Instant.parse("2026-12-31T05:00:00Z");

        int totalPending = 20;
        for (int i = 0; i < totalPending; i++) {
            repository.insert(Transaction.createPending(
                    idGenerator.nextId(),
                    MerchantId.of("merchant-1"),
                    ExternalTransactionId.of("batch-tx-" + i),
                    Money.ofPositive(new BigDecimal("10.00")),
                    now));
        }

        AtomicInteger settledEvents = new AtomicInteger(0);
        ProcessPendingTransactionsService batchService = new ProcessPendingTransactionsService(
                repository,
                new SettlementPolicy(() -> 0.5d),
                event -> settledEvents.incrementAndGet(),
                Clock.fixed(now, ZoneOffset.UTC));

        List<Integer> settledCounts = runConcurrently(2, batchService::processPending);

        int totalUpdated = settledCounts.stream().mapToInt(Integer::intValue).sum();
        assertEquals(totalPending, totalUpdated, "Combined updates across workers must equal initial PENDING count");
        assertEquals(totalPending, settledEvents.get(), "Each settled row must publish exactly one event");
        assertTrue(repository.findAllPending().isEmpty());
    }

    private static JdbcTemplate createInMemoryTxDb(String name) {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:" + name + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE IF NOT EXISTS transactions ("
                + "id BINARY(16) NOT NULL PRIMARY KEY, "
                + "merchant_id VARCHAR(64) NOT NULL, "
                + "transaction_id VARCHAR(128) NOT NULL, "
                + "amount_usd DECIMAL(19, 2) NOT NULL, "
                + "status VARCHAR(16) NOT NULL, "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "UNIQUE KEY uk_merchant_transaction (merchant_id, transaction_id))");
        jdbc.execute("DELETE FROM transactions");
        return jdbc;
    }

    private static <T> List<T> runConcurrently(int threads, CheckedCallable<T> task) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    return task.call();
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS), "Worker threads did not reach barrier in time");
            start.countDown();

            List<T> results = new ArrayList<>(threads);
            for (Future<T> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface CheckedCallable<T> {
        T call() throws Exception;
    }
}
