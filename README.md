# WMS Login, Orders & Picking — Android Prototype

**Developer:** Timothy Hanny Fusanto  
**Platform:** Native Android (Kotlin + Jetpack Compose)  
**Deliverable:** 15-Day Self-Study Prototype & Technical Handover

---

## 1. Project Overview
This application is a native Android Warehouse Management System (WMS) prototype built with Kotlin and Jetpack Compose. It enables warehouse operators to authenticate via REST API, browse available orders, inspect order line details, confirm partial or full item picks, undo picks when needed, and review a read-only activity log with server-authoritative validation and network failure resilience.

### Core Capabilities
* **Authentication & Session Management:** Token-based login/logout with persistent token storage (`SharedPreferences`), automatic `Authorization: Bearer <access_token>` header injection via `AuthInterceptor`, and global `401 Unauthorized` session expiry redirection.
* **Order Listing & Details:** Fetches real-time order headers and line items (bin locations, required, picked, and remaining quantities) mapped cleanly from `@Serializable` DTOs to domain models.
* **Partial & Full Picking:** Client-side validation (rejecting empty, zero, negative, non-numeric, and excess quantities) paired with server-authoritative confirmation (`POST /api/orders/{id}/picks`) and automatic state refresh.
* **Per-Line Undo Pick:** Reverts picked quantities for a line item (`POST /api/orders/{id}/undo`) via an inline icon-only tinted button (`UndoIconButton`) on the same action row—keeping undo accessible even on `COMPLETED` orders—while sharing the same idempotent `requestId` retry strategy as picking.
* **Read-Only Order Activity Log:** Displays chronological `PICK` and `UNDO` history per order (`GET /api/orders/{id}/activity`) accessible from the picking screen's overflow menu, featuring action badges, signed delta pills (`+2` / `-4`), tabular numerals (`tnum`), pull-to-refresh, and retryable error states.
* **Resilience & Idempotency:** Disables duplicate submissions per order line while in-flight (`submittingLineIds` and `undoingLineIds`), attaches per-attempt UUID `requestId`s to safely handle network timeouts/retries, and refreshes server state on uncertain failures before retrying.

---

## 2. Independent Enhancements (Day 14–15)
In addition to the baseline functional requirements, several UX and operational enhancements were independently designed and implemented:

1. **Order Status Filter Dropdown (`OrderListScreen`):**
    * Added a header dropdown menu (`All`, `Pending`, `Picking`, `Completed`) powered by a custom `displayName` property on `OrderStatus`.
    * Implemented via Unidirectional Data Flow (UDF): `OrderListViewModel` stores `selectedStatus` in `OrderListUiState` (surviving screen rotation without extra API calls) while `filteredOrders` is reactively derived in the UI state.
2. **Pull-to-Refresh (`AppRefreshContainer`):**
    * Integrated Material 3 pull-to-refresh across the Order List (including the empty-list state), Order Details, and Order Activity Log screens.
    * Separated `isRefreshing` (non-blocking top indicator when data is already visible) from `isLoading` (full-screen indicator on initial load or error retry) to prevent stale-data flashes.
3. **Inline Undo Pick & Read-Only Activity Log:**
    * Added a responsive picking action row pairing a weighted `Pick Qty` field (`widthIn(min = 72.dp)`), `Max`, `Confirm` (with compact inline `CircularProgressIndicator`), and a subtle error-tinted `UndoIconButton` when `pickedQuantity > 0`.
    * Built `OrderActivityLogScreen` with signed delta pills (`+N` / `-N`), semantic `contentDescription` labels, and tabular numerals for fast scanning without exposing destructive actions in the history view.

---

