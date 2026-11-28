# Racikode Browser

An ultra-fast, smooth, modern Android browser modeled after the latest **iOS Safari** Liquid Glass experience, powered by Android's default **System WebView** (`minSdk 28` Android 9 through `targetSdk 35` Android 15+).

## Key Features

- **Latest iOS Safari UI & Ergonomics**:
  - Floating translucent Liquid Glass bottom capsule address bar that auto-collapses on scroll and expands on tap/scroll-up.
  - Horizontal drag across the capsule bar to switch smoothly between tabs.
  - 2-column Safari Tab Switcher with live tab thumbnails and Normal / Private Browsing separation.
  - Reader View, Page Zoom (`50%`–`200%`), Desktop Site toggle, Find on Page, and Safari Favorites Start Page.
- **7 Customizable Themes**:
  - **Safari Glass (iOS Light)**
  - **Dark AMOLED** (true `#000000` OLED)
  - **GTA 6 Vice** (Leonida neon sunset & palm glow)
  - **Tech Blueprint** (precision cyan matrix grid HUD)
  - **Cyberpunk 2077** (high-voltage yellow & magenta)
  - **Retro Arcade** (80s synthwave & subtle scanlines)
  - **The Man** (executive obsidian & 24K gold)
  - Plus **Force Dark Mode on Websites** for Android 9–15+.
- **Brave-Grade Built-In Ad Blocker (Racikode Shields)**:
  - Network-level interception (`WebViewClient` + `ServiceWorkerControllerCompat`) using bundled EasyList, EasyPrivacy, Cosmetic Annoyances & ABPindo filters.
  - Live remote filter list updater (`EasyList`, `EasyPrivacy`, `Peter Lowe`, `ABPindo`).
  - Cosmetic CSS ad hiding, YouTube mobile ad auto-skipper & promo remover, anti-adblock defuser, popunder/redirect blocking, tracking query parameter stripping (`utm_*`, `fbclid`, `gclid`, `igshid`, etc.), HTTPS Auto-Upgrade, and per-site Shields overrides with live Blocked Requests log.
- **Dedicated Advanced Multi-Threaded Download Manager**:
  - Parallel segmented downloads (`1–16` threads via HTTP `Range` requests) with persistent chunk offsets in SQLite.
  - Real-time speed, ETA, Pause / Resume / Retry / Cancel, `+ Add URL` dialog, `blob:`/`data:` file bridge, Foreground Service notifications with quick actions, and Android 9–15+ `MediaStore` / `FileProvider` support.
- **Modern Web Compatibility**:
  - Hardware-accelerated WebView, HTML5 fullscreen video with immersive mode, WebRTC Camera/Mic & Geolocation permission prompts, File Upload chooser, Picture-in-Picture support, and Android Default Browser intent handling.

## GitHub Actions APK Build

Push to `main` or trigger **Build Racikode Browser APK** manually under the **Actions** tab in GitHub (`.github/workflows/build-apk.yml`). It runs unit tests (`testDebugUnitTest`) and uploads both:
- `RacikodeBrowser-debug.apk`
- `RacikodeBrowser-release.apk` (signed & ready to install)
