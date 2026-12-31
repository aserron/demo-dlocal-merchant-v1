# API Reference

## 1. Merchant Service (`http://localhost:8081`)

### `GET /check/{merchantId}`

Checks whether a merchant exists.

- **`200 OK`** — Merchant exists (empty body).
- **`404 Not Found`** — Merchant does not exist.
- **`400 Bad Request`** — Blank or invalid `merchantId`.

```bash
curl -i http://localhost:8081/check/merchant-1
curl -i http://localhost:8081/check/unknown
```

---

## 2. Payment Manager Service (`http://localhost:8080`)

### `POST /sale`

Registers a sale in USD with initial status `PENDING`. Idempotent on `(merchant_id, transaction_id)`.

**Request**
```json
{
  "currency": "EUR",
  "amount": 100.50,
  "transaction_id": "tx-001",
  "merchant_id": "merchant-1"
}
```

**Response (`200 OK`)**
```json
{
  "id": "01950000-0000-7000-8000-000000000001"
}
```

**Error Responses**
- **`400 Bad Request`** — Missing fields, invalid currency code, non-positive amount, malformed JSON.
- **`422 Unprocessable Entity`** — `merchant_id` does not exist (validated against Merchant `CHECK`).
- **`502 Bad Gateway` / `503 Service Unavailable`** — Merchant service or fixer.io failure.

### `GET /status/{id}`

Returns transaction details by platform-generated UUIDv7 `id`.

**Response (`200 OK`)**
```json
{
  "id": "01950000-0000-7000-8000-000000000001",
  "date": "2026-12-31T05:00:00Z",
  "transaction_id": "tx-001",
  "merchant_id": "merchant-1",
  "amount_usd": 108.54,
  "status": "PENDING"
}
```

Valid `status` values: `PENDING`, `PAID`, `REJECTED`.

- **`400 Bad Request`** — Invalid UUID format.
- **`404 Not Found`** — Transaction not found.

### `GET /balance?merchant_id={merchant_id}&from={fecha}&to={fecha}`

Returns cumulative USD amounts per status for the merchant within `[from, to]`.

Accepted date formats: `yyyy-MM-dd` (whole UTC days inclusive) or ISO-8601 instant/datetime (`yyyy-MM-dd'T'HH:mm:ss[Z]`).

**Response (`200 OK`)**
```json
{
  "total_paid": 108.54,
  "total_pending": 0.00,
  "total_rejected": 50.00
}
```

- **`400 Bad Request`** — Missing parameters, malformed date, or `from > to`.
