package com.dlocal.merchant.infrastructure.adapter.out.persistence;

import com.dlocal.merchant.domain.model.MerchantId;
import com.dlocal.merchant.domain.port.out.MerchantRepository;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Objects;

public class JdbcMerchantRepository implements MerchantRepository {
    private static final String EXISTS_SQL = "SELECT 1 FROM merchants WHERE id = ? LIMIT 1";

    private final JdbcTemplate jdbcTemplate;

    public JdbcMerchantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate is required");
    }

    @Override
    public boolean existsById(MerchantId id) {
        List<Integer> matches = jdbcTemplate.query(EXISTS_SQL, (rs, rowNum) -> rs.getInt(1), id.value());
        return !matches.isEmpty();
    }
}
