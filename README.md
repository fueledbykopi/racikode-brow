# BrowserGuweh

An ultra-fast, smooth, modern Android browser modeled after the latest **iOS 26 Safari Liquid Glass** experience with full **Tab Groups**, powered by Android's default **System WebView** (`minSdk 28` Android 9 through `targetSdk 35` Android 15+).

Made with love by **vibecodingmom.ai**.

## Key Features

- **Latest iOS 26 Safari Liquid Glass UI & Tab Groups**:
  - Compact floating Liquid Glass bar (`[ ‹ ] [ ⬚ domain.com ↻ ] [ ••• ]`), plus Bottom and Top Safari layout options.
  - Persistent custom **Tab Groups** (create, rename, color-code, pin tabs, move tabs between groups, Private Browsing).
- **7 Customizable Themes + Smart Force Dark Mode**:
  - Safari Glass, Dark AMOLED, GTA 6 Vice, Tech Blueprint, Cyberpunk 2077, Retro Arcade, The Man, and luminance-aware Force Dark Mode for every webpage.
- **Ultra-Aggressive Built-In Ad Blocker**:
  - Multi-layered network blocking (`WebViewClient` + `ServiceWorkerControllerCompat`), heuristic ad-host & path blocking, YouTube JSON ad-pruning + auto-skipper, real-time `MutationObserver` DOM ad sweeper, click-hijack/popunder shield, and automatic background sync of EasyList, EasyPrivacy, uBlock Origin, AdGuard Mobile, Peter Lowe, and ABPindo filter lists.
- **Dedicated Multi-Threaded Advanced Download Manager**:
  - Segmented HTTP `Range` downloads (`1–16` threads), persistent Pause/Resume, speed & ETA, `blob:`/`data:` bridge, and Foreground Service notifications.

## GitHub Actions APK Build

Triggers automatically on push via `.github/workflows/build-apk.yml` and publishes **`BrowserGuweh-debug.apk`** and **`BrowserGuweh-release.apk`** in artifact **`BrowserGuweh-APKs`**.
