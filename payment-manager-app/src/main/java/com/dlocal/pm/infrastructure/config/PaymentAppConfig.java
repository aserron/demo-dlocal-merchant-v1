package com.dlocal.pm.infrastructure.config;

import com.dlocal.pm.application.port.in.CreateSaleUseCase;
import com.dlocal.pm.application.port.in.GetBalanceUseCase;
import com.dlocal.pm.application.port.in.GetTransactionStatusUseCase;
import com.dlocal.pm.application.port.in.ProcessPendingTransactionsUseCase;
import com.dlocal.pm.application.service.CreateSaleService;
import com.dlocal.pm.application.service.GetBalanceService;
import com.dlocal.pm.application.service.GetTransactionStatusService;
import com.dlocal.pm.application.service.ProcessPendingTransactionsService;
import com.dlocal.pm.domain.port.out.DomainEventPublisher;
import com.dlocal.pm.domain.port.out.ExchangeRatePort;
import com.dlocal.pm.domain.port.out.IdGenerator;
import com.dlocal.pm.domain.port.out.MerchantVerificationPort;
import com.dlocal.pm.domain.port.out.TransactionRepository;
import com.dlocal.pm.domain.service.SettlementPolicy;
import com.dlocal.pm.infrastructure.adapter.out.event.AuditEventListener;
import com.dlocal.pm.infrastructure.adapter.out.event.SpringDomainEventPublisher;
import com.dlocal.pm.infrastructure.adapter.out.http.FixerExchangeRateAdapter;
import com.dlocal.pm.infrastructure.adapter.out.http.FrankfurterExchangeRateAdapter;
import com.dlocal.pm.infrastructure.adapter.out.http.HttpMerchantVerificationAdapter;
import com.dlocal.pm.infrastructure.adapter.out.http.StubExchangeRateAdapter;
import com.dlocal.pm.infrastructure.adapter.out.id.UuidV7Generator;
import com.dlocal.pm.infrastructure.adapter.out.persistence.JdbcTransactionRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.client.RestTemplate;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Duration;

