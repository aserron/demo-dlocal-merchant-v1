# ADR 0005: Scheduled Batch Processing & Concurrency Safety

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

A batch job must run every 30 seconds, fetch all `PENDING` transactions, transition 70% to `PAID` and 30% to `REJECTED`.

## Decision

1. Run inside `payment-manager-app` via Spring `@EnableScheduling` with a dedicated `ThreadPoolTaskScheduler` bean so batch execution never blocks Jetty HTTP threads.
2. Use `@Scheduled(fixedDelayString = "${batch.interval.ms:30000}")` to prevent overlapping runs if a single batch takes longer than 30s.
3. Extract the 70/30 probability rule into a pure domain service `SettlementPolicy` accepting an injectable `DoubleSupplier` (defaults to `ThreadLocalRandom.current()::nextDouble`) for deterministic unit tests.
4. Persist transitions using `JdbcTemplate.batchUpdate` with conditional SQL:
   `UPDATE transactions SET status = ? WHERE id = ? AND status = 'PENDING'`
   so concurrent nodes cannot overwrite an already-settled transaction.
5. Publish `TransactionSettledEvent` via Spring's `ApplicationEventPublisher` for decoupled audit logging.

## Consequences

- Clean separation between scheduling adapter, use case orchestration, domain rule, and JDBC batching.
- Safe under multi-instance deployment and easy to test deterministically.
