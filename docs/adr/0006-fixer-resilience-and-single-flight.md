# ADR 0006: fixer.io Resilience, Single-Flight Refresh & Failure Backoff

- **Status:** Accepted
- **Date:** 2026-12-31
- **Extends:** [ADR 0004](0004-fixer-30s-cache-and-idempotency.md)

## Context

In addition to limiting fixer.io calls to at most once every 30 seconds, the FX consumer must handle:
- Concurrent requests arriving while a cache refresh is already in flight (incoming callers must receive the updated rate, not trigger duplicate HTTP calls).
- Slow or unreachable fixer.io endpoints without blocking Jetty worker threads indefinitely or hammering a failing API.
- API error payloads (`success: false`) without leaking `access_key` into logs or HTTP error responses.

## Decision

1. **Dedicated HTTP timeouts** separate from Merchant `CHECK`:
   - `fixer.connect.timeout.ms=2000` (`FIXER_CONNECT_TIMEOUT_MS`)
   - `fixer.read.timeout.ms=3000` (`FIXER_READ_TIMEOUT_MS`)
2. **Single-flight `synchronized` refresh**:
   - Thread A refreshes while holding the monitor lock; concurrent Thread B waits and immediately reads the freshly updated `Collections.unmodifiableMap(...)` snapshot.
   - `fetchedAt` is recorded **after** the HTTP response returns, ensuring ≥30s between completed refreshes even if fixer.io responds slowly.
3. **Failure backoff (`fixer.failure.backoff.seconds=10`)**:
   - After a failed refresh, record `nextRetryAt = now + 10s` to prevent repeated timeouts from stalling incoming requests.
4. **Bounded stale-cache fallback (`fixer.max.stale.seconds=300`)**:
   - If refresh fails and a cached snapshot is within `300s`, log a `WARN` and serve the stale rates.
   - On cold start or once stale age exceeds `300s`, throw `ExchangeRateUnavailableException` (`503 Service Unavailable`).
5. **Safe error details**:
   - Surface fixer.io's `error.code` and `error.info` in error messages without logging the request URL containing `access_key`.

## Consequences

- Strict freshness on successful refreshes and single-flight rate limiting under contention.
- Graceful degradation during brief fixer.io outages; bounded worst-case wait time.
- Verified by `FixerExchangeRateAdapterTest` and `ConcurrencyRaceConditionTest.fixerSingleFlightRefreshCallsApiOnceAndServesUpdatedValueToAllWaiters`.
