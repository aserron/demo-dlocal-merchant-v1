# ADR 0001: Hexagonal Architecture, DDD & Multi-Module Maven

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

The challenge asks for two REST applications (`merchant-app` and `payment-manager-app`) plus a scheduled batch process, deliverable as a ZIP with both projects, tests, startup script, and documentation.

## Decision

1. **Multi-module Maven repository** with a parent `pom.xml` used strictly for dependency/plugin version management and build orchestration—zero compile-time or runtime coupling between `merchant-app` and `payment-manager-app`.
2. **Hexagonal Architecture (Ports & Adapters)** inside each microservice:
   - `domain/`: pure Java 8 (entities, value objects, domain policies, domain events, exceptions, outbound ports). No Spring, JDBC, Jackson, or HTTP imports.
   - `application/`: inbound ports (use cases) and orchestration services.
   - `infrastructure/`: inbound adapters (REST controllers, `@Scheduled` scheduler), outbound adapters (JDBC, HTTP, UUIDv7, FX), Spring JavaConfig, and Jetty bootstrap.
3. **SOLID & DRY**: Constructor injection everywhere, narrow port interfaces, single-responsibility classes, reusable value objects (`Money`, `CurrencyCode`, `DateRange`, `MerchantId`, `TransactionId`).

## Consequences

- Domain logic and use cases can be unit-tested in milliseconds with zero Spring context startup.
- Swapping fixer.io for a stub (`mock-fx` profile) or MySQL for H2 in tests requires zero changes to domain or application code.
- Slightly more files than a flat layered layout, justified by maintainability and clear boundaries.
