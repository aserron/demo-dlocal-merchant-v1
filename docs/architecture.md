# Architecture

## System Overview

Two decoupled Spring Framework 5 + Embedded Jetty 9.4 microservices backed by MySQL 5.7 (InnoDB, `utf8mb4`).

```mermaid
flowchart TB
    Client["REST Client"] -->|"POST /sale\nGET /status/{id}\nGET /balance"| PM["payment-manager-app :8080"]
    PM -->|"GET /check/{merchantId}"| Merchant["merchant-app :8081"]
    PM -->|"GET /api/latest\n(max 1 req / 30s)"| Fixer["fixer.io API"]
    Merchant --> MDB[("MySQL 5.7\nmerchant_db")]
    PM --> PDB[("MySQL 5.7\npayment_db")]
    Scheduler["ThreadPoolTaskScheduler\n(every 30s)"] -.->|"PENDING -> PAID (70%)\n/ REJECTED (30%)"| PM
```

## Hexagonal Layering (Both Services)

- **`domain/`**: Pure Java 8 entities, value objects, domain services, events, exceptions, and outbound ports. Zero framework imports.
- **`application/`**: Inbound port interfaces (use cases) and orchestration services implementing them.
- **`infrastructure/`**:
  - `adapter/in/rest/`: Spring MVC controllers, DTOs, mappers, `@RestControllerAdvice`
  - `adapter/in/scheduler/`: Spring `@Scheduled` trigger (PM)
  - `adapter/out/persistence/`: `JdbcTemplate` repositories, row mappers, `UuidBinaryConverter`
  - `adapter/out/http/`: `RestTemplate` adapters (`HttpMerchantVerificationAdapter`, `FixerExchangeRateAdapter`, `StubExchangeRateAdapter`)
  - `adapter/out/id/`: `UuidV7Generator` (RFC 9562)
  - `adapter/out/event/`: `SpringDomainEventPublisher` + `AuditEventListener`
  - `config/` & `bootstrap/`: Spring JavaConfig + Embedded Jetty 9.4 entrypoint

## `POST /sale` Sequence

```mermaid
sequenceDiagram
    participant C as Client
    participant Ctrl as TransactionController
    participant UC as CreateSaleService
    participant M as Merchant App
    participant DB as MySQL payment_db
    participant FX as FixerExchangeRateAdapter

    C->>Ctrl: POST /sale {currency, amount, transaction_id, merchant_id}
    Ctrl->>UC: createSale(command)
    UC->>M: GET /check/{merchantId}
    alt Merchant does not exist (404)
        M-->>UC: 404 Not Found
        UC-->>Ctrl: MerchantNotFoundException
        Ctrl-->>C: 422 Unprocessable Entity
    end
    UC->>DB: findByMerchantAndTransactionId(merchantId, txId)
    alt Already exists (idempotent hit)
        DB-->>UC: existing Transaction
        UC-->>C: 200 {id: existing.id}
    else New sale
        UC->>FX: convertToUsd(currency, amount)
        Note over FX: Queries fixer.io at most once every 30s
        FX-->>UC: amountUsd (scale 2, HALF_UP)
        UC->>DB: INSERT BINARY(16) UUIDv7, PENDING
        Note over DB: On DuplicateKeyException race, re-read existing id
        UC-->>Ctrl: transactionId (UUIDv7)
        Ctrl-->>C: 200 {id}
    end
```

## Database Indexing Strategy (MySQL 5.7)

| Table | Key / Index | Purpose |
|---|---|---|
| `merchant_db.merchants` | `PRIMARY KEY (id)` | O(log n) lookup for `CHECK` |
| `payment_db.transactions` | `PRIMARY KEY (id)` (`BINARY(16)` UUIDv7) | Monotonic InnoDB appends, 55% smaller than `CHAR(36)` |
| `payment_db.transactions` | `UNIQUE KEY uk_merchant_transaction (merchant_id, transaction_id)` | Atomic idempotency guarantee |
| `payment_db.transactions` | `INDEX idx_merchant_created_status (merchant_id, created_at, status, amount_usd)` | Covering index for `GET /balance` (index-only scan) |
| `payment_db.transactions` | `INDEX idx_status (status)` | Fast lookup of `PENDING` rows for the 30s batch job |
