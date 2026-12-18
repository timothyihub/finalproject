# WMS Login, Orders & Picking — Android Prototype

**Developer:** Timothy Hanny Fusanto  
**Platform:** Native Android (Kotlin + Jetpack Compose)  
**Backend:** Local Node.js + SQLite Mock Warehouse API  
**Deliverable:** 15-Day Self-Study Prototype & Technical Handover  

---

## 1. Project Overview
This application is a native Android Warehouse Management System (WMS) prototype built with Kotlin and Jetpack Compose. It enables warehouse operators to authenticate via REST API, browse available orders, inspect order line details, and confirm partial or full item picks with server-authoritative validation and network failure resilience.

### Core Capabilities
* **Authentication & Session Management:** Token-based login/logout with persistent token storage (`SharedPreferences`), automatic `Authorization: Bearer <access_token>` header injection via `AuthInterceptor`, and global `401 Unauthorized` session expiry redirection.
* **Order Listing & Details:** Fetches real-time order headers and line items (bin locations, required, picked, and remaining quantities) mapped cleanly from `@Serializable` DTOs to domain models.
* **Partial & Full Picking:** Client-side validation (rejecting empty, zero, negative, non-numeric, and excess quantities) paired with server-authoritative confirmation (`POST /api/orders/{id}/picks`) and automatic state refresh.
* **Resilience & Idempotency:** Disables duplicate submissions per order line while in-flight, attaches a per-attempt UUID `requestId` to safely handle network timeouts/retries (`Idempotent-Replayed: true`), and refreshes server state on uncertain failures before retrying.

---

## 2. Independent Enhancements (Day 14)
In addition to the baseline functional requirements, two UX enhancements were independently designed and implemented:

1. **Order Status Filter Dropdown (`OrderListScreen`):**
   * Added a header dropdown menu (`All`, `Pending`, `Picking`, `Completed`) powered by a custom `displayName` property on `OrderStatus`.
   * Implemented via Unidirectional Data Flow (UDF): `OrderListViewModel` stores `selectedStatus` in `OrderListUiState` (surviving screen rotation without extra API calls) while `filteredOrders` is reactively derived in the UI state.
2. **Pull-to-Refresh (`AppRefreshContainer`):**
   * Integrated Material 3 pull-to-refresh across the Order List (including the empty-list state) and Order Details screens.
   * Separated `isRefreshing` (non-blocking top indicator when data is already visible) from `isLoading` (full-screen indicator on initial load or error retry) to prevent stale-data flashes.

---

## 3. Android Architecture & Project Structure
The app follows **MVVM + Repository** architecture with manual dependency injection (`AppContainer`) and **Jetpack Navigation 3**:

```text
com.example.finalproject
├── core
│   ├── di/            # AppContainer (manual dependency injection)
│   ├── helper/        # DateFormatter and API error message parsers
│   ├── navigation/    # Navigation 3 setup (AppNavigation, Routes)
│   ├── network/       # NetworkClient, AuthInterceptor, TokenManager
│   └── ui/            # Theme, Color, Type, and reusable components (Navbar, AppRefreshContainer)
├── feature
│   ├── auth/
│   │   ├── data/      # AuthApiService, Login DTOs, AuthRepository (Remote & Fake)
│   │   └── ui/        # LoginScreen, LoginUiState, LoginViewModel
│   └── orders/
│       ├── data/      # OrderApiService, Order/Picking DTOs, OrderMappers, OrderRepository (Remote & Fake)
│       ├── model/     # Domain models (Order, OrderLine, OrderStatus, PickingRequest)
│       └── ui/        # Sub-packages for list/, detail/, and picking/ (Screen, UiState, ViewModel)
├── MainActivity.kt
└── WarehouseApplication.kt
```

