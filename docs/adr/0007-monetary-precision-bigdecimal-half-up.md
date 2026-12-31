# ADR 0007: Monetary Precision (`BigDecimal`, `DECIMAL(19, 2)`, Round-Before-Validate)

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

Financial calculations must be immune to IEEE-754 binary floating-point drift (`0.1 + 0.2 != 0.3`), non-terminating FX cross-rate division (`ArithmeticException`), and silent underflow to `$0.00` on tiny foreign amounts.

## Decision

1. Use **`BigDecimal`** everywhere in Java (domain `Money`, DTOs, FX adapters, Jackson deserialization, JDBC `rs.getBigDecimal`) and **`DECIMAL(19, 2) NOT NULL`** in MySQL 5.7. Zero `float`/`double` types are used for monetary values.
2. Perform FX cross-rate division and multiplication using `MathContext.DECIMAL64`, then round to scale `2` with `RoundingMode.HALF_UP`.
3. **Round-before-positive-check invariant**: `Money.ofPositive(BigDecimal raw)` rounds `raw` to scale `2` (`HALF_UP`) **first**, then validates `rounded > 0.00`. This bug fix (caught by `MoneyPrecisionTest`) prevents sub-cent FX conversions like `0.01 ARS -> 0.00001 USD` from passing `> 0` and silently persisting as `$0.00`.

## Consequences

- Eliminates binary float drift and non-terminating division crashes.
- Sub-cent foreign amounts rounding to `$0.00` fail loudly with `400 Bad Request` (`InvalidRequestException`).
- If sub-cent micro-transactions are ever required, widen both `Money` scale and `amount_usd` to `DECIMAL(19, 4)`.
- Verified by `MoneyPrecisionTest` (7 test cases).
