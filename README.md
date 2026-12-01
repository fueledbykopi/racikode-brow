# BrowserGuweh

An ultra-fast, smooth, modern Android browser modeled after the latest **iOS 26 Safari Liquid Glass** experience with full **Tab Groups**, powered by Android's default **System WebView** (`minSdk 28` Android 9 through `targetSdk 35` Android 15+).

Made with love by **vibecodingmom.ai**.

## Key Features

- **Latest iOS 26 Safari Liquid Glass UI, Cleaner Tabs & Drag-to-Group**:
  - Compact floating Liquid Glass bar, Bottom bar, and Top bar layouts with **fully customizable toolbar icons & ordering**.
  - High-clarity Tab Switcher with **1-tap Normal ↔ Private switcher**, horizontal Tab Group pills, and **drag-and-drop tabs onto another tab or group pill to create/organize Tab Groups**.
- **YouTube Background Playback & Widevine DRM Support**:
  - Keeps YouTube & web audio playing smoothly when switching apps or turning off the screen, complete with lockscreen/notification media controls (`MediaPlaybackService`).
  - Built-in **Widevine DRM (`RESOURCE_PROTECTED_MEDIA_ID`)** support for protected streaming sites.
- **Eye Care Mode with Screen Dimmer**:
  - Adjustable warm blue-light filter + extra software screen dimmer (with 1-tap Reading, Evening & Deep Night presets).
- **7 Customizable Themes + Smart Force Dark Mode**:
  - Safari Glass, Dark AMOLED, GTA 6 Vice, Tech Blueprint, Cyberpunk 2077, Retro Arcade, The Man, and luminance-aware Force Dark Mode for every webpage (including native YouTube Dark Mode).
- **Ultra-Aggressive Built-In Ad Blocker**:
  - Multi-layered network blocking (`WebViewClient` + `ServiceWorkerControllerCompat`) with wildcard & resource-type rules, heuristic ad-host & path blocking, YouTube `ytInitialPlayerResponse` / `fetch` / `XHR` JSON ad-pruning + auto-skipper + anti-adblock bypass, `navigator.sendBeacon` blocking, real-time `MutationObserver` DOM ad sweeper, and automatic sync of EasyList, EasyPrivacy, uBlock Origin, uBlock Quick Fixes, uBlock Annoyances, AdGuard Mobile, AdGuard DNS, Peter Lowe, and ABPindo.
- **External App Launch Confirmation**:
  - Always asks the user before any website attempts to open an external app (`intent://`, `market://`, custom app schemes) with option to stay in browser.
- **Dedicated Multi-Threaded Advanced Download Manager**:
  - Segmented HTTP `Range` downloads (`1–16` threads), persistent Pause/Resume, speed & ETA, `blob:`/`data:` bridge, and Foreground Service notifications.

## GitHub Actions APK Build

Triggers automatically on push via `.github/workflows/build-apk.yml` and publishes **`BrowserGuweh-debug.apk`** and **`BrowserGuweh-release.apk`** in artifact **`BrowserGuweh-APKs`**.
