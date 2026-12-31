package com.dlocal.pm.infrastructure.adapter.out.persistence;

import com.dlocal.pm.domain.exception.DuplicateTransactionException;
import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.StatusUpdate;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.model.TransactionStatus;
import com.dlocal.pm.infrastructure.adapter.out.id.UuidV7Generator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcTransactionRepositoryTest {
    private JdbcTemplate jdbcTemplate;
    private JdbcTransactionRepository repository;
    private UuidV7Generator idGenerator;

    @BeforeEach
    void setUp() {
        String dbName = "pm_test_" + UUID.randomUUID().toString().replace("-", "");
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + dbName + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute(
                "CREATE TABLE transactions ("
                        + "id BINARY(16) NOT NULL, "
                        + "merchant_id VARCHAR(64) NOT NULL, "
                        + "transaction_id VARCHAR(128) NOT NULL, "
                        + "amount_usd DECIMAL(19, 2) NOT NULL, "
                        + "status VARCHAR(16) NOT NULL, "
                        + "created_at TIMESTAMP NOT NULL, "
                        + "PRIMARY KEY (id), "
                        + "CONSTRAINT uk_merchant_transaction UNIQUE (merchant_id, transaction_id)"
                        + ")"
        );
        repository = new JdbcTransactionRepository(jdbcTemplate);
        idGenerator = new UuidV7Generator();
    }

    @Test
    void saveAndFindByIdAndMerchantExternalId() {
        TransactionId id = idGenerator.nextId();
        MerchantId merchantId = MerchantId.of("merchant-1");
        ExternalTransactionId extId = ExternalTransactionId.of("tx-100");
        Instant createdAt = Instant.parse("2026-06-01T10:00:00Z");

        Transaction tx = Transaction.createPending(
                id,
                merchantId,
                extId,
                Money.positiveUsd(new BigDecimal("123.45")),
                createdAt
        );
        repository.save(tx);

        Optional<Transaction> byId = repository.findById(id);
        assertTrue(byId.isPresent());
        assertEquals(id, byId.get().getId());
        assertEquals(merchantId, byId.get().getMerchantId());
        assertEquals(extId, byId.get().getExternalTransactionId());
        assertEquals(new BigDecimal("123.45"), byId.get().getAmountUsd().getAmount());
        assertEquals(TransactionStatus.PENDING, byId.get().getStatus());
        assertEquals(createdAt, byId.get().getCreatedAt());

        Optional<Transaction> byMerchantAndExt = repository.findByMerchantAndExternalId(merchantId, extId);
        assertTrue(byMerchantAndExt.isPresent());
        assertEquals(id, byMerchantAndExt.get().getId());

        assertFalse(repository.findById(idGenerator.nextId()).isPresent());
    }

    @Test
    void saveDuplicateMerchantAndExternalIdThrowsDuplicateTransactionException() {
        MerchantId merchantId = MerchantId.of("merchant-1");
        ExternalTransactionId extId = ExternalTransactionId.of("dup-tx");
        Instant now = Instant.parse("2026-06-01T10:00:00Z");

        Transaction first = Transaction.createPending(
                idGenerator.nextId(), merchantId, extId, Money.positiveUsd(new BigDecimal("10.00")), now);
        Transaction duplicate = Transaction.createPending(
                idGenerator.nextId(), merchantId, extId, Money.positiveUsd(new BigDecimal("20.00")), now);

        repository.save(first);
        assertThrows(DuplicateTransactionException.class, () -> repository.save(duplicate));
    }

    @Test
    void aggregateBalanceGroupsByStatusWithinDateRange() {
        MerchantId m1 = MerchantId.of("merchant-1");
        MerchantId m2 = MerchantId.of("merchant-2");
        Instant inRange1 = Instant.parse("2026-06-10T08:00:00Z");
        Instant inRange2 = Instant.parse("2026-06-10T12:00:00Z");
        Instant outOfRange = Instant.parse("2026-06-12T00:00:00Z");

        Transaction paid = Transaction.rehydrate(idGenerator.nextId(), m1, ExternalTransactionId.of("t1"),
                Money.usd(new BigDecimal("100.00")), TransactionStatus.PAID, inRange1);
        Transaction pending = Transaction.rehydrate(idGenerator.nextId(), m1, ExternalTransactionId.of("t2"),
                Money.usd(new BigDecimal("25.50")), TransactionStatus.PENDING, inRange2);
        Transaction rejected = Transaction.rehydrate(idGenerator.nextId(), m1, ExternalTransactionId.of("t3"),
                Money.usd(new BigDecimal("50.25")), TransactionStatus.REJECTED, inRange2);
        Transaction later = Transaction.rehydrate(idGenerator.nextId(), m1, ExternalTransactionId.of("t4"),
                Money.usd(new BigDecimal("999.00")), TransactionStatus.PAID, outOfRange);
        Transaction otherMerchant = Transaction.rehydrate(idGenerator.nextId(), m2, ExternalTransactionId.of("t1"),
                Money.usd(new BigDecimal("500.00")), TransactionStatus.PAID, inRange1);

        repository.save(paid);
        repository.save(pending);
        repository.save(rejected);
        repository.save(later);
        repository.save(otherMerchant);

        DateRange range = DateRange.of(
                Instant.parse("2026-06-10T00:00:00Z"),
                Instant.parse("2026-06-10T23:59:59Z")
        );
        BalanceSummary summary = repository.aggregateBalance(m1, range);

        assertEquals(new BigDecimal("100.00"), summary.getTotalPaid());
        assertEquals(new BigDecimal("25.50"), summary.getTotalPending());
        assertEquals(new BigDecimal("50.25"), summary.getTotalRejected());

        BalanceSummary empty = repository.aggregateBalance(MerchantId.of("nobody"), range);
        assertEquals(BalanceSummary.zero(), empty);
    }

    @Test
    void findIdsByStatusAndConditionalBatchUpdate() {
        MerchantId m1 = MerchantId.of("merchant-1");
        Instant now = Instant.parse("2026-06-10T08:00:00Z");

        TransactionId pending1 = idGenerator.nextId();
        TransactionId pending2 = idGenerator.nextId();
        TransactionId alreadyPaid = idGenerator.nextId();

        repository.save(Transaction.createPending(pending1, m1, ExternalTransactionId.of("p1"),
                Money.positiveUsd(new BigDecimal("10.00")), now));
        repository.save(Transaction.createPending(pending2, m1, ExternalTransactionId.of("p2"),
                Money.positiveUsd(new BigDecimal("20.00")), now));
        repository.save(Transaction.rehydrate(alreadyPaid, m1, ExternalTransactionId.of("paid1"),
                Money.usd(new BigDecimal("30.00")), TransactionStatus.PAID, now));

        List<TransactionId> pendingIds = repository.findIdsByStatus(TransactionStatus.PENDING, 10);
        assertEquals(Arrays.asList(pending1, pending2), pendingIds);

        int[] updated = repository.updateStatusesIfPending(Arrays.asList(
                new StatusUpdate(pending1, TransactionStatus.PAID),
                new StatusUpdate(pending2, TransactionStatus.REJECTED),
                new StatusUpdate(alreadyPaid, TransactionStatus.REJECTED)
        ));

        assertArrayEquals(new int[]{1, 1, 0}, updated);
        assertEquals(TransactionStatus.PAID, repository.findById(pending1).get().getStatus());
        assertEquals(TransactionStatus.REJECTED, repository.findById(pending2).get().getStatus());
        assertEquals(TransactionStatus.PAID, repository.findById(alreadyPaid).get().getStatus());
    }
}
