# ADR 0004: fixer.io 30-Second Cache & Idempotent `SALE`

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

`POST /sale` must:
- Persist `amount` always in USD using fixer.io.
- Query fixer.io **at most once every 30 seconds**.
- Be **idempotent** for `(merchant_id, transaction_id)`, returning the same `id` on duplicate calls.
- Validate `merchant_id` via Merchant `CHECK` (returning `422 Unprocessable Entity` on `SALE` if unknown).

Also, fixer.io's free tier requires an `access_key` and fixes the base currency to `EUR`.

## Decision

1. **Idempotency**:
   - Check `(merchant_id, transaction_id)` in DB **before** calling fixer.io (saves external quota on retries).
   - Enforce atomicity at DB level via `UNIQUE KEY uk_merchant_transaction (merchant_id, transaction_id)`.
   - On concurrent insert race (`DuplicateKeyException`), re-read and return the persisted `id`.
2. **FX Caching**:
   - Thread-safe `synchronized` refresh guarded by an injectable `Clock`.
   - Cached `CachedRates(Instant fetchedAt, Map<String, BigDecimal> rates)` refreshed only if `null` or `Duration.between(fetchedAt, now) >= 30s`.
   - Cross-rate math for EUR-based responses: `amountUsd = amount * (rates["USD"] / rates[currency])` with `MathContext.DECIMAL64` and final scale `2` (`HALF_UP`).
   - Short-circuit `currency == "USD"` (no external HTTP call).
   - Provide `mock-fx` Spring `@Profile` adapter for offline demos and deterministic tests.

## Consequences

- Strict guarantee of ≤1 fixer.io call per 30-second window even under high concurrency.
- Safe idempotency under simultaneous duplicate requests.
