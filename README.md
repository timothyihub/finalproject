# WMS Login, Orders & Picking — Android Prototype

**Developer:** Timothy Hanny Fusanto  
**Platform:** Native Android (Kotlin + Jetpack Compose)  
**Deliverable:** 15-Day Self-Study Prototype & Technical Handover  

---

## 1. Project Overview
This application is a native Android Warehouse Management System (WMS) prototype built with Kotlin and Jetpack Compose. It enables warehouse operators to authenticate via REST API, browse available orders, inspect order line details, and confirm partial or full item picks with server-authoritative validation and network failure resilience.

### Core Capabilities
* **Authentication & Session Management:** Token-based login/logout with persistent token storage (`SharedPreferences`), automatic `Authorization: Bearer` header injection via OkHttp interceptor, and global `401 Unauthorized` session expiry redirection.
* **Order Listing & Details:** Fetches real-time order headers and line items (bin locations, required, picked, and remaining quantities) mapped cleanly from network DTOs to domain/UI models.
* **Partial & Full Picking:** Client-side validation (rejecting zero, negative, non-numeric, and excess quantities) paired with server-authoritative confirmation and automatic state refresh.
* **Resilience & Idempotency:** Disables duplicate submissions while in-flight, attaches a per-attempt UUID `requestId` to prevent duplicate picks on retries, and refreshes server state on uncertain failures before retrying.

---

## 2. Independent Enhancements (Day 14)
In addition to the baseline functional requirements, two UX enhancements were independently designed and implemented:

1. **Order Status Filter Dropdown (`OrderListScreen`):**
   * Added a header dropdown menu (`All`, `Pending`, `In Progress`, `Completed`) powered by a custom `displayName` property on `OrderStatus`.
   * Implemented via Unidirectional Data Flow (UDF): `OrderListViewModel` stores `selectedStatus` in `OrderListUiState` (surviving configuration changes without extra API calls) while `filteredOrders` is reactively derived in the UI state.
2. **Pull-to-Refresh (`AppRefreshContainer`):**
   * Integrated Material 3 pull-to-refresh across the Order List (including the empty-list state) and Order Details screens.
   * Separated `isRefreshing` (non-blocking top indicator when data is already visible) from `isLoading` (full-screen indicator on initial load or error retry) to prevent jarring screen flashes.

---

## 3. Architecture & Code Structure
The app follows **MVVM + Repository** architecture with manual dependency injection (`AppContainer`) and **Jetpack Navigation 3**:

### Project Structure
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
│       ├── model/     # Domain models (Order, OrderLine, PickingRequest)
│       └── ui/        # Sub-packages for list/, detail/, and picking/ (Screen, UiState, ViewModel)
├── MainActivity.kt
└── WarehouseApplication.kt
```


### Key Architectural Decisions
* **DTO vs. Domain Separation:** `@Serializable` DTOs (`OrderLineDto`, `LoginResponseDto`) isolate JSON serialization rules in the data layer and map via `.toDomain()` into clean domain models (`Order`, `OrderLine`) used by ViewModels and Compose UI.
* **Reactive State & One-Time Events:** Screens observe immutable `StateFlow<UiState>` via `collectAsStateWithLifecycle()`, while global `401` session expiration is broadcast from `TokenManager` via `SharedFlow` to reset the navigation back stack safely.
* **Idempotent Picking:** `OrderPickingViewModel` tracks active `UUID` request IDs per order line in memory, preserving the same `requestId` across network timeouts and clearing it only upon server confirmation or definitive `4xx` rejection.

---

## 4. API Contract & Sample Payloads

| Method | Endpoint | Purpose |
| :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Authenticates user credentials and returns a session bearer token. |
| `GET` | `/api/orders` | Retrieves the list of available orders and their current statuses. |
| `GET` | `/api/orders/{id}` | Retrieves order header and line-level bin locations and quantities. |
| `POST` | `/api/picking/confirm` | Submits a pick confirmation (`requestId`, `orderId`, `orderLineId`, `pickedQuantity`) and returns the updated order. |

### Sample Request (`POST /api/picking/confirm`)
```json
{
  "requestId": "550e8400-e29b-41d4-a716-446655440000",
  "orderId": "ORD-1001",
  "orderLineId": "LINE-01",
  "pickedQuantity": 5
}
```

### Sample Response (`GET /api/orders/{id}`)
```json
{
  "id": "ORD-1001",
  "status": "IN_PROGRESS",
  "creationDate": "2026-12-17T08:00:00Z",
  "deliveryDate": "2026-12-18T17:00:00Z",
  "totalPrice": 240.00,
  "lines": [
    {
      "id": "LINE-01",
      "itemName": "Industrial Scanner",
      "location": "A-01-03",
      "requiredQuantity": 12,
      "pickedQuantity": 5,
      "price": 20.00
    }
  ]
}
```

---

## 5. Setup & Running Instructions

### Prerequisites
* **Android Studio** (Ladybug or newer recommended) with JDK 17+
* **Android Emulator** (API 34+) or physical Android device
* Running instance of the WMS Test REST API (accessible at `http://10.0.2.2:<PORT>/` from the emulator)

### Build & Run
1. Clone the repository and open the project root in **Android Studio**.
2. Verify the `BASE_URL` in `AppContainer` (or `BuildConfig`) points to your running test API server.
3. Let Gradle sync all dependencies (`Retrofit`, `OkHttp`, `Kotlinx Serialization`, `Navigation 3`).
4. Select your emulator/device and click **Run (`Shift + F10`)**, or install the pre-built debug APK (`app/build/outputs/apk/debug/app-debug.apk`).

### Test Credentials
* **Email / Username:** `[Insert your test username]`
* **Password:** `[Insert your test password]`

---

## 6. Quality Assurance & Known Limitations
* **Test Evidence:** Full manual test results (`TC-01A` to `TC-10`) and resolved defects (`DEF-01`, `DEF-02`) are documented in the QA Test Log (`docs/TEST_RESULTS.md`).
* **Scope Boundaries (Prototype):**
  * **Online-Only:** Local database caching (`Room`) and background sync (`WorkManager`) are deferred; an active connection is required.
  * **Manual Entry:** Hardware barcode scanner integration is deferred in favor of manual quantity input.
  * **Token Security:** Tokens are stored in standard `SharedPreferences` without hardware keystore encryption or automated refresh-token rotation.
