# ADR 0009: HTTP Status Code Contract & Domain Exception Mapping

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

Consistent HTTP status codes across both microservices keep client contracts predictable while respecting the requirements specification and REST semantics.

## Decision

| Service / Endpoint | Scenario | HTTP Status | Reason |
|---|---|---|---|
| `merchant-app` `GET /check/{id}` | Merchant exists | `200 OK` | Required by spec |
| `merchant-app` `GET /check/{id}` | Merchant does not exist | `404 Not Found` | Required by spec |
| `merchant-app` `GET /check/{id}` | Blank / invalid `merchant_id` | `400 Bad Request` | Malformed input |
| `payment-manager-app` `POST /sale` | Created or idempotent replay | `200 OK` | Returns `{ "id": "<uuidv7>" }` |
| `payment-manager-app` `POST /sale` | Unknown `merchant_id` | `422 Unprocessable Entity` | Syntactically valid JSON, domain rule violation |
| `payment-manager-app` `POST /sale` | Invalid payload / non-positive / sub-cent amount | `400 Bad Request` | Malformed input / validation failure |
| `payment-manager-app` `GET /status/{id}` | Transaction not found | `404 Not Found` | Resource does not exist |
| `payment-manager-app` `GET /balance` | Missing/malformed date or `from > to` | `400 Bad Request` | Invalid query parameters |
| `payment-manager-app` `POST /sale` | fixer.io unavailable (and no valid stale cache) | `503 Service Unavailable` | Upstream FX dependency down |
| `payment-manager-app` `POST /sale` | Merchant service unreachable / 5xx | `502 Bad Gateway` | Upstream verification error |

Mapping is centralized in `@RestControllerAdvice` classes (`MerchantExceptionHandler` and `ApiExceptionHandler`), keeping `domain/` free of HTTP concerns.

## Consequences

- Clients can distinguish malformed requests (`400`), business rejections (`422`), missing resources (`404`), and transient upstream failures (`502`/`503`).
- Verified by `MerchantControllerTest`, `TransactionControllerTest`, and live Docker Compose E2E checks.
