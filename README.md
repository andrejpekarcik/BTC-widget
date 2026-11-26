# BTC Price Widget for Android

An Android home-screen widget that displays the live **Bitcoin (BTC-USD)** price fetched from **Yahoo Finance**, with a **configurable refresh interval** (default: every **1 minute**).

## Features
- **Yahoo Finance BTC-USD Feed**: Queries `https://query2.finance.yahoo.com/v8/finance/chart/BTC-USD?interval=1d&range=1d` (with automatic `query1` failover) for live `regularMarketPrice` and daily change (`previousClose` / `chartPreviousClose`).
- **Configurable Refresh Interval (Default 1 Minute)**:
  - Quick presets: `1m`, `2m`, `5m`, `15m`, `30m`, `60m`, or any custom value from `1` to `1440` minutes.
  - Uses `AlarmManager` (`setExactAndAllowWhileIdle` when permitted, gracefully falling back to `setAndAllowWhileIdle`) so sub-15-minute intervals work reliably, backed by a 15-minute `WorkManager` watchdog and `BOOT_COMPLETED` recovery.
- **Interactive Widget**:
  - Resizable dark Bitcoin-themed widget displaying price, colored gain/loss delta, refresh interval badge, and last-updated timestamp.
  - Tap **↻** to refresh immediately; tap **⚙** or the widget card to open settings.
- **Companion App & Widget Config Screen**:
  - Live preview card, refresh interval picker, one-tap **Allow Exact Alarms** helper (Android 12+), and **Add Widget to Home Screen** shortcut.

## Building & Installing

Requires **JDK 17 or 21** and the Android SDK (`compileSdk 35`, `minSdk 26`).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Install onto a connected Android device / emulator
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
