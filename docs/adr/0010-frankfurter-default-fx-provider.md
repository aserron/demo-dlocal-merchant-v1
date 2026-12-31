# ADR 0010: Frankfurter API as Default Live FX Provider

- **Status:** Accepted
- **Date:** 2026-12-31
- **Extends:** [ADR 0004](0004-fixer-30s-cache-and-idempotency.md), [ADR 0006](0006-fixer-resilience-and-single-flight.md)

## Context

The 2018 specification recommended **fixer.io** (which was free and keyless in early 2018). Today, fixer.io requires an `access_key`, locks the free tier to `EUR` base currency, and restricts free usage to **100 requests/month** (exhausted in ~50 minutes at 1 req / 30s).

**Frankfurter** (`https://api.frankfurter.dev/v1/latest?from=USD`) is a free, open-source, ECB-backed FX API requiring **no API key**, no monthly quota, and supporting `base=USD` directly.

*(Note: `api.frankfurter.app` returns a `301 Moved Permanently` redirect to `api.frankfurter.dev/v1/latest`; we configure the canonical URL directly to avoid redirect latency.)*

## Decision

1. Make **`FrankfurterExchangeRateAdapter`** the **default** live `ExchangeRatePort` adapter (`@Profile("!mock-fx & !fixer")`), with the same resilience guarantees as Fixer:
   - Single-flight `synchronized` 30-second cache (`fetchedAt` recorded after response).
   - Dedicated timeouts (`2s` connect / `3s` read).
   - `10s` failure backoff and `300s` bounded stale-cache fallback.
   - USD short-circuit (zero external calls for `"USD"`).
2. Keep **`FixerExchangeRateAdapter`** selectable via **`@Profile("fixer")`** when a `FIXER_API_KEY` is provided.
3. Keep **`StubExchangeRateAdapter`** selectable via **`@Profile("mock-fx")`** for offline load testing and deterministic demos.

## Consequences

- Zero-config live USD exchange rates out of the box (no signup or API key required).
- Hexagonal `ExchangeRatePort` keeps switching between `frankfurter`, `fixer`, and `mock-fx` a pure Spring profile change.
- **Currency coverage trade-off:** ECB-backed Frankfurter covers 29 major currencies (`EUR`, `BRL`, `GBP`, `CAD`, `JPY`, `MXN`, etc.) but does **not** include `ARS` or `UYU`. Use `mock-fx` or `fixer` if those currencies are required.
