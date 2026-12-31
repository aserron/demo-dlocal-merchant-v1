package com.dlocal.pm.infrastructure.adapter.out.persistence;

import com.dlocal.pm.domain.exception.DuplicateTransactionException;
import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.StatusUpdate;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.port.out.TransactionRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class JdbcTransactionRepository implements TransactionRepository {

    private static final String SELECT_COLUMNS =
            "SELECT id, merchant_id, transaction_id, amount_usd, status, created_at FROM transactions ";

    private static final String FIND_BY_ID_SQL = SELECT_COLUMNS + "WHERE id = ?";

    private static final String FIND_BY_MERCHANT_AND_EXT_ID_SQL =
            SELECT_COLUMNS + "WHERE merchant_id = ? AND transaction_id = ?";

    private static final String INSERT_SQL =
            "INSERT INTO transactions (id, merchant_id, transaction_id, amount_usd, status, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";

    private static final String BALANCE_SQL =
            "SELECT "
                    + "COALESCE(SUM(CASE WHEN status = 'PAID'     THEN amount_usd ELSE 0 END), 0) AS total_paid, "
                    + "COALESCE(SUM(CASE WHEN status = 'PENDING'  THEN amount_usd ELSE 0 END), 0) AS total_pending, "
                    + "COALESCE(SUM(CASE WHEN status = 'REJECTED' THEN amount_usd ELSE 0 END), 0) AS total_rejected "
                    + "FROM transactions "
                    + "WHERE merchant_id = ? AND created_at >= ? AND created_at < ?";

    private static final String FIND_ALL_PENDING_SQL =
            SELECT_COLUMNS + "WHERE status = 'PENDING'";

    private static final String UPDATE_IF_PENDING_SQL =
            "UPDATE transactions SET status = ? WHERE id = ? AND status = 'PENDING'";

    private final JdbcTemplate jdbcTemplate;
    private final TransactionRowMapper rowMapper = new TransactionRowMapper();

    public JdbcTransactionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate is required");
    }

    @Override
    public Optional<Transaction> findById(TransactionId id) {
        List<Transaction> rows = jdbcTemplate.query(
                FIND_BY_ID_SQL, rowMapper, (Object) UuidBinaryConverter.toBytes(id.value()));
        return rows.stream().findFirst();
    }

    @Override
    public Optional<Transaction> findByMerchantAndExternalId(MerchantId merchantId, ExternalTransactionId txId) {
        List<Transaction> rows = jdbcTemplate.query(
                FIND_BY_MERCHANT_AND_EXT_ID_SQL, rowMapper, merchantId.value(), txId.value());
        return rows.stream().findFirst();
    }

    @Override
    public Transaction insert(Transaction tx) {
        try {
            jdbcTemplate.update(
                    INSERT_SQL,
                    UuidBinaryConverter.toBytes(tx.getId().value()),
                    tx.getMerchantId().value(),
                    tx.getExternalTransactionId().value(),
                    tx.getAmountUsd().amount(),
                    tx.getStatus().name(),
                    Timestamp.from(tx.getCreatedAt())
            );
            return tx;
        } catch (DuplicateKeyException ex) {
            throw new DuplicateTransactionException(
                    "Duplicate transaction for merchant=" + tx.getMerchantId()
                            + ", transaction_id=" + tx.getExternalTransactionId(), ex);
        }
    }

    @Override
    public BalanceSummary getBalance(MerchantId merchantId, DateRange range) {
        return jdbcTemplate.queryForObject(
                BALANCE_SQL,
                (rs, rowNum) -> new BalanceSummary(
                        rs.getBigDecimal("total_paid"),
                        rs.getBigDecimal("total_pending"),
                        rs.getBigDecimal("total_rejected")
                ),
                merchantId.value(),
                Timestamp.from(range.fromInclusive()),
                Timestamp.from(range.toExclusive())
        );
    }

    @Override
    public List<Transaction> findAllPending() {
        return jdbcTemplate.query(FIND_ALL_PENDING_SQL, rowMapper);
    }

    @Override
    public int[] updateStatusesIfPending(List<StatusUpdate> updates) {
        if (updates.isEmpty()) {
            return new int[0];
        }
        return jdbcTemplate.batchUpdate(UPDATE_IF_PENDING_SQL, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                StatusUpdate update = updates.get(i);
                ps.setString(1, update.getNewStatus().name());
                ps.setBytes(2, UuidBinaryConverter.toBytes(update.getId().value()));
            }

            @Override
            public int getBatchSize() {
                return updates.size();
            }
        });
    }
}
