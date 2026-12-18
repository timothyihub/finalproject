# Mock warehouse API

A small backend for the picking app. It has login with bearer tokens, orders, and pick confirmation, and it stores data in SQLite. It needs no installs: it uses only Node's built-in `http` and `sqlite` modules (Node 22.13 or newer; tested on 24.1).

```bash
cd mock-server
npm start          # http://localhost:3000  (PORT=4000 npm start to change)
npm test           # in a second terminal: 36 end-to-end checks (it RESETS the database, so not mid-demo)
npm run reset-db   # with the server stopped: put the seed data back
npm run clear-orders   # empty the order list; accounts and logins are kept (works while the server runs)
```

The database file is `mock-server/data/warehouse.db`. It is created and seeded on the first start, and data survives restarts.

## Base URL from the app

| Where the app runs | Retrofit base URL |
|---|---|
| Android emulator | `http://10.0.2.2:3000/` |
| Phone on the same Wi-Fi | `http://<your computer's LAN IP>:3000/` (the server prints it at startup) |

Keep the trailing `/`, because Retrofit needs it.

## Test accounts

| Username | Password | Role |
|---|---|---|
| `picker@example.com` | `password123` | `picker`: can confirm picks |
| `viewer@example.com` | `password123` | `viewer`: read-only, picking returns **403** |

## Endpoints

Every `/api/orders*` call needs `Authorization: Bearer <access_token>`.

| Method | Path | Use |
|---|---|---|
| POST | `/api/auth/login` | Log in and get a token |
| POST | `/api/auth/logout` | End the session (204) |
| GET | `/api/orders` | List orders, newest first. Optional `?status=PENDING\|PICKING\|COMPLETED` |
| GET | `/api/orders/{id}` | One order with its lines |
| POST | `/api/orders/{id}/picks` | Confirm a pick on one line. Returns the updated order |

### POST /api/auth/login

The request matches `LoginRequestDto`. `email` is also accepted in place of `username`.

```json
{ "username": "picker@example.com", "password": "password123" }
```

Response 200, with exactly the two fields of `LoginResponseDto`. Tokens last one hour by default:

```json
{ "access_token": "q0Ql0…", "token_type": "Bearer" }
```

### GET /api/orders and GET /api/orders/{id}

The fields match the Kotlin `Order` and `OrderLine` models. **Dates are epoch milliseconds**, so map them with `Date(creationDate)`. `/api/orders` returns a JSON array of these objects.

```json
{
  "id": "ORD-1002",
  "status": "PICKING",
  "creationDate": 1733990400000,
  "deliveryDate": 1734163200000,
  "lines": [
    { "id": "LINE-201", "itemName": "Industrial Safety Gloves", "location": "Aisle 4 - Bin D2",
      "requiredQuantity": 10, "pickedQuantity": 6, "price": 12 }
  ]
}
```

Successful responses contain only the fields shown, so DTOs with exactly these fields parse with a default `Json`. Whole-number prices arrive without a decimal point (`12`, not `12.0`), and they still parse into a `Double`.

The seed data is the same as `SampleOrders.kt` (ORD-1001 to ORD-1003), plus two more pending orders (ORD-1004, ORD-1005).

### POST /api/orders/{id}/picks

The body is `PickingRequest`. `orderId` is optional, but if you send it, it must match the URL.

```json
{ "requestId": "3f0c…uuid", "orderId": "ORD-1001", "orderLineId": "LINE-101", "pickedQuantity": 2 }
```

The response is 200 with the **updated order**, in the same shape as GET. The server works out the status itself: PENDING, then PICKING, then COMPLETED once every line is fully picked.

**`requestId` is an idempotency key.** Sending the same `requestId` again does not pick twice: the server answers 200 with the current order and the header `Idempotent-Replayed: true`. Reusing a `requestId` with a different line or quantity returns 409. Make a new UUID for each new pick, and reuse it only when retrying that same pick.

## Errors

Every error has the same body, so `error.message` can be shown to the user directly:

```json
{ "error": "exceeds_remaining", "message": "Cannot pick 4: only 3 remaining for Wireless Barcode Scanner",
  "details": { "remainingQuantity": 3, "order": { "...": "current order" } } }
```

| Status | `error` | When |
|---|---|---|
| 400 | `validation_error`, `invalid_json` | Missing fields, or a quantity that is zero, negative or not a whole number |
| 401 | `invalid_credentials` | Wrong username or password |
| 401 | `missing_token`, `invalid_token`, `token_expired` | No token, an unknown token, or an expired session. Send the user back to login |
| 403 | `forbidden` | The viewer account tried to pick |
| 404 | `order_not_found`, `line_not_found`, `not_found` | Unknown order, line or route |
| 409 | `exceeds_remaining` | The quantity is more than what's left, usually because the app shows stale numbers. `details.order` holds the fresh order |
| 409 | `order_completed` | The order is already complete |
| 409 | `request_id_conflict` | A `requestId` was reused for a different pick |

Some errors include `details`. If you parse error bodies into a DTO, either declare `details` as a nullable field or build your `Json` with `ignoreUnknownKeys = true`.

## Simulating failures (Day 12)

These dev-only endpoints change how the next `/api/*` requests behave. Call them with curl while the app is running.

```bash
# Add 3 s latency to every API call (use it to test loading states and disabling double taps)
curl -X POST localhost:3000/__mock/chaos -H 'Content-Type: application/json' -d '{"delayMs":3000}'

# Next request fails: one of 401, 403, 409, 500, 503, "timeout" (never answers) or "drop" (connection reset)
curl -X POST localhost:3000/__mock/chaos -H 'Content-Type: application/json' -d '{"fail":"503"}'
#   add "times": 3 for the next 3 requests, or "times": -1 until cleared

# Uncertain POST: the next pick is SAVED, but the app never gets the response.
# The app should refresh the order (or retry with the same requestId) instead of picking again.
curl -X POST localhost:3000/__mock/chaos -H 'Content-Type: application/json' -d '{"pickAfterCommit":"timeout"}'

curl -X POST localhost:3000/__mock/expire-sessions   # every logged-in token now gets 401 token_expired
curl localhost:3000/__mock/chaos                     # show the current settings
curl -X DELETE localhost:3000/__mock/chaos           # back to normal
curl -X POST localhost:3000/__mock/reset             # reseed the database and clear chaos settings
```

You can also give tokens a short lifetime: `TOKEN_TTL_SECONDS=60 npm start`.

## Android side checklist

The server is plain HTTP, and the app currently blocks it in two ways:

1. `AndroidManifest.xml` has no `<uses-permission android:name="android.permission.INTERNET" />`.
2. Cleartext HTTP is blocked by default since API 28. Add `res/xml/network_security_config.xml` that allows `10.0.2.2` (and your LAN IP if you use a phone), and reference it with `android:networkSecurityConfig` on `<application>`.

Then, from the study plan:

- Day 6: Retrofit with the base URL above.
- Day 7: an OkHttp interceptor that adds `Authorization: Bearer <token>`, plus a 401 handler that clears the token and returns to login.
- Day 8: DTOs that match the JSON above, mapped to `Order` and `OrderLine`.
- Day 10: `RemoteOrderRepository.confirmPicking` posts to `/api/orders/{id}/picks`.
