package com.dlocal.pm.infrastructure.adapter.out.persistence;

import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.model.TransactionStatus;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

public class TransactionRowMapper implements RowMapper<Transaction> {
    @Override
    public Transaction mapRow(ResultSet rs, int rowNum) throws SQLException {
        byte[] idBytes = rs.getBytes("id");
        Timestamp createdAt = rs.getTimestamp("created_at");
        return Transaction.reconstitute(
                TransactionId.of(UuidBinaryConverter.fromBytes(idBytes)),
                MerchantId.of(rs.getString("merchant_id")),
                ExternalTransactionId.of(rs.getString("transaction_id")),
                Money.ofZeroOrPositive(rs.getBigDecimal("amount_usd")),
                TransactionStatus.valueOf(rs.getString("status")),
                createdAt.toInstant()
        );
    }
}
