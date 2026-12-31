package com.dlocal.merchant.infrastructure.config;

import com.dlocal.merchant.application.port.in.CheckMerchantUseCase;
import com.dlocal.merchant.application.service.CheckMerchantService;
import com.dlocal.merchant.domain.port.out.MerchantRepository;
import com.dlocal.merchant.infrastructure.adapter.out.persistence.JdbcMerchantRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;

@Configuration
@EnableTransactionManagement
@PropertySource(value = "classpath:application.properties", ignoreResourceNotFound = true)
public class MerchantAppConfig {

    @Bean(destroyMethod = "close")
    public DataSource dataSource(Environment env) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(resolve(env, "DB_URL", "db.url",
                "jdbc:mysql://localhost:3306/merchant_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"));
        config.setUsername(resolve(env, "DB_USER", "db.user", "dlocal"));
        config.setPassword(resolve(env, "DB_PASSWORD", "db.password", "dlocal"));
        config.setMaximumPoolSize(Integer.parseInt(resolve(env, "DB_POOL_SIZE", "db.pool.size", "10")));
        config.setPoolName("merchant-hikari-pool");
        return new HikariDataSource(config);
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    public MerchantRepository merchantRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcMerchantRepository(jdbcTemplate);
    }

    @Bean
    public CheckMerchantUseCase checkMerchantUseCase(MerchantRepository merchantRepository) {
        return new CheckMerchantService(merchantRepository);
    }

    private String resolve(Environment env, String envKey, String propKey, String fallback) {
        String fromEnv = System.getenv(envKey);
        if (fromEnv != null && !fromEnv.trim().isEmpty()) {
            return fromEnv.trim();
        }
        return env.getProperty(propKey, fallback);
    }
}
