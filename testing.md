# Test Results & Quality Assurance Log
**Project:** WMS Login, Orders and Picking Android Prototype  
**Test Date:** 17-12-2026 to 22-12-2026  
**Tester:** Timothy Hanny Fusanto  
**Environment:** Medium Phone API 37.0 / Android Studio  
**Backend / API:** Local Node.js + SQLite Mock Warehouse API (`http://localhost`)  
**App Build:** Debug APK (`app-debug.apk`)

---

## 1. End-to-End Functional Test Matrix

| ID | Scenario | Test Steps / Input | Expected Result | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **TC-01A** | **Invalid Login** | Enter invalid username/password and tap Login. | Actionable error message displayed; user stays on Login screen. | ✅ Pass | Verified `HTTP 401` (`invalid_credentials`) in server log; UI displays credential error banner without navigating; empty/malformed inputs caught locally before network call. |
| **TC-01B** | **Valid Login** | Enter `picker@example.com` / `password123` and tap Login. | Loading state shows; authenticates via API and navigates to Orders list. | ✅ Pass | Verified `POST /api/auth/login` returns `200 OK` with bearer `access_token`; `CircularProgressIndicator` displayed during request; verified `GET /api/orders` returns `200 OK`; navigated to Orders screen and cleared Login from backstack. |
| **TC-02A** | **Order Retrieval (Success)** | View Orders screen and tap an order to view details. | Order list and selected order lines display accurate API data. | ✅ Pass | Verified `GET /api/orders` and `GET /api/orders/{id}` return `200 OK`; DTOs mapped cleanly to domain models showing order headers, bin locations, and required/picked quantities. |
| **TC-02B** | **Order Retrieval (Empty/Error)** | Run `npm run clear-orders` for empty list, or stop server for network error, and refresh. | Empty state or error message shown cleanly without crashing. | ✅ Pass | Tested with empty JSON array `[]` (`npm run clear-orders`) and stopped local server; UI renders empty-state message with Refresh button and error banner with Retry button cleanly. |
| **TC-03** | **Partial Pick** | On a line with 12 required, enter `5` and confirm pick. | Server confirms pick; UI updates showing `5` picked, `7` remaining, and `PICKING` status. | ✅ Pass | Verified `POST /api/orders/{id}/picks` payload (`pickedQuantity: 5`); UI updated directly from authoritative `200 OK` server response (`picked: 5`, `remaining: 7`, status `PICKING`). |
| **TC-04** | **Complete Item / Order** | Pick the remaining `7` items; complete all lines in the order. | Line marks complete; order marks `COMPLETED` only after all lines are fully picked. | ✅ Pass | Confirmed remaining `7` units; line input disabled upon reaching required quantity; order status remained `PICKING` until final line was picked, then changed to `COMPLETED`. |
| **TC-05A** | **Invalid Quantity (Zero/Negative)** | Enter `0` and `-2` into picking input and try to confirm. | Client-side validation rejects input before calling API. | ✅ Pass | Inline validation error triggered for `<= 0` (`"Quantity must be greater than 0"`); verified in OkHttp Logcat that zero network calls were fired. |
| **TC-05B** | **Invalid Quantity (Non-numeric/Excess)** | Enter `abc` or a number greater than remaining quantity. | Client-side validation rejects input before calling API. | ✅ Pass | Non-numeric input shows `"Must be a valid whole number"`; entering `11` when `7` remain shows `"Cannot exceed remaining (7)"` locally. |
| **TC-06** | **API Error / Timeout** | Stop local server (or trigger `__mock/chaos` timeout) before tapping Confirm on a valid pick quantity. | Error message shown; pick is not falsely marked confirmed; refreshes from server before retry. | ✅ Pass | Stopped local backend server before confirming pick; UI displayed `"Connection lost. Check your network"` error banner without incrementing picked quantity, and preserved the pending idempotency `requestId` for safe retry. |
| **TC-07** | **Duplicate Tap / Retry** | Add 3s latency (`__mock/chaos` `delayMs: 3000`) and rapidly double-tap "Confirm Pick". | Button disables on first tap; no parallel duplicate POST requests sent (verified in Logcat). | ✅ Pass | UI state `submittingLineIds` immediately disabled button on first tap; OkHttp Logcat confirmed single `POST /api/orders/{id}/picks` request with unique UUID `requestId`. |
| **TC-08** | **Session Expiry (401)** | Trigger expired token (`POST /__mock/expire-sessions`) and perform an API call. | App handles `401` safely, clears session, and redirects to Login screen. | ✅ Pass | Triggered `401` (`token_expired`) on `GET /api/orders`; `AuthInterceptor` cleared saved token and emitted `sessionExpired`, clearing backstack and redirecting to Login screen. |
| **TC-09** | **Restart & APK Deployment** | Install `app-debug.apk`, force-close app, reopen, and check data. | APK installs cleanly; app persists/reauthenticates session and reloads fresh server state. | ✅ Pass | Installed `app-debug.apk` on emulator; force-closed app, relaunched cleanly, and fetched up-to-date order quantities from SQLite mock server. |
| **TC-10** | **Order Status Filter & Pull-to-Refresh (Day 14)** | Filter orders by `Pending`, `Picking`, `Completed`, and `All`; rotate screen and pull-to-refresh. | Orders filter immediately without extra network calls; filter persists on rotation; pull-to-refresh updates data. | ✅ Pass | Verified all status options in header dropdown (`OrderStatus.displayName`); active filter survived rotation and pull-to-refresh updated list cleanly. |
| **TC-11** | **Undo Pick (Partial & Completed Line)** | Pick units on a line, then tap the undo icon button; repeat on a `COMPLETED` order line. | `POST /api/orders/{id}/undo` succeeds; line resets picked count from authoritative response, and buttons disable while `undoingLineIds` is active. | ⏳ Pending Verification | Verify idempotent `requestId` sent on undo and order status re-evaluates properly when undoing a completed order. |
| **TC-12** | **Order Activity Log Display & Read-Only Mode** | Open overflow menu on `OrderPickingScreen` → tap **Activity Log**. | Navigates to `OrderActivityLogScreen`; renders chronological `PICK` / `UNDO` badges, signed delta pills (`+N` / `-N`), tabular numerals, timestamps, and read-only banner. | ⏳ Pending Verification | Verify pull-to-refresh updates list and no edit/undo buttons are exposed in the log view. |
| **TC-13** | **Order Activity Log Empty & Error/Retry** | Open Activity Log for an order with no picks, then stop server and tap **Retry**. | Empty state renders cleanly; stopped server shows `LogErrorState` with **Retry** button that triggers `loadOrderActivityLogs()`. | ⏳ Pending Verification | Confirm pull-to-refresh (`onRefresh`) and error retry (`onRetry`) behave independently (`isRefreshing` vs. `isLoading`). |

