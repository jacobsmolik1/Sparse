# Sparse

A pure-typographic, lowercase, icon-free minimalist Android launcher built with Jetpack Compose.

## Install

- [Download Sparse-v1.1.0.apk](https://github.com/jacobsmolik1/Sparse/raw/master/releases/Sparse-v1.1.0.apk) (also available under [releases/](releases/Sparse-v1.1.0.apk) and [Releases](https://github.com/jacobsmolik1/Sparse/releases/latest)).
- Requires Android 8.0+ (`minSdk 26`).
- Open the downloaded `.apk` to install (allow "Install unknown apps" if prompted).
- Launch **Sparse**, then long-press the home screen → **settings** → **set as default launcher →**.

## Features

- **Minimal Home Screen**: Minute-synced clock, date, optional battery level (`+` while charging), Open-Meteo weather, today's upcoming calendar events, active focus-mode indicator, and pinned text-only apps with subtle notification dots.
- **First-Run Seeding**: Automatically seeds essential pinned apps (phone, messages, browser, camera) and wires clock and calendar tap targets on first launch.
- **Universal Media Controls**: Shows active or paused media metadata from any active `MediaSession` with compact `‹`, `❚❚`/`▶`, and `›` transport controls.
- **Smart App Drawer**:
  - Ranked search (exact, prefix, word prefix, acronyms like `ytm`, substring)
  - Inline arithmetic calculator (`= result`, tap to copy)
  - Web search fallback when typing queries
  - `frequent` (7-day + today weighted) or `a–z` sorting
  - Optional auto-launch on single match and auto-open keyboard
  - Right-edge A–Z thumb index rail and pull-down-at-top dismissal
- **Focus & Wellbeing**:
  - Toggleable Focus Mode with timed sessions (`25m`, `1h`, `2h`, or indefinite)
  - Configurable Mindful Pause countdown (`3s`, `5s`, `10s`)
  - Per-app daily open limits with 7-day open history
  - Daily opens summary and inline per-app `focus` / `pause` toggles
  - Deliberate 5-second emergency open option during Focus Mode
- **Per-App Controls**: Pin/unpin, rename (with reset), hide from drawer, daily limit, mindful pause, focus block, App Info, and uninstall (for user-installed apps).
- **Customization**: 32 background colors and 26 text colors with automatic light/dark Material color scheme and system-bar contrast, font families (`default`, `serif`, `mono`), sizes, alignment, vertical layout, status bar visibility, and configurable tap/swipe targets.

## Gestures

- **Swipe up** on home → app drawer
- **Swipe down** on home → expand notifications
- **Swipe left / right** on home → launch custom apps
- **Double-tap** empty home area → lock screen (requires Device Admin)
- **Long-press** empty home area → settings
- **Long-press** any app → app settings
- **Pull down at top** of drawer → return home

## Permissions

- **Query all packages** (`QUERY_ALL_PACKAGES`) — list and launch installed apps.
- **Internet** (`INTERNET`) — fetch current weather from Open-Meteo.
- **Location** (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`, optional) — last known coordinates for weather.
- **Calendar** (`READ_CALENDAR`, optional) — show today's upcoming events.
- **Expand status bar** (`EXPAND_STATUS_BAR`) — swipe-down gesture to open notifications.
- **Notification access** (optional) — universal Now Playing controls and filtered notification dots (excludes ongoing and group-summary notifications).
- **Device Admin** (optional) — lock the screen on double-tap.

## Build

Requires JDK 17+ and the Android SDK (`compileSdk 36`, `minSdk 26`).

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
```

APK outputs are placed under `app/build/outputs/apk/`.