@Configuration
@EnableTransactionManagement
@PropertySource(value = "classpath:application.properties", ignoreResourceNotFound = true)
public class PaymentAppConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public IdGenerator idGenerator(Clock clock) {
        return new UuidV7Generator(clock, new java.security.SecureRandom());
    }

    @Bean
    public SettlementPolicy settlementPolicy() {
        return new SettlementPolicy();
    }

    @Bean(destroyMethod = "close")
    public DataSource dataSource(Environment env) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(resolve(env, "DB_URL", "db.url",
                "jdbc:mysql://localhost:3306/payment_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"));
        config.setUsername(resolve(env, "DB_USER", "db.user", "dlocal"));
        config.setPassword(resolve(env, "DB_PASSWORD", "db.password", "dlocal"));
        config.setMaximumPoolSize(Integer.parseInt(resolve(env, "DB_POOL_SIZE", "db.pool.size", "16")));
        config.setPoolName("pm-hikari-pool");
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
    public RestTemplate restTemplate(Environment env) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Integer.parseInt(resolve(env, "HTTP_CONNECT_TIMEOUT_MS", "http.connect.timeout.ms", "3000")));
        factory.setReadTimeout(Integer.parseInt(resolve(env, "HTTP_READ_TIMEOUT_MS", "http.read.timeout.ms", "5000")));
        return new RestTemplate(factory);
    }

    @Bean
    public TransactionRepository transactionRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcTransactionRepository(jdbcTemplate);
    }

    @Bean
    public MerchantVerificationPort merchantVerificationPort(RestTemplate restTemplate, Environment env) {
        String baseUrl = resolve(env, "MERCHANT_BASE_URL", "merchant.base.url", "http://localhost:8081");
        return new HttpMerchantVerificationAdapter(restTemplate, baseUrl);
    }

    @Bean
    @Profile("mock-fx")
    public ExchangeRatePort stubExchangeRatePort() {
        return new StubExchangeRateAdapter();
    }

    @Bean
    @Profile("!mock-fx & !fixer")
    public ExchangeRatePort frankfurterExchangeRatePort(Environment env, Clock clock) {
        RestTemplate fxRestTemplate = buildFxRestTemplate(env);
        String apiUrl = resolve(env, "FRANKFURTER_API_URL", "frankfurter.api.url",
                "https://api.frankfurter.dev/v1/latest?from=USD");
        long cacheSeconds = Long.parseLong(resolve(env, "FX_CACHE_SECONDS", "fixer.cache.seconds", "30"));
        long maxStaleSeconds = Long.parseLong(resolve(env, "FX_MAX_STALE_SECONDS", "fixer.max.stale.seconds", "300"));
        long backoffSeconds = Long.parseLong(resolve(env, "FX_FAILURE_BACKOFF_SECONDS", "fixer.failure.backoff.seconds", "10"));
        return new FrankfurterExchangeRateAdapter(
                fxRestTemplate,
                apiUrl,
                Duration.ofSeconds(cacheSeconds),
                Duration.ofSeconds(maxStaleSeconds),
                Duration.ofSeconds(backoffSeconds),
                clock
        );
    }

    @Bean
    @Profile("fixer")
    public ExchangeRatePort fixerExchangeRatePort(Environment env, Clock clock) {
        RestTemplate fixerRestTemplate = buildFxRestTemplate(env);
        String apiUrl = resolve(env, "FIXER_API_URL", "fixer.api.url", "https://data.fixer.io/api/latest");
        String apiKey = resolve(env, "FIXER_API_KEY", "fixer.api.key", "");
        long cacheSeconds = Long.parseLong(resolve(env, "FIXER_CACHE_SECONDS", "fixer.cache.seconds", "30"));
        long maxStaleSeconds = Long.parseLong(resolve(env, "FIXER_MAX_STALE_SECONDS", "fixer.max.stale.seconds", "300"));
        long backoffSeconds = Long.parseLong(resolve(env, "FIXER_FAILURE_BACKOFF_SECONDS", "fixer.failure.backoff.seconds", "10"));
        return new FixerExchangeRateAdapter(
                fixerRestTemplate,
                apiUrl,
                apiKey,
                Duration.ofSeconds(cacheSeconds),
                Duration.ofSeconds(maxStaleSeconds),
                Duration.ofSeconds(backoffSeconds),
                clock
        );
    }

    private RestTemplate buildFxRestTemplate(Environment env) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Integer.parseInt(resolve(env, "FIXER_CONNECT_TIMEOUT_MS", "fixer.connect.timeout.ms", "2000")));
        factory.setReadTimeout(Integer.parseInt(resolve(env, "FIXER_READ_TIMEOUT_MS", "fixer.read.timeout.ms", "3000")));
        return new RestTemplate(factory);
    }

    @Bean
    public DomainEventPublisher domainEventPublisher(ApplicationEventPublisher publisher) {
        return new SpringDomainEventPublisher(publisher);
    }

    @Bean
    public AuditEventListener auditEventListener() {
        return new AuditEventListener();
    }

    @Bean
    public CreateSaleUseCase createSaleUseCase(MerchantVerificationPort merchantPort,
                                               TransactionRepository transactionRepository,
                                               ExchangeRatePort exchangeRatePort,
                                               IdGenerator idGenerator,
                                               DomainEventPublisher eventPublisher,
                                               Clock clock) {
        return new CreateSaleService(merchantPort, transactionRepository, exchangeRatePort, idGenerator, eventPublisher, clock);
    }

    @Bean
    public GetTransactionStatusUseCase getTransactionStatusUseCase(TransactionRepository transactionRepository) {
        return new GetTransactionStatusService(transactionRepository);
    }

    @Bean
    public GetBalanceUseCase getBalanceUseCase(TransactionRepository transactionRepository) {
        return new GetBalanceService(transactionRepository);
    }

    @Bean
    public ProcessPendingTransactionsUseCase processPendingTransactionsUseCase(TransactionRepository transactionRepository,
                                                                               SettlementPolicy settlementPolicy,
                                                                               DomainEventPublisher eventPublisher,
                                                                               Clock clock) {
        return new ProcessPendingTransactionsService(transactionRepository, settlementPolicy, eventPublisher, clock);
    }

    private String resolve(Environment env, String envKey, String propKey, String fallback) {
        String fromEnv = System.getenv(envKey);
        if (fromEnv != null && !fromEnv.trim().isEmpty()) {
            return fromEnv.trim();
        }
        return env.getProperty(propKey, fallback);
    }
}