---

## 2. Defects Found & Resolved

| Defect ID | Related TC | Description | Severity | Resolution / Commit Reference | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **DEF-01** | **TC-02B** | Tapping "Retry" after a network error briefly flashed stale cached orders for ~1–2 seconds while `isLoading` remained `false` due to `orders.isEmpty()` check. | Medium | Updated `OrderListViewModel.loadOrders()` to set `isLoading = !isRefresh` so the loading indicator appears immediately on retry. | Fixed |
| **DEF-02** | **TC-02B** | Empty order list state (`No orders found`) lacked pull-to-refresh and a manual refresh button, preventing users from reloading when new orders arrived. | Medium | Wrapped the empty state in `AppRefreshContainer` with a vertically scrollable `Column` and manual `Refresh` button. | Fixed |
| **DEF-03** | **TC-12** | Opening the Order Activity Log threw a `kotlinx.serialization` error (`expected quotation mark "", but had '9' instead`) because `OrderActivityLogDto` declared numeric fields as `String`. | High | Updated `OrderActivityLogDto` numeric fields (`id`, `createdAt` as `Long`; `quantity`, `pickedBefore`, `pickedAfter` as `Int`) to match the JSON array returned by `GET /api/orders/{id}/activity`. | Fixed |

---

## 3. Known Defects & Prototype Limitations
*Document any minor issues or intentional scope boundaries for the Day 15 handover:*

1. **Offline Support:** As scoped, offline caching (Room) and background sync (WorkManager) are not implemented; an active connection is required for all operations.
2. **Barcode Scanning:** Bin locations and item quantities are selected/entered manually via touch UI; hardware barcode scanner integration is deferred.
3. **Token Storage & Refresh:** Session tokens are stored in standard `SharedPreferences` without hardware-backed encryption (`EncryptedSharedPreferences`), and expired tokens (`401`) require manual re-login rather than automated refresh-token rotation.
4. **Concurrency Conflict Resolution:** If two warehouse operators pick the exact same line simultaneously, the app relies on server-side `409 Conflict` (`exceeds_remaining`) rejection and prompts a refresh rather than real-time WebSocket updates.