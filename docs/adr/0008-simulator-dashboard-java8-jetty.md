# ADR 0008: API Traffic Simulator Dashboard as Java 8 + Jetty Module

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

To demonstrate and exercise `merchant-app` (`:8081`) and `payment-manager-app` (`:8080`) interactively—covering randomized `POST /sale`, duplicate idempotency retries, `422` unknown merchant handling, 30s batch settlement split (70/30), and `/balance` reconciliation—we wanted a lightweight simulator with a web UI.

## Decision

Add **`simulator-app`** as a third Maven module in the parent repository:
- Same stack as the other services (**Java 8, Spring 5, Embedded Jetty 9.4**, shaded JAR on `:8090`).
- Serves a **single self-contained static HTML/CSS/JS dashboard** from `classpath:/static/index.html` (zero Node.js/npm build pipeline).
- Uses an internal `ScheduledExecutorService` + 8-thread worker pool with bounded `RestTemplate` timeouts (`2s` connect / `5s` read).
- Wired into `docker-compose.yml`, `docker/app.Dockerfile`, and `scripts/package.ps1`.

## Consequences

- Single toolchain and uniform Docker build across all three services.
- Interactive live controls (`Start`, `Stop`, `Send Burst`, `Poll /status`, `Refresh /balance`, `Reset`).
- Not intended as a replacement for dedicated distributed load tools (e.g., k6) when benchmarking thousands of RPS.
