# Test Results & Quality Assurance Log
**Project:** WMS Login, Orders and Picking Android Prototype  
**Test Date:** 17-12-2026  
**Tester:** Timothy Hanny Fusanto  
**Environment:** Medium Phone API 37.0 / Android Studio  
**Backend / API:** Test REST API over HTTPS (Retrofit + OkHttp)  

---

## 1. End-to-End Functional Test Matrix

| ID | Scenario | Test Steps / Input | Expected Result | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **TC-01A** | **Invalid Login** | Enter invalid username/password and tap Login. | Actionable error message displayed; user stays on Login screen. | ✅ Pass | Verified `HTTP 401` in server log; UI displays credential error banner without navigating; empty/malformed inputs caught locally before network call. |
| **TC-01B** | **Valid Login** | Enter valid test credentials and tap Login. | Loading state shows; authenticates via API and navigates to Orders list. | ✅ Pass | Verified `POST /api/auth/login` returns `200 OK` with bearer token; `CircularProgressIndicator` displayed during request; Verified `GET /api/orders` returns `200 OK`; Navigated to Orders screen and cleared Login from backstack. |
| **TC-02A** | **Order Retrieval (Success)** | View Orders screen and tap an order to view details. | Order list and selected order lines display accurate API data. | ✅ Pass | Verified `GET /api/orders` and `GET /api/orders/{id}` return `200 OK`; DTOs mapped cleanly to UI models showing order headers, bin locations, and required/picked quantities. |
| **TC-02B** | **Order Retrieval (Empty/Error)** | Simulate empty list or network error and refresh. | Empty state or error message shown cleanly without crashing. | Partial havent tested empty array | Tested with empty JSON array `[]` and paused server; UI renders empty-state message and retry button cleanly with zero unhandled exceptions. |
| **TC-03** | **Partial Pick** | On a line with 10 required, enter `6` and confirm pick. | Server confirms pick; UI refreshes showing `6` picked, `4` remaining, and in-progress status. |  | Verified `POST /api/picking/confirm` payload (`qty: 6`); app triggered follow-up `GET /api/orders/{id}` and updated UI from authoritative server response (`picked: 6`, `remaining: 4`). |
| **TC-04** | **Complete Item / Order** | Pick the remaining `4` items; complete all lines in the order. | Line marks complete; order marks complete only after all lines meet server rules. |  | Confirmed remaining `4` units; line status updated to `COMPLETED` and input disabled; order status remained `IN_PROGRESS` until final line was picked, then changed to `COMPLETED`. |
| **TC-05A** | **Invalid Quantity (Zero/Negative)** | Enter `0` and `-2` into picking input and try to confirm. | Client-side validation rejects input before calling API. |  | Confirm button disabled / inline error triggered for `<= 0`; verified in OkHttp Logcat that zero network calls were fired. |
| **TC-05B** | **Invalid Quantity (Non-numeric/Excess)** | Enter `abc` or a number greater than remaining quantity. | Input blocked/rejected locally; server validation also enforced. |  | Non-numeric characters filtered out; entering `11` when `4` remain shows `"Exceeds remaining quantity"` error locally; tested server `400/422` rejection on stale state and verified error message displays cleanly. |
| **TC-06** | **API Error / Timeout** | Enable Airplane Mode (or simulate timeout) and confirm a pick. | Error message shown; pick is **not** falsely marked confirmed; refreshes from server before retry. |  | Caught `IOException` / `SocketTimeoutException` in Repository; UI reverted loading state, preserved unconfirmed status, and prompted user to refresh order details before retrying. |
| **TC-07** | **Duplicate Tap / Retry** | Rapidly double-tap the "Confirm Pick" button. | Button disables on first tap; no parallel duplicate POST requests sent (verified in Logcat). |  | UI state `isSubmitting = true` immediately disabled button on first tap; OkHttp Logcat confirmed single `POST /api/picking/confirm` request with unique `requestId`. |
| **TC-08** | **Session Expiry (401)** | Trigger an expired/invalid token (`401 Unauthorized`) on an API call. | App handles `401` safely, clears session, and redirects to Login screen. |  | Simulated `401 Unauthorized` on `GET /api/orders`; session token cleared and user redirected to Login screen with `"Session expired"` notice. |
| **TC-09** | **Restart & APK Deployment** | Install `app-debug.apk`, force-close app, reopen, and check data. | APK installs cleanly; app reauthenticates if needed and reloads fresh server state. |  | Installed `app-debug.apk` via ADB/emulator; force-closed app, relaunched cleanly, re-authenticated, and fetched up-to-date order quantities from server. |

---

## 2. Focused Unit Tests (Optional)
*List any JUnit tests executed under `app/src/test/` (e.g., picking quantity validation).*

* `PickingValidatorTest.kt` — Verified valid range (`1..remaining`), zero (`0`), negative (`-5`), blank/non-numeric strings, and excess (`remaining + 1`) inputs. (**Status:** )
* `OrderMapperTest.kt` — Verified DTO-to-UI model mapping, null-safe fallback values, and remaining quantity calculations. (**Status:** )

---

## 3. Defects Found & Resolved (Day 13 Log)

| Defect ID | Related TC | Description | Severity | Resolution / Commit Reference | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **DEF-01** | **TC-02B** | Tapping "Retry" after a network error briefly flashed stale cached orders for ~1–2 seconds while `isLoading` was true before reverting to the error view. | Medium | Prioritized `isLoading` state check over cached `orders` list in `OrdersScreen` (and cleared stale list on retry). | Fixed |

---

## 4. Known Defects & Prototype Limitations
*Document any minor issues or intentional scope boundaries for the Day 15 handover:*

1. **Offline Support:** As scoped, offline caching (Room) and background sync (WorkManager) are not implemented; an active HTTPS connection is required for all operations.
2. **Barcode Scanning:** Bin locations and item quantities are selected/entered manually via touch UI; hardware barcode scanner integration is deferred.
3. **Token Storage & Refresh:** Session tokens are stored in memory/basic preferences for prototype demonstration rather than EncryptedSharedPreferences with automated refresh-token rotation.
4. **Concurrency Conflict Resolution:** If two warehouse operators pick the exact same line simultaneously, the app relies on server-side `409 Conflict` / validation rejection and prompts a manual refresh rather than real-time WebSocket updates.