### Key Architectural Decisions
* **DTO vs. Domain Separation:** `@Serializable` DTOs (`LoginResponseDto`, `OrderDto`, `OrderLineDto`, `PickingRequestDto`) isolate JSON serialization rules in the data layer and map via `OrderMappers` into clean domain models (`Order`, `OrderLine`).
* **Repository Abstraction:** `AuthRepository` and `OrderRepository` interfaces decouple ViewModels from data sources, supporting both `Remote` API implementations and `Fake` mock implementations.
* **Reactive State & One-Time Events:** Screens observe immutable `StateFlow<UiState>` via `collectAsStateWithLifecycle()`, while global `401` session expiration is broadcast from `TokenManager` via `SharedFlow` to reset the navigation back stack safely.
* **Idempotent Picking:** `OrderPickingViewModel` tracks active `UUID` request IDs per order line in memory, reusing the exact `requestId` across network timeouts and clearing it only upon server confirmation or definitive `4xx` rejection.

---

## 4. Setup & Running Instructions

### Step 1: Start the Mock Warehouse API (`mock-server`)
A small backend for the picking app with bearer token login, orders, and pick confirmation backed by SQLite. It requires zero npm installs and uses only Node's built-in `http` and `sqlite` modules (**Node 22.13+** required).

```bash
cd mock-server
npm start              # Starts at http://localhost:3000 (use PORT=4000 npm start to change)
npm test               # In a second terminal: 36 end-to-end checks (RESETS the database—do not run mid-demo)
npm run reset-db       # With the server stopped: restore initial seed data
npm run clear-orders   # Empty the order list while keeping accounts/logins (works while server runs)
```
The SQLite database file is created at `mock-server/data/warehouse.db` on first launch and persists across server restarts.

### Step 2: Configure Base URL & Run the Android App
1. Open the Android project root in **Android Studio** (Ladybug or newer, JDK 17+) and let Gradle sync.
2. Verify `BASE_URL` in `NetworkClient` / `AppContainer` (always keep the trailing `/` for Retrofit):

| Where the app runs | Retrofit base URL | Notes |
| :--- | :--- | :--- |
| **Android Emulator** | `http://10.0.2.2:3000/` | Standard emulator alias for host PC (`localhost` inside Android refers to the device itself). |
| **Physical Phone / LAN Fallback** | `http://<your computer's LAN IP>:3000/` | Printed by `mock-server` at startup. Add the IP to `res/xml/network_security_config.xml` if `10.0.2.2` is blocked by a local VPN/firewall. |

3. Click **Run (`Shift + F10`)**, or install the debug APK located at `app/build/outputs/apk/debug/app-debug.apk`.

### Test Accounts

| Username | Password | Role | Permissions |
| :--- | :--- | :--- | :--- |
| `picker@example.com` | `password123` | `picker` | Full access (view orders and confirm picks) |
| `viewer@example.com` | `password123` | `viewer` | Read-only (confirming picks returns **403**) |

---

## 5. API Contract & Payloads

Every `/api/orders*` request requires `Authorization: Bearer <access_token>`.

| Method | Path | Use |
| :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Log in and receive a bearer token (`1 hour` TTL by default). |
| `POST` | `/api/auth/logout` | End the session (`204 No Content`). |
| `GET` | `/api/orders` | List orders newest first (`PENDING`, `PICKING`, `COMPLETED`). Optional `?status=...` |
| `GET` | `/api/orders/{id}` | Retrieve one order with its line items. |
| `POST` | `/api/orders/{id}/picks` | Confirm a pick on one line; returns the updated order. |

### `POST /api/auth/login`
**Request (`LoginRequestDto`):**
```json
{ "username": "picker@example.com", "password": "password123" }
```
**Response (`200 OK` — `LoginResponseDto`):**
```json
{ "access_token": "q0Ql0…", "token_type": "Bearer" }
```

### `GET /api/orders` & `GET /api/orders/{id}`
Dates are epoch milliseconds (`Date(creationDate)`). Seed data includes `ORD-1001` to `ORD-1005`.
```json
{
  "id": "ORD-1002",
  "status": "PICKING",
  "creationDate": 1733990400000,
  "deliveryDate": 1734163200000,
  "lines": [
    {
      "id": "LINE-201",
      "itemName": "Industrial Safety Gloves",
      "location": "Aisle 4 - Bin D2",
      "requiredQuantity": 10,
      "pickedQuantity": 6,
      "price": 12
    }
  ]
}
```

