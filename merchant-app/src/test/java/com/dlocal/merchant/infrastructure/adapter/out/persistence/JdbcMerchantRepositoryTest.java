package com.dlocal.merchant.infrastructure.adapter.out.persistence;

import com.dlocal.merchant.domain.model.MerchantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcMerchantRepositoryTest {

    private JdbcMerchantRepository repository;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:merchant_test;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbcTemplate = new JdbcTemplate(ds);
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS merchants ("
                + "id VARCHAR(64) NOT NULL PRIMARY KEY, "
                + "name VARCHAR(255) NOT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        jdbcTemplate.execute("DELETE FROM merchants");
        jdbcTemplate.update("INSERT INTO merchants (id, name) VALUES (?, ?)", "merchant-1", "Merchant One");
        repository = new JdbcMerchantRepository(jdbcTemplate);
    }

    @Test
    void detectsExistingMerchant() {
        assertTrue(repository.existsById(MerchantId.of("merchant-1")));
    }

    @Test
    void returnsFalseForUnknownMerchant() {
        assertFalse(repository.existsById(MerchantId.of("merchant-999")));
    }
}
