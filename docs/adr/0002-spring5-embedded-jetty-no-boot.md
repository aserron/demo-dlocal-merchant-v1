# ADR 0002: Spring Framework 5 + Embedded Jetty 9.4 (No Spring Boot)

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

The 2018 specification lists **Java 8, Spring 5, MySQL 5.x, Maven, and Embedded Jetty** as the required technology stack.

## Decision

Use **pure Spring Framework 5.3.x** (`spring-context`, `spring-webmvc`, `spring-jdbc`, `spring-tx`) bootstrapped programmatically on **Embedded Jetty 9.4.x** via `AnnotationConfigWebApplicationContext` and `DispatcherServlet`, packaged as shaded executable JARs with `maven-shade-plugin`.

- Connection pooling: **HikariCP 4.0.3** (final Java 8 line).
- Serialization: **Jackson 2.17.x** with `JavaTimeModule`.
- Logging: **SLF4J + Logback 1.2.x**.
- Testing: **JUnit 5 + Mockito 4.11 + Spring MockMvc + H2 (`MODE=MySQL`)**.

## Consequences

- Faithful to every technology requirement in the spec.
- Fast startup and full explicit control over Jetty thread pools, Spring `ThreadPoolTaskScheduler`, and `@Profile` wiring.
- Requires explicit Spring JavaConfig (`@EnableWebMvc`, `@EnableScheduling`, `@EnableTransactionManagement`, `DataSource`, `PlatformTransactionManager`) instead of auto-configuration.