### `POST /api/orders/{id}/picks`
**Request (`PickingRequest`):**
```json
{ "requestId": "3f0c…uuid", "orderId": "ORD-1001", "orderLineId": "LINE-101", "pickedQuantity": 2 }
```
* Returns `200 OK` with the **updated order**. Server automatically transitions order status (`PENDING` -> `PICKING` -> `COMPLETED`).
* **`requestId` Idempotency:** Re-sending the same `requestId` does not double-pick (`200 OK` + `Idempotent-Replayed: true`). Reusing a `requestId` with different line/quantity parameters returns `409 Conflict`.

### Error Responses
All errors return a uniform JSON body where `message` is surfaced cleanly in the UI:
```json
{
  "error": "exceeds_remaining",
  "message": "Cannot pick 4: only 3 remaining for Wireless Barcode Scanner",
  "details": { "remainingQuantity": 3, "order": { "...": "current order" } }
}
```

| Status | `error` | Trigger Condition |
| :--- | :--- | :--- |
| `400` | `validation_error`, `invalid_json` | Missing fields, or quantity `<= 0` / non-integer |
| `401` | `invalid_credentials` | Wrong username or password |
| `401` | `missing_token`, `invalid_token`, `token_expired` | Missing, invalid, or expired token (triggers redirect to Login) |
| `403` | `forbidden` | `viewer` account attempted to confirm a pick |
| `404` | `order_not_found`, `line_not_found`, `not_found` | Unknown order, line, or endpoint |
| `409` | `exceeds_remaining`, `order_completed`, `request_id_conflict` | Stale remaining quantity, already-completed order, or mismatched `requestId` reuse |

---

## 6. Simulating Failures & Resilience Testing (`__mock/chaos`)
Dev-only chaos endpoints allow testing loading states, double-tap protection, uncertain `POST` outcomes, and `401` expiry during demos:

```bash
# Add 3s latency to every API call (verify loading spinners & double-tap button disable)
curl -X POST http://localhost:3000/__mock/chaos -H "Content-Type: application/json" -d "{\"delayMs\":3000}"

# Force next request to fail (401, 403, 409, 500, 503, "timeout", or "drop")
curl -X POST http://localhost:3000/__mock/chaos -H "Content-Type: application/json" -d "{\"fail\":\"503\"}"

# Uncertain POST: server SAVES the pick in SQLite, but drops the HTTP response (verifies server refresh/idempotency)
curl -X POST http://localhost:3000/__mock/chaos -H "Content-Type: application/json" -d "{\"pickAfterCommit\":\"timeout\"}"

curl -X POST http://localhost:3000/__mock/expire-sessions   # Invalidate all tokens -> triggers 401 redirect
curl -X DELETE http://localhost:3000/__mock/chaos           # Clear all chaos rules
curl -X POST http://localhost:3000/__mock/reset             # Reseed SQLite database & clear chaos
```

---

## 7. Quality Assurance & Known Limitations
* **Test Evidence:** Full manual test results (`TC-01A` to `TC-10`) and resolved defects (`DEF-01`, `DEF-02`) are documented in `docs/TEST_RESULTS.md`.
* **Prototype Scope Boundaries:**
  * **Online-Only:** Local database caching (`Room`) and background sync (`WorkManager`) are deferred; an active connection is required.
  * **Manual Entry:** Hardware barcode scanner integration is deferred in favor of manual quantity input.
  * **Token Security:** Session tokens are stored in standard `SharedPreferences` without hardware keystore encryption or automated refresh-token rotation.
  * **Cleartext HTTP:** `network_security_config.xml` permits cleartext HTTP for local development (`10.0.2.2` / local LAN IP); HTTPS is required for production deployment.

