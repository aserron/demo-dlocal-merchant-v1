# dLocal Merchant & Payment Manager

Java 8 + Spring Framework 5 + Embedded Jetty 9.4 + MySQL 5.7 implementation of the [technical specification](docs/requirements/transaction_ms_ssr_test_20180518.md) using **DDD, SOLID, DRY, and Hexagonal Architecture**.

## Modules

| Module | Port | Responsibility |
|---|---|---|
| `merchant-app` | `8081` | `GET /check/{merchantId}` (`200 OK` / `404 Not Found`) |
| `payment-manager-app` | `8080` | `POST /sale`, `GET /status/{id}`, `GET /balance`, and 30s batch job (`PENDING` -> 70% `PAID` / 30% `REJECTED`) |
| `simulator-app` | `8090` | Web dashboard to control load/bursts, duplicate retries, `422` tests, live latency, status split, and `/balance` reconciliation |

## Key Technical Highlights

- **Hexagonal Architecture (Ports & Adapters)**: Pure Java 8 `domain/` layers decoupled from Spring, JDBC, Jackson, and HTTP.
- **UUIDv7 + `BINARY(16)`**: RFC 9562 time-ordered UUIDs stored in big-endian `BINARY(16)` in MySQL 5.7 for monotonic InnoDB PK appends (55% smaller than `CHAR(36)`). See [ADR 0003](docs/adr/0003-uuid-v7-binary16-mysql57.md).
- **Idempotency**: DB-enforced `UNIQUE KEY (merchant_id, transaction_id)` checked prior to FX lookup with race-safe `DuplicateKeyException` fallback.
- **FX Provider Strategy (3 Spring profiles):** Default live **Frankfurter API** (`https://api.frankfurter.dev/v1/latest?from=USD`, no key required, single-flight 30s cache + 10s failure backoff + 300s stale fallback); optional `fixer` profile (with `FIXER_API_KEY`) and `mock-fx` offline profile. See [ADR 0010](docs/adr/0010-frankfurter-default-fx-provider.md).
- **Covering Index**: `idx_merchant_created_status (merchant_id, created_at, status, amount_usd)` allows `GET /balance` index-only scans.
- **Spring 5 Features**: Constructor DI, `@Profile`, `@Transactional`, `@EnableScheduling` with dedicated `ThreadPoolTaskScheduler`, `ApplicationEventPublisher` domain events, `@RestControllerAdvice`.

## Quickstart

```powershell
# Docker full stack (MySQL 5.7 + both apps)
make up

# Run tests (local Maven or Docker Java 8)
mvn test
make docker-test

# Package deliverable ZIP
make package-zip
```

## Documentation

- [Problem Specification](docs/requirements/transaction_ms_ssr_test_20180518.md)
- [Architecture & Diagrams](docs/architecture.md)
- [API Reference](docs/api.md)
- [Runbook](docs/runbook.md)
- [Known Limitations & Scaling Notes](docs/limitations.md)
- [ADRs](docs/adr/)
