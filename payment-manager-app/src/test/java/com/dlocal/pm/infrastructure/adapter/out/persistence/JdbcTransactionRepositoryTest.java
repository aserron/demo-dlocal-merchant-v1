package com.dlocal.pm.infrastructure.adapter.out.persistence;

import com.dlocal.pm.domain.exception.DuplicateTransactionException;
import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.StatusUpdate;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionStatus;
import com.dlocal.pm.infrastructure.adapter.out.id.UuidV7Generator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcTransactionRepositoryTest {

    private JdbcTransactionRepository repository;
    private UuidV7Generator idGenerator;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:pm_test;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbcTemplate = new JdbcTemplate(ds);
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS transactions ("
                + "id BINARY(16) NOT NULL PRIMARY KEY, "
                + "merchant_id VARCHAR(64) NOT NULL, "
                + "transaction_id VARCHAR(128) NOT NULL, "
                + "amount_usd DECIMAL(19, 2) NOT NULL, "
                + "status VARCHAR(16) NOT NULL, "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "UNIQUE KEY uk_merchant_transaction (merchant_id, transaction_id))");
        jdbcTemplate.execute("DELETE FROM transactions");
        repository = new JdbcTransactionRepository(jdbcTemplate);
        idGenerator = new UuidV7Generator();
    }

    @Test
    void insertsAndRetrievesBinary16Transaction() {
        Transaction tx = Transaction.createPending(
                idGenerator.nextId(),
                MerchantId.of("merchant-1"),
                ExternalTransactionId.of("ext-1"),
                Money.ofPositive(new BigDecimal("42.50")),
                Instant.parse("2026-06-01T10:00:00Z")
        );

        repository.insert(tx);

        Transaction found = repository.findById(tx.getId()).orElseThrow(AssertionError::new);
        assertEquals(tx.getId(), found.getId());
        assertEquals(tx.getMerchantId(), found.getMerchantId());
        assertEquals(tx.getExternalTransactionId(), found.getExternalTransactionId());
        assertEquals(new BigDecimal("42.50"), found.getAmountUsd().amount());
        assertEquals(TransactionStatus.PENDING, found.getStatus());
    }

    @Test
    void enforcesUniqueMerchantAndTransactionId() {
        Transaction first = Transaction.createPending(
                idGenerator.nextId(),
                MerchantId.of("merchant-1"),
                ExternalTransactionId.of("dup-1"),
                Money.ofPositive(new BigDecimal("10.00")),
                Instant.parse("2026-06-01T10:00:00Z")
        );
        Transaction duplicate = Transaction.createPending(
                idGenerator.nextId(),
                MerchantId.of("merchant-1"),
                ExternalTransactionId.of("dup-1"),
                Money.ofPositive(new BigDecimal("20.00")),
                Instant.parse("2026-06-01T10:05:00Z")
        );

        repository.insert(first);
        assertThrows(DuplicateTransactionException.class, () -> repository.insert(duplicate));
    }

    @Test
    void aggregatesBalanceWithinRangeAndDefaultsEmptyBucketsToZero() {
        MerchantId m1 = MerchantId.of("merchant-1");
        Transaction pending = Transaction.createPending(
                idGenerator.nextId(), m1, ExternalTransactionId.of("t1"),
                Money.ofPositive(new BigDecimal("10.00")), Instant.parse("2026-06-01T12:00:00Z"));
        Transaction paid = Transaction.createPending(
                idGenerator.nextId(), m1, ExternalTransactionId.of("t2"),
                Money.ofPositive(new BigDecimal("25.50")), Instant.parse("2026-06-02T12:00:00Z"));
        Transaction outOfRange = Transaction.createPending(
                idGenerator.nextId(), m1, ExternalTransactionId.of("t3"),
                Money.ofPositive(new BigDecimal("99.00")), Instant.parse("2026-07-01T12:00:00Z"));

        repository.insert(pending);
        repository.insert(paid);
        repository.insert(outOfRange);
        repository.updateStatusesIfPending(Collections.singletonList(new StatusUpdate(paid.getId(), TransactionStatus.PAID)));

        BalanceSummary summary = repository.getBalance(m1,
                DateRange.of(Instant.parse("2026-06-01T00:00:00Z"), Instant.parse("2026-06-10T00:00:00Z")));

        assertEquals(new BigDecimal("25.50"), summary.getTotalPaid());
        assertEquals(new BigDecimal("10.00"), summary.getTotalPending());
        assertEquals(new BigDecimal("0.00"), summary.getTotalRejected());
    }

    @Test
    void updatesOnlyPendingTransactions() {
        MerchantId m1 = MerchantId.of("merchant-1");
        Transaction tx = Transaction.createPending(
                idGenerator.nextId(), m1, ExternalTransactionId.of("t-settle"),
                Money.ofPositive(new BigDecimal("15.00")), Instant.parse("2026-06-01T12:00:00Z"));
        repository.insert(tx);

        List<Transaction> pending = repository.findAllPending();
        assertEquals(1, pending.size());

        int[] firstRun = repository.updateStatusesIfPending(
                Collections.singletonList(new StatusUpdate(tx.getId(), TransactionStatus.PAID)));
        assertEquals(1, firstRun[0]);

        int[] secondRun = repository.updateStatusesIfPending(
                Arrays.asList(new StatusUpdate(tx.getId(), TransactionStatus.REJECTED)));
        assertEquals(0, secondRun[0]);

        assertEquals(TransactionStatus.PAID, repository.findById(tx.getId()).get().getStatus());
        assertTrue(repository.findAllPending().isEmpty());
    }
}
