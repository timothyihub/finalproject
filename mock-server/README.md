# Mock warehouse API

A small backend for the picking app. It has login with bearer tokens, orders, pick confirmation, undo, and an activity log, and it stores data in SQLite. It needs no installs: it uses only Node's built-in `http` and `sqlite` modules (Node 22.13 or newer; tested on 24.1).

```bash
cd mock-server
npm start          # http://localhost:3000  (PORT=4000 npm start to change)
npm test           # in a second terminal: 55 end-to-end checks (it RESETS the database, so not mid-demo)
npm run reset-db   # with the server stopped: put the seed data back
npm run clear-orders   # empty the order list; accounts and logins are kept (works while the server runs)
```

The database file is `mock-server/data/warehouse.db`. It is created and seeded on the first start, and data survives restarts. A database made before the undo and activity-log changes gets the new table on the next start but stays empty, without the `picker2` login, until you run `npm run reset-db` (or `POST /__mock/reset`).

## Base URL from the app

| Where the app runs | Retrofit base URL |
|---|---|
| Android emulator | `http://10.0.2.2:3000/` |
| Phone on the same Wi-Fi | `http://<your computer's LAN IP>:3000/` (the server prints it at startup) |

Keep the trailing `/`, because Retrofit needs it.

## Test accounts

| Username | Password | Role |
|---|---|---|
| `picker@example.com` | `password123` | `picker`: can confirm and undo picks |
| `picker2@example.com` | `password123` | `picker`: a second picker, so the activity log shows who did what |
| `viewer@example.com` | `password123` | `viewer`: read-only, picking and undo return **403** (can read the activity log) |

## Endpoints

Every `/api/orders*` and `/api/activity` call needs `Authorization: Bearer <access_token>`.

| Method | Path | Use |
|---|---|---|
| POST | `/api/auth/login` | Log in and get a token |
| POST | `/api/auth/logout` | End the session (204) |
| GET | `/api/orders` | List orders, newest first. Optional `?status=PENDING\|PICKING\|COMPLETED` |
| GET | `/api/orders/{id}` | One order with its lines |
| POST | `/api/orders/{id}/picks` | Confirm a pick on one line. Returns the updated order |
| POST | `/api/orders/{id}/undo` | Reset one line's picked quantity to 0. Returns the updated order |
| GET | `/api/orders/{id}/activity` | Pick and undo history of one order, newest first |
| GET | `/api/activity` | Pick and undo history of every order, newest first |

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

The seed data is the same as `SampleOrders.kt` (ORD-1001 to ORD-1003), plus two more pending orders (ORD-1004, ORD-1005). The activity log is seeded with the history behind those quantities (see below).

### POST /api/orders/{id}/picks

The body is `PickingRequest`. `orderId` is optional, but if you send it, it must match the URL.

```json
{ "requestId": "3f0c…uuid", "orderId": "ORD-1001", "orderLineId": "LINE-101", "pickedQuantity": 2 }
```

The response is 200 with the **updated order**, in the same shape as GET. The server works out the status itself: PENDING, then PICKING, then COMPLETED once every line is fully picked.

**`requestId` is an idempotency key.** Sending the same `requestId` again does not pick twice: the server answers 200 with the current order and the header `Idempotent-Replayed: true`. Reusing a `requestId` with a different line or quantity returns 409. Make a new UUID for each new pick, and reuse it only when retrying that same pick.

### POST /api/orders/{id}/undo

Puts back everything picked on one line: its `pickedQuantity` goes back to **0**, whether the line was fully or partly picked (required 5, picked 3 or 5, undo, picked 0). The body has the same shape as a pick, without the quantity:

```json
{ "requestId": "7b1e…uuid", "orderId": "ORD-1002", "orderLineId": "LINE-201" }
```

The response is 200 with the **updated order**. The status is worked out again, so a COMPLETED order goes back to PICKING, or to PENDING when nothing else on it is picked. Undo is allowed on completed orders.

`requestId` works as for picks: sending the same undo again answers 200 with `Idempotent-Replayed: true` and does not log a second undo. A `requestId` already used for a pick, or for an undo of another line, returns 409 `request_id_conflict`. Undoing a line with nothing picked returns 409 `nothing_to_undo`.

### GET /api/orders/{id}/activity and GET /api/activity

Every accepted pick and undo is recorded in the same transaction as the change, with who did it and when. Both endpoints return a JSON array, newest first:

```json
[
  { "id": 5, "action": "UNDO", "orderId": "ORD-1002", "orderLineId": "LINE-201",
    "itemName": "Industrial Safety Gloves", "quantity": 4, "pickedBefore": 4, "pickedAfter": 0,
    "username": "picker2@example.com", "createdAt": 1733995800000 }
]
```

- `action` is `PICK` or `UNDO`. `quantity` is the number of units picked, or put back by the undo.
- `pickedBefore` and `pickedAfter` are the line's picked quantity around the action. `createdAt` is epoch milliseconds.
- Optional query filters on both: `?orderLineId=LINE-201`, `?action=PICK|UNDO`, `?username=picker2@example.com`, `?limit=` (1 to 500, default 100). `/api/activity` also takes `?orderId=`.
- Any logged-in account can read the log, the viewer included. An unknown order on `/api/orders/{id}/activity` returns 404.

The seeded log has 8 entries that end at the seeded quantities: ORD-1001 LINE-101 was picked and then undone (so the order is PENDING), ORD-1002 LINE-201 was picked, undone by `picker2`, and picked again, and ORD-1003 was picked in two goes.

## Errors

Every error has the same body, so `error.message` can be shown to the user directly:

```json
{ "error": "exceeds_remaining", "message": "Cannot pick 4: only 3 remaining for Wireless Barcode Scanner",
  "details": { "remainingQuantity": 3, "order": { "...": "current order" } } }
```

| Status | `error` | When |
|---|---|---|
| 400 | `validation_error`, `invalid_json` | Missing fields, a quantity that is zero, negative or not a whole number, or a bad activity filter |
| 401 | `invalid_credentials` | Wrong username or password |
| 401 | `missing_token`, `invalid_token`, `token_expired` | No token, an unknown token, or an expired session. Send the user back to login |
| 403 | `forbidden` | The viewer account tried to pick or undo |
| 404 | `order_not_found`, `line_not_found`, `not_found` | Unknown order, line or route |
| 409 | `exceeds_remaining` | The quantity is more than what's left, usually because the app shows stale numbers. `details.order` holds the fresh order |
| 409 | `order_completed` | The order is already complete |
| 409 | `request_id_conflict` | A `requestId` was reused for a different pick or undo |
| 409 | `nothing_to_undo` | Undo on a line whose picked quantity is already 0. `details.order` holds the fresh order |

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
