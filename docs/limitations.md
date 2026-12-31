# Known Limitations & Scaling Notes

This document tracks intentional trade-offs and known limitations of the current implementation, along with recommended upgrades for higher scale.

## 1. Money Precision & Sub-Cent FX Rounding
- **Current behavior:** `Money` and `payment_db.transactions.amount_usd` use `BigDecimal` / `DECIMAL(19, 2)` with `RoundingMode.HALF_UP`. No `float` or `double` is used for monetary calculations.
- **Limitation:** Very small foreign-currency amounts that convert to `< $0.005` USD (e.g., `0.01 ARS`) round to `0.00` and are rejected by `Money.ofPositive(...)` with `400 Bad Request`.
- **Mitigation if needed:** Widen `amount_usd` to `DECIMAL(19, 4)` and `Money` scale to `4` (and compute intermediate FX conversions with `MathContext.DECIMAL128`).

## 2. MySQL 5.7 UUID Storage & SQL Ergonomics
- **Current behavior:** Primary keys use RFC 9562 **UUIDv7** stored in big-endian `BINARY(16)`.
- **Limitation:** MySQL 5.x lacks MySQL 8's `UUID_TO_BIN()` / `BIN_TO_UUID()` helpers and MySQL 9's `VECTOR` type. Ad-hoc SQL inspection requires `HEX(id)`.
- **Upgrade path:** On MySQL 8.0+, `BIN_TO_UUID(id)` can be used directly without `swap_flag = 1` because UUIDv7 is already time-ordered.

## 3. Batch Job Bulk Throughput & Multi-Instance Concurrency
- **Current behavior:** `ProcessPendingTransactionsService` loads all `PENDING` rows (`findAllPending()`) and settles them using `JdbcTemplate.batchUpdate` with `UPDATE transactions SET status = ? WHERE id = ? AND status = 'PENDING'`.
- **Limitations:**
  - Unbounded `findAllPending()` can consume significant heap if millions of rows accumulate.
  - `JdbcTemplate.batchUpdate` executes individual PK lookups per statement (and requires `&rewriteBatchedStatements=true` in `db.url` to batch over the wire with `mysql-connector-java` 5.1).
  - MySQL 5.7 does **not** support `SELECT ... FOR UPDATE SKIP LOCKED` for lock-free multi-node workers.
  - `AuditEventListener` logs one synchronous `INFO` line per settled transaction.
- **Recommended upgrade for high volume:**
  1. Select only `id` (covering index scan on `idx_status`).
  2. Paginate in chunks (`WHERE status = 'PENDING' AND id > ? ORDER BY id LIMIT 1000`) with short per-chunk transactions.
  3. Group each chunk into two statements: `UPDATE transactions SET status = 'PAID' WHERE status = 'PENDING' AND id IN (...)` and the same for `'REJECTED'` (avoids `INSERT ... ON DUPLICATE KEY UPDATE` unique-index checks and gap locks).
  4. On **MySQL 5.7**, coordinate multiple nodes with `GET_LOCK`, sharding, or a lease column. On **MySQL 8.0+**, add `FOR UPDATE SKIP LOCKED`.
  5. Log one summary line per chunk instead of per row.

## 4. Idempotent `POST /sale` Under High Contention
- **Current behavior:** `CreateSaleService` performs a pre-`SELECT` by `(merchant_id, transaction_id)` (avoiding unnecessary fixer.io calls), then runs `INSERT`, catching `DuplicateTransactionException` and re-reading the winner's `id` on concurrent races.
- **Limitation:** Under intense simultaneous duplicate bursts, exception creation adds overhead. Because `id` is `BINARY(16)` (not `BIGINT AUTO_INCREMENT`), `LAST_INSERT_ID(expr)` cannot return the winning UUID, so a follow-up `SELECT` is still required even if switching to `INSERT ... ON DUPLICATE KEY UPDATE id = id`.

## 5. Multi-Instance FX Rate Cache
- **Current behavior:** `FixerExchangeRateAdapter` keeps a thread-safe in-memory 30-second cache (`synchronized`), guaranteeing ≤1 fixer.io call per 30s **per JVM instance**.
- **Limitation:** With N horizontally scaled instances, fixer.io could be called up to N times per 30s.
- **Mitigation:** Move the 30s rate cache to a shared store (e.g., Redis) if deploying multiple replicas with strict global rate limiting.

## 6. FX Provider Trade-offs (Frankfurter vs fixer.io)
- **Default (`!mock-fx & !fixer`):** Uses **Frankfurter** (`https://api.frankfurter.dev/v1/latest?from=USD`, ECB-backed, keyless, no 100/mo quota). Note that ECB rates cover 29 major currencies (`EUR`, `BRL`, `GBP`, `CAD`, `JPY`, `MXN`, etc.) and do **not** include `ARS` or `UYU`.
- **Optional `fixer` profile:** Free-tier fixer.io requires an `access_key`, locks base currency to `EUR`, and caps free usage at **100 requests/month** (set `FIXER_CACHE_SECONDS=3600` to avoid burning quota). Cross-rate conversion to USD (`amount * rate(USD) / rate(source)`) is implemented accordingly.
- **Optional `mock-fx` profile:** Uses `StubExchangeRateAdapter` with static EUR-based rates (including `ARS` and `UYU`) for offline/load tests.

## 7. Synchronous Outbound Calls & Events
- `CHECK` and cache-miss fixer.io HTTP requests run synchronously on Jetty worker threads with explicit `3s` connect / `5s` read timeouts.
- Spring `@EventListener` audit logging executes synchronously on the publishing thread.

## 8. Spring 5 + Embedded Jetty (No Spring Boot)
- Chosen to match the 2018 specification verbatim (see [ADR 0002](adr/0002-spring5-embedded-jetty-no-boot.md)), resulting in more explicit configuration/bootstrap code than Spring Boot 2.7.

## 9. Environment Verification Gap
- On the authoring machine, only JRE 17 was present on `PATH` (no `javac` or `mvn`) and Docker Desktop's engine was stopped during packaging. Run `.\scripts\install-tooling.ps1` + `mvn test` or start Docker Desktop and run `make docker-test` / `make up` to execute the full test suite and runtime stack.