## 3. Architecture & Project Structure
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
│       ├── data/      # OrderApiService, Order/Picking/Undo/ActivityLog DTOs, OrderMappers, OrderRepository (Remote & Fake)
│       ├── model/     # Domain models (Order, OrderLine, OrderStatus, PickingRequest, UndoPickRequest, OrderActivityLog)
│       └── ui/        # Sub-packages for list/, detail/, picking/, and log/ (Screen, UiState, ViewModel)
├── MainActivity.kt
└── WarehouseApplication.kt
```

### Key Architectural Decisions
* **DTO vs. Domain Separation:** `@Serializable` DTOs (`LoginResponseDto`, `OrderDto`, `OrderLineDto`, `PickingRequestDto`, `UndoPickRequestDto`, `OrderActivityLogDto`) isolate JSON serialization rules in the data layer and map via `OrderMappers` into clean domain models (`Order`, `OrderLine`, `OrderActivityLog`).
* **Repository Abstraction:** `AuthRepository` and `OrderRepository` interfaces decouple ViewModels from data sources, supporting both `Remote` API implementations and `Fake` mock implementations.
* **Reactive State & One-Time Events:** Screens observe immutable `StateFlow<UiState>` via `collectAsStateWithLifecycle()`, while global `401` session expiration is broadcast from `TokenManager` via `SharedFlow` to reset the navigation back stack safely.
* **Idempotent Picking & Undo:** `OrderPickingViewModel` tracks active `UUID` request IDs separately per order line (`pendingPickRequestIds` and `pendingUndoRequestIds`), reusing the exact `requestId` across network timeouts and clearing it only upon server confirmation or definitive `4xx` rejection.

---

## 4. API Contract & Sample Payloads

| Method | Endpoint | Purpose |
| :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Authenticates user credentials and returns a bearer `access_token`. |
| `POST` | `/api/auth/logout` | Ends the active session (`204 No Content`). |
| `GET` | `/api/orders` | Retrieves the list of available orders (`PENDING`, `PICKING`, `COMPLETED`). |
| `GET` | `/api/orders/{id}` | Retrieves one order with its line items, bin locations, and quantities. |
| `POST` | `/api/orders/{id}/picks` | Submits an idempotent pick confirmation and returns the updated order. |
| `POST` | `/api/orders/{id}/undo` | Submits an idempotent undo pick request for a line item and returns the updated order. |
| `GET` | `/api/orders/{id}/activity` | Retrieves the read-only JSON array of `PICK` and `UNDO` activity log entries for an order. |

### Sample Request (`POST /api/orders/{id}/picks`)
```json
{
  "requestId": "3f0c8400-e29b-41d4-a716-446655440000",
  "orderId": "ORD-1001",
  "orderLineId": "LINE-101",
  "pickedQuantity": 2
}
```

### Sample Response (`GET /api/orders/{id}`, `POST /api/orders/{id}/picks` & `POST /api/orders/{id}/undo`)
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

### Sample Response (`GET /api/orders/{id}/activity`)
```json
[
  {
    "id": 9,
    "action": "PICK",
    "orderId": "ORD-1002",
    "orderLineId": "LINE-201",
    "itemName": "Industrial Safety Gloves",
    "quantity": 2,
    "pickedBefore": 0,
    "pickedAfter": 2,
    "username": "picker@example.com",
    "createdAt": 1734076800000
  }
]
```

---

## 5. Setup & Running Instructions

### Prerequisites
* **Android Studio** (Ladybug or newer) with JDK 17+
* **Android Emulator** (API 34+) or physical Android device on the same Wi-Fi network
* **Node.js 22.13+** to run the local SQLite mock backend (`mock-server`)

### Starting the Backend
```bash
cd mock-server
npm start   # Runs at http://localhost:3000
```

### Building & Running the Android App
1. Open the Android project root in **Android Studio** and let Gradle sync.
2. Confirm `BASE_URL` in `NetworkClient` / `AppContainer` is set to `http://localhost:3000`.
3. Click **Run (`Shift + F10`)**, or install the debug APK located at `app/build/outputs/apk/debug/app-debug.apk`.

### Test Accounts

| Role | Username / Email | Password | Permissions |
| :--- | :--- | :--- | :--- |
| **Picker** | `picker@example.com` | `password123` | Full access (view orders, confirm/undo picks, view activity log) |

---

## 6. Quality Assurance & Known Limitations
* **Test Evidence:** Full manual test results (`TC-01A` to `TC-13`) and resolved defects (`DEF-01` to `DEF-03`) are documented in `docs/testing.md`.
* **Prototype Scope Boundaries:**
    * **Online-Only:** Local database caching (`Room`) and background sync (`WorkManager`) are deferred; an active connection is required.
    * **Manual Entry:** Hardware barcode scanner integration is deferred in favor of manual quantity input.
    * **Token Security:** Session tokens are stored in standard `SharedPreferences` without hardware keystore encryption or automated refresh-token rotation.