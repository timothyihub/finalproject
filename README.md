# Warehouse Picking Prototype (Android)

An Android prototype for warehouse order listing and item picking built with Kotlin, Jetpack Compose, Retrofit, and OkHttp.

## Prerequisites
- **Android Studio** (Ladybug or newer) with an Android Emulator or physical Android device (USB debugging enabled)
- **Node.js** (v22.13 or newer)

## How to Run

### 1. Start the Mock Server
Open a terminal in the project root and run:
```bash
cd mock-server
npm start
```
The server will start on `http://localhost:3000`.

### 2. Connect the Emulator/Device to `localhost:3000`
Because the app connects to `http://localhost:3000/`, forward port `3000` from your emulator/device to your computer:
```bash
adb reverse tcp:3000 tcp:3000
```
*(On Windows, if `adb` is not in your PATH, run: `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:3000 tcp:3000`)*

### 3. Run the Android App
1. Download and unzip the project folder (or clone the repository).
2. Open the project in **Android Studio** and wait for Gradle sync to finish.
3. Click **Run** (`Shift + F10`) on your emulator or connected device.

## Test Accounts

| Role | Email / Username | Password | Permissions |
|---|---|---|---|
| **Picker** | `picker@example.com` | `password123` | Full access (can view orders and confirm picks) |
| **Viewer** | `viewer@example.com` | `password123` | Read-only (confirming picks returns `403 Forbidden`) |
