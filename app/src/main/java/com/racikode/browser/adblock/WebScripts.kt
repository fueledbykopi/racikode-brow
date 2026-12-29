package com.racikode.browser.adblock

/**
 * High-performance JavaScript payloads injected into WebView pages for:
 * 1. Early Document-Start YouTube JSON Ad-Pruning, Anti-Adblock Defusal, Anti-Popup & Anti-Fingerprinting
 * 2. Independent Cosmetic CSS Injection + Real-Time MutationObserver DOM Ad & Overlay Sweeper
 * 3. Smart Luminance-Aware Force Dark Mode (works reliably on ALL Android 9-15+ webpages & toggles live!)
 * 4. Safari Reader Mode & Blob Download Interception
 */
object WebScripts {

    private val docStartCache = java.util.concurrent.ConcurrentHashMap<Int, String>()

    /**
     * Safe to register via WebViewCompat.addDocumentStartJavaScript (runs BEFORE page scripts).
     * Cached by boolean flag bitmask so creating new tabs never re-allocates the 25 KB payload.
     */
    fun buildDocumentStartScript(
        enableShields: Boolean,
        enableAntiFingerprint: Boolean,
        enableVideoClickHijack: Boolean = true,
        enableBackgroundMedia: Boolean = true,
        preferDarkColorScheme: Boolean = true
    ): String {
        val key = (if (enableShields) 1 else 0) or
            (if (enableAntiFingerprint) 2 else 0) or
            (if (enableVideoClickHijack) 4 else 0) or
            (if (enableBackgroundMedia) 8 else 0) or
            (if (preferDarkColorScheme) 16 else 0)
        return docStartCache.getOrPut(key) {
            """
                (function() {
                  if (!window.__bgDocStartDone) {
                    window.__bgDocStartDone = true;
                    ${if (preferDarkColorScheme) PREFERS_DARK_SCHEME_HOOK else ""}
                    ${if (enableShields) ANTI_ADBLOCK_AND_POPUP_GUARD else ""}
                    ${if (enableShields && enableVideoClickHijack) VIDEO_CLICK_HIJACK_SHIELD_SCRIPT else ""}
                    ${if (enableShields) YOUTUBE_JSON_PRUNER else ""}
                    ${if (enableShields && enableAntiFingerprint) ANTI_FINGERPRINT_SCRIPT else ""}
                    ${if (enableBackgroundMedia) BACKGROUND_MEDIA_SCRIPT else ""}
                    $BLOB_INTERCEPT_SCRIPT
                  }
                })();
            """.trimIndent()
        }
    }

    /**
     * Ultra-lean post-commit script: omits the ~28 KB document-start fallback block completely on
     * devices supporting DOCUMENT_START_SCRIPT, cutting V8 parse & IPC overhead by >80% on every navigation!
     */
    fun buildPageShieldsScript(
        cosmeticCss: String,
        enableCosmetic: Boolean,
        enableAntiAdblock: Boolean,
        enableAntiFingerprint: Boolean,
        enableYoutubeAdSkip: Boolean,
        enableVideoClickHijack: Boolean = true,
        forceDarkWeb: Boolean,
        preferNativeDark: Boolean = true,
        enableBackgroundMedia: Boolean = true,
        enableDnsPrefetch: Boolean = true,
        includeDocumentStartFallback: Boolean = false
    ): String {
        val escapedCss = cosmeticCss
            .replace("\\", "\\\\")
            .replace("`", "\\`")
            .replace("$", "\\$")

        val fallbackBlock = if (includeDocumentStartFallback) {
            """
              if (!window.__bgDocStartDone) {
                ${if (preferNativeDark || forceDarkWeb) PREFERS_DARK_SCHEME_HOOK else ""}
                ${if (enableAntiAdblock) ANTI_ADBLOCK_AND_POPUP_GUARD else ""}
                ${if (enableVideoClickHijack) VIDEO_CLICK_HIJACK_SHIELD_SCRIPT else ""}
                ${if (enableAntiAdblock) YOUTUBE_JSON_PRUNER else ""}
                ${if (enableAntiFingerprint) ANTI_FINGERPRINT_SCRIPT else ""}
                ${if (enableBackgroundMedia) BACKGROUND_MEDIA_SCRIPT else ""}
                $BLOB_INTERCEPT_SCRIPT
              }
            """.trimIndent()
        } else ""

        return """
            (function() {
              window.__bgVideoHijackShield = ${if (enableVideoClickHijack) "true" else "false"};
              $fallbackBlock
              ${if (enableCosmetic && escapedCss.isNotEmpty()) buildCosmeticInjector(escapedCss) else ""}
              ${if (enableCosmetic) DOM_AD_SWEEPER_SCRIPT else ""}
              ${if (enableYoutubeAdSkip) YOUTUBE_AD_SKIP_SCRIPT else ""}
              ${if (enableDnsPrefetch) DNS_PREFETCH_SCRIPT else ""}
              ${buildForceDarkScript(enabled = forceDarkWeb, preferNativeDark = preferNativeDark)}
            })();
        """.trimIndent()
    }

    /**
     * Signals `prefers-color-scheme: dark` cleanly at document-start so ALL websites with built-in dark themes
     * (YouTube, Google, GitHub, Reddit, Wikipedia, X, MDN, Tailwind, etc.) automatically activate THEIR OWN native
     * dark mode WITHOUT any Force Dark CSS inversion!
     */
    private const val PREFERS_DARK_SCHEME_HOOK = """
        try {
          if (!window.__bgColorSchemeHooked) {
            window.__bgColorSchemeHooked = true;
            window.__bgPreferDark = true;
            const origMatchMedia = window.matchMedia ? window.matchMedia.bind(window) : null;
            if (origMatchMedia) {
              window.matchMedia = function(query) {
                const res = origMatchMedia(query);
                if (!window.__bgPreferDark || typeof query !== 'string') return res;
                const q = query.toLowerCase().replace(/\s+/g, '');
                if (q.includes('prefers-color-scheme:dark')) {
                  return new Proxy(res, {
                    get(target, prop) {
                      if (prop === 'matches') return true;
                      const v = target[prop];
                      return typeof v === 'function' ? v.bind(target) : v;
                    }
                  });
                }
                if (q.includes('prefers-color-scheme:light')) {
                  return new Proxy(res, {
                    get(target, prop) {
                      if (prop === 'matches') return false;
                      const v = target[prop];
                      return typeof v === 'function' ? v.bind(target) : v;
                    }
                  });
                }
                return res;
              };
            }
          }
        } catch (_) {}
    """

    /**
     * Native-First Dark Mode Engine:
     * - Default mode (enabled=false, preferNativeDark=true): signals EVERY website to use ITS OWN built-in
     *   dark theme via `prefers-color-scheme: dark`, `<meta name="color-scheme" content="dark light">`,
     *   `color-scheme: dark` where supported, and native YouTube/Wikipedia dark cookies — NEVER applying
     *   CSS `filter: invert(...)` force-darkening!
     * - Optional Force Dark mode (enabled=true): only applies luminance-aware fallback if user manually enables it.
     */
    fun buildForceDarkScript(enabled: Boolean, preferNativeDark: Boolean = enabled): String {
        if (!enabled && !preferNativeDark) {
            return """
                try {
                  window.__bgPreferDark = false;
                  ['bg-force-dark-style', 'bg-yt-dark-style', 'bg-native-scheme-style'].forEach(id => {
                    const el = document.getElementById(id);
                    if (el) el.remove();
                  });
                  if (document.documentElement) {
                    document.documentElement.removeAttribute('data-bg-dark');
                    document.documentElement.style.removeProperty('color-scheme');
                    if (location.hostname.includes('youtube.com')) {
                      document.documentElement.removeAttribute('dark');
                      document.cookie = 'PREF=f6=80000; path=/; domain=.youtube.com; max-age=31536000; SameSite=Lax';
                    }
                  }
                } catch (_) {}
            """.trimIndent()
        }

        // Native-only mode: invite ALL websites to use THEIR OWN built-in dark theme, NEVER invert light-only sites!
        if (!enabled && preferNativeDark) {
            return """
                try {
                  window.__bgPreferDark = true;
                  const forceEl = document.getElementById('bg-force-dark-style');
                  if (forceEl) forceEl.remove();
                  if (document.documentElement) {
                    document.documentElement.removeAttribute('data-bg-dark');
                  }
                  const applyNativeOnly = () => {
                    const root = document.documentElement;
                    if (!root) return;
                    const host = location.hostname || '';
                    if (host.includes('youtube.com')) {
                      root.setAttribute('dark', '');
                      root.setAttribute('darker-dark-theme', '');
                      root.style.colorScheme = 'dark';
                      document.cookie = 'PREF=f6=400; path=/; domain=.youtube.com; max-age=31536000; SameSite=Lax';
                      return;
                    }
                    const metaScheme = document.querySelector('meta[name="color-scheme"]');
                    const metaContent = (metaScheme && metaScheme.getAttribute('content') || '').toLowerCase();
                    const rootScheme = (getComputedStyle(root).colorScheme || '').toLowerCase();
                    if (metaContent.includes('dark') || rootScheme.includes('dark')) {
                      root.style.colorScheme = 'dark';
                    } else if (!metaScheme && document.head) {
                      const m = document.createElement('meta');
                      m.name = 'color-scheme';
                      m.content = 'dark light';
                      document.head.appendChild(m);
                    }
                  };
                  applyNativeOnly();
                  if (document.readyState === 'loading') {
                    document.addEventListener('DOMContentLoaded', applyNativeOnly, { once: true });
                  }
                } catch (_) {}
            """.trimIndent()
        }

        return """
            try {
              window.__bgPreferDark = true;
              const isYoutube = location.hostname.includes('youtube.com');
              if (isYoutube) {
                const applyYtDark = () => {
                  const root = document.documentElement;
                  if (!root) return;
                  root.setAttribute('dark', '');
                  root.setAttribute('darker-dark-theme', '');
                  root.style.colorScheme = 'dark';
                  document.cookie = 'PREF=f6=400; path=/; domain=.youtube.com; max-age=31536000; SameSite=Lax';
                  let st = document.getElementById('bg-yt-dark-style');
                  if (!st) {
                    st = document.createElement('style');
                    st.id = 'bg-yt-dark-style';
                    st.type = 'text/css';
                    st.textContent = [
                      ':root, html, body, ytm-app, ytd-app {',
                      '  color-scheme: dark !important;',
                      '  --yt-spec-base-background: #0f0f0f !important;',
                      '  --yt-spec-raised-background: #181818 !important;',
                      '  --yt-spec-menu-background: #212121 !important;',
                      '  --yt-spec-inverted-background: #f1f1f1 !important;',
                      '  --yt-spec-additive-background: rgba(255,255,255,0.1) !important;',
                      '  --yt-spec-outline: rgba(255,255,255,0.18) !important;',
                      '  --yt-spec-text-primary: #f1f1f1 !important;',
                      '  --yt-spec-text-secondary: #aaaaaa !important;',
                      '  --yt-spec-text-disabled: #717171 !important;',
                      '  --yt-spec-icon-active-other: #f1f1f1 !important;',
                      '  --yt-spec-icon-inactive: #aaaaaa !important;',
                      '  --yt-spec-general-background-a: #0f0f0f !important;',
                      '  --yt-spec-general-background-b: #181818 !important;',
                      '  --yt-spec-brand-background-primary: #181818 !important;',
                      '  --yt-spec-brand-background-solid: #181818 !important;',
                      '  background-color: #0f0f0f !important;',
                      '  color: #f1f1f1 !important;',
                      '}',
                      'ytm-mobile-topbar-renderer, .mobile-topbar-header, ytm-pivot-bar-renderer, ytm-chip-cloud-renderer, .chip-bar, ytm-section-list-renderer, ytm-single-column-watch-next-results-renderer, ytm-item-section-renderer, ytm-slim-video-metadata-section-renderer, ytm-comment-section-renderer, ytm-engagement-panel-section-list-renderer, .engagement-panel-container, ytm-search-box, header {',
                      '  background-color: #0f0f0f !important;',
                      '  color: #f1f1f1 !important;',
                      '}',
                      'ytm-pivot-bar-renderer, .mobile-topbar-header { border-color: rgba(255,255,255,0.1) !important; }',
                      'ytm-chip-cloud-chip-renderer .chip-container, .yt-spec-button-shape-next--mono.yt-spec-button-shape-next--tonal {',
                      '  background-color: #272727 !important;',
                      '  color: #f1f1f1 !important;',
                      '}',
                      'ytm-chip-cloud-chip-renderer[chip-style="STYLE_HOME_FILTER"][aria-selected="true"] .chip-container {',
                      '  background-color: #f1f1f1 !important;',
                      '  color: #0f0f0f !important;',
                      '}',
                      'a, h1, h2, h3, h4, .media-item-headline, .slim-video-information-title, .yt-core-attributed-string { color: #f1f1f1 !important; }',
                      '.subhead, .media-item-metadata, .ytm-badge-and-byline-item-byline, .comment-header { color: #aaaaaa !important; }',
                      'ytm-mobile-topbar-renderer svg, ytm-pivot-bar-renderer svg, button svg { fill: currentColor !important; }'
                    ].join('\n');
                    (document.head || root).appendChild(st);
                  }
                };
                applyYtDark();
                if (document.readyState === 'loading') {
                  document.addEventListener('DOMContentLoaded', applyYtDark, { once: true });
                }
                setTimeout(applyYtDark, 300);
                setTimeout(applyYtDark, 1000);
              } else {
                const applyNativeFirstDark = () => {
                  const root = document.documentElement;
                  if (!root) return;

                  // Step 1: Invite the website to render its OWN native dark theme first!
                  const metaScheme = document.querySelector('meta[name="color-scheme"]');
                  const metaContent = (metaScheme && metaScheme.getAttribute('content') || '').toLowerCase();
                  const rootScheme = (getComputedStyle(root).colorScheme || '').toLowerCase();
                  if (metaContent.includes('dark') || rootScheme.includes('dark')) {
                    root.style.colorScheme = 'dark';
                  }

                  const parseRgb = (c) => {
                    if (!c || c === 'transparent' || c === 'rgba(0, 0, 0, 0)') return null;
                    const m = c.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/);
                    if (!m) return null;
                    if (m[4] !== undefined && parseFloat(m[4]) < 0.15) return null;
                    return [parseInt(m[1], 10), parseInt(m[2], 10), parseInt(m[3], 10)];
                  };
                  const lum = (rgb) => 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2];

                  // Temporarily remove fallback attribute to measure the website's TRUE native background
                  const hadFallback = root.getAttribute('data-bg-dark') === '1';
                  if (hadFallback) root.removeAttribute('data-bg-dark');

                  const bodyBg = document.body ? parseRgb(getComputedStyle(document.body).backgroundColor) : null;
                  const htmlBg = parseRgb(getComputedStyle(root).backgroundColor);
                  const mainEl = document.querySelector('main, #app, #root, [role="main"]');
                  const mainBg = mainEl ? parseRgb(getComputedStyle(mainEl).backgroundColor) : null;
                  const detected = mainBg || bodyBg || htmlBg;

                  // Check if website already applied its own native dark mode
                  const hasNativeDarkAttr =
                    root.classList.contains('dark') ||
                    root.classList.contains('theme-dark') ||
                    root.getAttribute('data-theme') === 'dark' ||
                    root.getAttribute('data-color-mode') === 'dark' ||
                    root.getAttribute('data-bs-theme') === 'dark' ||
                    (document.body && (document.body.classList.contains('dark') || document.body.classList.contains('dark-theme')));

                  const isAlreadyDark = (detected && lum(detected) < 92) || (hasNativeDarkAttr && (!detected || lum(detected) < 120));

                  if (isAlreadyDark) {
                    // Website is using its own native dark mode — keep it crisp and DO NOT apply force-dark filter!
                    const existing = document.getElementById('bg-force-dark-style');
                    if (existing) existing.remove();
                    root.removeAttribute('data-bg-dark');
                    return;
                  }

                  // Step 2: Website has NO active native dark theme (bright canvas) -> apply gentle Force Dark fallback
                  let style = document.getElementById('bg-force-dark-style');
                  if (!style) {
                    style = document.createElement('style');
                    style.id = 'bg-force-dark-style';
                    style.type = 'text/css';
                    style.textContent = [
                      'html[data-bg-dark="1"] { color-scheme: dark !important; background-color: #0e0f12 !important; filter: invert(0.92) hue-rotate(180deg) contrast(0.96) !important; }',
                      'html[data-bg-dark="1"] img, html[data-bg-dark="1"] video, html[data-bg-dark="1"] picture, html[data-bg-dark="1"] canvas, html[data-bg-dark="1"] iframe, html[data-bg-dark="1"] [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }',
                      'html[data-bg-dark="1"] img[src$=".svg"] { filter: invert(0) !important; }'
                    ].join('\n');
                    (document.head || root).appendChild(style);
                  }
                  root.setAttribute('data-bg-dark', '1');
                };
                // Give native dark CSS / JS hydration a moment to take effect first, then evaluate
                if (document.readyState === 'loading') {
                  document.addEventListener('DOMContentLoaded', () => setTimeout(applyNativeFirstDark, 120), { once: true });
                } else {
                  setTimeout(applyNativeFirstDark, 120);
                }
                setTimeout(applyNativeFirstDark, 650);
                setTimeout(applyNativeFirstDark, 1500);
              }
            } catch (_) {}
        """.trimIndent()
    }

    private fun buildCosmeticInjector(escapedCss: String): String = """
        try {
          const injectCosmetic = () => {
            const target = document.head || document.documentElement;
            if (!target) return;
            let style = document.getElementById('bg-cosmetic-style');
            if (!style) {
              style = document.createElement('style');
              style.id = 'bg-cosmetic-style';
              style.type = 'text/css';
              target.appendChild(style);
            }
            if (style.textContent !== `$escapedCss`) {
              style.textContent = `$escapedCss`;
            }
          };
          injectCosmetic();
          if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', injectCosmetic, { once: true });
          }
        } catch (_) {}
    """.trimIndent()

    private const val ANTI_ADBLOCK_AND_POPUP_GUARD = """
        try {
          if (!window.__bgAntiAdblock) {
            window.__bgAntiAdblock = true;
            Object.defineProperty(window, 'canRunAds', { get: () => true, set: () => {}, configurable: true });
            Object.defineProperty(window, 'showAds', { get: () => true, set: () => {}, configurable: true });
            Object.defineProperty(window, 'isAdBlockActive', { get: () => false, set: () => {}, configurable: true });
            Object.defineProperty(window, 'adBlockEnabled', { get: () => false, set: () => {}, configurable: true });
            Object.defineProperty(window, 'adblock', { get: () => false, set: () => {}, configurable: true });
            Object.defineProperty(window, 'adsBlocked', { get: () => false, set: () => {}, configurable: true });
            Object.defineProperty(window, 'hasAdBlock', { get: () => false, set: () => {}, configurable: true });
            const noopDetector = { onDetected: () => noopDetector, onNotDetected: (fn) => { try { if (fn) fn(); } catch(_){} return noopDetector; }, on: () => noopDetector, check: () => false };
            window.fuckAdBlock = window.fuckAdBlock || noopDetector;
            window.blockAdBlock = window.blockAdBlock || noopDetector;
            window.sniffAdBlock = window.sniffAdBlock || noopDetector;
            window.google_ad_status = 1;
            window.adsbygoogle = window.adsbygoogle || { loaded: true, push: function() {} };
            const badPopupRe = /(popads|popcash|propeller|adsterra|clickadu|monetag|exoclick|exdynsrv|hilltopads|admaven|onclick|onclkds|juicyads|trafficjunky|effectivegatecpm|highperformanceformat|profitablecpmrate|adcash|bidgear|adskeeper|plugrush|evadav|notix|propush|galaksion|shope\.ee|s\.shopee|tokopedia\.link|c\.lazada|onelink\.me|adjust\.com|appsflyer\.com|magsrv|realsrv|tsyndicate|twinrdsrv|pemsrv|wpadmngr|rtmark)/i;
            const origOpen = window.open;
            window.open = function(url, name, specs) {
              if (!url || url === 'about:blank' || (typeof url === 'string' && badPopupRe.test(url))) {
                return null;
              }
              if (window.__bgVideoHijackShield !== false && window.__bgLastVideoTapMs && (Date.now() - window.__bgLastVideoTapMs < 1500)) {
                return null;
              }
              return origOpen ? origOpen.apply(window, arguments) : null;
            };
            if (navigator.sendBeacon) {
              const origBeacon = navigator.sendBeacon.bind(navigator);
              const beaconBlockRe = /(doubleclick|googlesyndication|google-analytics|analytics|pagead|ptracking|log_event|fbevents|taboola|outbrain|mgid|hotjar|clarity\.ms|scorecardresearch|quantserve|mixpanel|amplitude|adsterra|propeller)/i;
              navigator.sendBeacon = function(url, data) {
                if (typeof url === 'string' && beaconBlockRe.test(url)) return true;
                return origBeacon(url, data);
              };
            }
          }
        } catch (_) {}
    """

    /**
     * Video Click-Hijack & Invisible Overlay Shield (Default ON, Toggleable):
     * Eliminates transparent click-catcher overlays placed over <video> players on streaming sites,
     * blocks synthetic `_blank` pop-under anchor clicks & forced external app schemes (intent://,
     * shopee://, market://), while forwarding the user's tap cleanly to the actual video player!
     */
    private const val VIDEO_CLICK_HIJACK_SHIELD_SCRIPT = """
        try {
          if (!window.__bgVideoHijackInstalled) {
            window.__bgVideoHijackInstalled = true;
            window.__bgVideoHijackShield = true;
            window.__bgLastVideoTapMs = 0;

            const badSchemeRe = /^(intent:|market:|shopee:|shopeeid:|lazada:|tokopedia:|tiktok:|snssdk|bukalapak:|blibli:|kwai:|snackvideo:)/i;
            const badRedirectRe = /(shope\.ee|s\.shopee|shp\.ee|c\.lazada|tokopedia\.link|play\.google\.com\/store\/apps|onelink\.me|popads|popcash|propeller|adsterra|clickadu|monetag|exoclick|hilltopads|admaven|onclick|onclkds|juicyads|trafficjunky|effectivegatecpm|highperformanceformat|profitablecpmrate|magsrv|realsrv|tsyndicate|twinrdsrv|bidgear|adskeeper|plugrush|evadav|galaksion|acscdn)/i;

            // Block synthetic a.click() pop-unders spawned by hijack scripts right after tapping video
            const origAnchorClick = HTMLAnchorElement.prototype.click;
            HTMLAnchorElement.prototype.click = function() {
              try {
                if (window.__bgVideoHijackShield) {
                  const href = String(this.href || this.getAttribute('href') || '');
                  const target = String(this.target || '').toLowerCase();
                  const recentVideoTap = window.__bgLastVideoTapMs && (Date.now() - window.__bgLastVideoTapMs < 1500);
                  if (badSchemeRe.test(href) || badRedirectRe.test(href)) return;
                  if (recentVideoTap && (target === '_blank' || !href.includes(location.hostname))) return;
                }
              } catch (_) {}
              return origAnchorClick.apply(this, arguments);
            };

            const rectsOverlap = (a, b) => {
              return !(a.right < b.left || a.left > b.right || a.bottom < b.top || a.top > b.bottom);
            };

            const trustedVideoHostRe = /(^|\.)(youtube\.com|youtu\.be|vimeo\.com|twitch\.tv|netflix\.com|disneyplus\.com|primevideo\.com|tiktok\.com|instagram\.com|facebook\.com|fb\.watch|x\.com|twitter\.com|bilibili\.com|bilibili\.tv|vidio\.com)$/i;

            const isTransparentOverlay = (el, videoRects) => {
              if (!el || el === document.body || el === document.documentElement) return false;
              const tag = (el.tagName || '').toUpperCase();
              if (tag === 'VIDEO' || tag === 'BUTTON' || tag === 'INPUT' || tag === 'SOURCE' || tag === 'IMG' || tag === 'PICTURE') return false;
              if (el.querySelector && el.querySelector('video, img, picture, canvas')) return false;
              if (el.closest && el.closest('.ytp-chrome-bottom, .ytp-chrome-top, .player-controls-content, .vjs-control-bar, .plyr__controls, .jw-controls')) return false;
              const st = getComputedStyle(el);
              if (st.pointerEvents === 'none' || st.display === 'none' || st.visibility === 'hidden') return false;
              const pos = st.position;
              if (pos !== 'fixed' && pos !== 'absolute') return false;
              const rect = el.getBoundingClientRect();
              if (rect.width < 120 || rect.height < 90) return false;

              const coversVideo = videoRects.some(vr => {
                if (!rectsOverlap(rect, vr)) return false;
                const ow = Math.min(rect.right, vr.right) - Math.max(rect.left, vr.left);
                const oh = Math.min(rect.bottom, vr.bottom) - Math.max(rect.top, vr.top);
                return (ow * oh) >= (vr.width * vr.height * 0.45);
              });
              if (!coversVideo) return false;

              const txt = (el.innerText || '').trim();
              const hasControls = !!el.querySelector('button, input, [role="slider"], [class*="control"], [class*="play"], [class*="seek"], [class*="progress"]');
              if (hasControls) return false;

              const opacity = parseFloat(st.opacity || '1');
              const bg = (st.backgroundColor || '').toLowerCase();
              const isInvisible = opacity <= 0.12 || bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)';
              const href = el.getAttribute && (el.getAttribute('href') || '');
              const isExternalLink = tag === 'A' && href && (badSchemeRe.test(href) || badRedirectRe.test(href) || (href.startsWith('http') && !href.includes(location.hostname)));

              if (isExternalLink) return true;
              if (isInvisible && txt.length === 0 && (tag === 'A' || tag === 'DIV' || tag === 'SPAN' || tag === 'SECTION')) {
                const z = parseInt(st.zIndex, 10);
                if (!isNaN(z) && z >= 10) return true;
                if (el.getAttribute('onclick') || tag === 'A') return true;
              }
              return false;
            };

            const stripVideoOverlays = () => {
              if (!window.__bgVideoHijackShield) return;
              if (trustedVideoHostRe.test(location.hostname)) return;
              const videos = Array.from(document.querySelectorAll('video, iframe[src*="player"], iframe[src*="embed"], .jwplayer, .video-js, .plyr, .dplayer'));
              if (videos.length === 0) return;
              const videoRects = videos.map(v => v.getBoundingClientRect()).filter(r => r.width >= 150 && r.height >= 100);
              if (videoRects.length === 0) return;

              // Narrow candidate selector avoids forcing synchronous layout reflow across every div/span/section in the DOM
              const candidates = document.querySelectorAll('a[target="_blank"], a[onclick], div[onclick], [style*="z-index"], [style*="position:fixed"], [style*="position: fixed"], [style*="position:absolute"], [style*="position: absolute"]');
              const limit = Math.min(candidates.length, 50);
              for (let i = 0; i < limit; i++) {
                try {
                  const el = candidates[i];
                  if (isTransparentOverlay(el, videoRects)) {
                    el.style.setProperty('pointer-events', 'none', 'important');
                    el.style.setProperty('display', 'none', 'important');
                  }
                } catch (_) {}
              }
            };

            // Capture-phase click guard: if user taps near/on a <video>, strip any hijack overlay and stop bubbling to popunder scripts
            const guardTap = (e) => {
              if (!window.__bgVideoHijackShield) return;
              const target = e.target;
              if (!target || !target.closest) return;

              const anchor = target.closest('a[href]');
              if (anchor) {
                const href = String(anchor.href || anchor.getAttribute('href') || '');
                if (badSchemeRe.test(href) || badRedirectRe.test(href)) {
                  e.preventDefault();
                  e.stopImmediatePropagation();
                  anchor.style.setProperty('pointer-events', 'none', 'important');
                  return;
                }
              }

              const inVideo = target.tagName === 'VIDEO' ||
                !!target.closest('video, .jwplayer, .video-js, .plyr, .dplayer, .artplayer-app, [class*="video-player"], [class*="html5-video-player"]');
              if (inVideo) {
                window.__bgLastVideoTapMs = Date.now();
                stripVideoOverlays();
              }
            };

            document.addEventListener('pointerdown', guardTap, true);
            document.addEventListener('touchstart', guardTap, true);
            document.addEventListener('click', guardTap, true);

            if (document.readyState === 'loading') {
              document.addEventListener('DOMContentLoaded', stripVideoOverlays, { once: true });
            } else {
              stripVideoOverlays();
            }
          }
        } catch (_) {}
    """

    /**
     * Strips adPlacements / playerAds / adSlots / promoted feed renderers directly out of
     * YouTube initial page globals, JSON.parse, fetch, and XHR responses before the player initializes.
     */
    private const val YOUTUBE_JSON_PRUNER = """
        try {
          if (location.hostname.includes('youtube.com') && !window.__bgYtPruner) {
            window.__bgYtPruner = true;
            const pruneObj = (obj) => {
              if (!obj || typeof obj !== 'object') return obj;
              if (obj.adPlacements) obj.adPlacements = [];
              if (obj.playerAds) obj.playerAds = [];
              if (obj.adSlots) obj.adSlots = [];
              if (obj.adBreakHeartbeatParams) delete obj.adBreakHeartbeatParams;
              if (obj.adBreakParams) delete obj.adBreakParams;
              if (obj.playbackTracking) {
                delete obj.playbackTracking.ptrackingUrl;
                delete obj.playbackTracking.atrUrl;
              }
              if (obj.playerResponse && typeof obj.playerResponse === 'object') {
                pruneObj(obj.playerResponse);
              }
              return obj;
            };
            const trapGlobal = (prop) => {
              try {
                let val = window[prop];
                if (val && typeof val === 'object') pruneObj(val);
                Object.defineProperty(window, prop, {
                  configurable: true,
                  get: () => val,
                  set: (v) => { val = (v && typeof v === 'object') ? pruneObj(v) : v; }
                });
              } catch (_) {}
            };
            trapGlobal('ytInitialPlayerResponse');
            trapGlobal('ytInitialData');

            // Zero-overhead guarded JSON.parse: only inspects large strings containing ad markers
            const origJsonParse = JSON.parse;
            if (origJsonParse) {
              JSON.parse = function(text, reviver) {
                const parsed = origJsonParse.apply(this, arguments);
                if (typeof text === 'string' && text.length > 1500 && parsed && typeof parsed === 'object') {
                  if (text.indexOf('"adPlacements"') !== -1 || text.indexOf('"playerAds"') !== -1 || text.indexOf('"adSlots"') !== -1) {
                    pruneObj(parsed);
                    if (parsed.streamingData) window.__bgLastYtPlayerResponse = parsed;
                  }
                }
                return parsed;
              };
            }

            const ytAdUrlRe = /(\/pagead\/|\/ptracking|\/pcs\/activeview|\/api\/stats\/ads|\/get_midroll_|youtubei\/v1\/log_event|youtubei\/v1\/ad_|adformat=)/i;
            const origFetch = window.fetch;
            if (origFetch) {
              window.fetch = async function() {
                const url = typeof arguments[0] === 'string' ? arguments[0] : (arguments[0] && arguments[0].url) || '';
                if (ytAdUrlRe.test(url)) {
                  return new Response('', { status: 204 });
                }
                const resp = await origFetch.apply(this, arguments);
                const ct = (resp && resp.headers && resp.headers.get('content-type') || '').toLowerCase();
                // ONLY prune /youtubei/v1/player (small payload) — NEVER clone & re-stringify 1-2MB /browse or /next feeds!
                if (ct.includes('json') && url.includes('/youtubei/v1/player')) {
                  try {
                    const clone = resp.clone();
                    const data = await clone.json();
                    pruneObj(data);
                    if (data && data.streamingData) {
                      window.__bgLastYtPlayerResponse = data;
                    }
                    return new Response(JSON.stringify(data), {
                      status: resp.status,
                      statusText: resp.statusText,
                      headers: resp.headers
                    });
                  } catch (_) {}
                }
                return resp;
              };
            }

            const origXhrOpen = XMLHttpRequest.prototype.open;
            XMLHttpRequest.prototype.open = function(method, url) {
              this.__bgUrl = typeof url === 'string' ? url : '';
              this.__bgIsYtPlayer = this.__bgUrl.indexOf('/youtubei/v1/player') !== -1;
              return origXhrOpen.apply(this, arguments);
            };
            const origXhrSend = XMLHttpRequest.prototype.send;
            const respTextDesc = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'responseText');
            const respDesc = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'response');
            XMLHttpRequest.prototype.send = function() {
              if (this.__bgUrl && ytAdUrlRe.test(this.__bgUrl)) {
                try { this.abort(); } catch (_) {}
                return;
              }
              if (this.__bgIsYtPlayer && respTextDesc && respTextDesc.get) {
                let cachedPrunedText = null;
                const xhr = this;
                const getPruned = () => {
                  if (cachedPrunedText !== null) return cachedPrunedText;
                  const raw = respTextDesc.get.call(xhr);
                  if (typeof raw === 'string' && raw.length > 500 &&
                      (raw.indexOf('"adPlacements"') !== -1 || raw.indexOf('"playerAds"') !== -1 || raw.indexOf('"adSlots"') !== -1)) {
                    try {
                      const obj = origJsonParse(raw);
                      pruneObj(obj);
                      if (obj && obj.streamingData) window.__bgLastYtPlayerResponse = obj;
                      cachedPrunedText = JSON.stringify(obj);
                      return cachedPrunedText;
                    } catch (_) {}
                  }
                  cachedPrunedText = raw;
                  return raw;
                };
                try {
                  Object.defineProperty(xhr, 'responseText', { configurable: true, get: getPruned });
                  if (respDesc && respDesc.get) {
                    Object.defineProperty(xhr, 'response', {
                      configurable: true,
                      get: () => {
                        if (!xhr.responseType || xhr.responseType === 'text') return getPruned();
                        const val = respDesc.get.call(xhr);
                        if (xhr.responseType === 'json' && val && typeof val === 'object') return pruneObj(val);
                        return val;
                      }
                    });
                  }
                } catch (_) {}
              }
              return origXhrSend.apply(this, arguments);
            };
          }
        } catch (_) {}
    """

    private const val DOM_AD_SWEEPER_SCRIPT = """
        try {
          const trustedNoSweepRe = /(^|\.)(youtube\.com|youtu\.be|google\.com|github\.com|wikipedia\.org|reddit\.com|x\.com|twitter\.com|instagram\.com|tiktok\.com|netflix\.com|spotify\.com|discord\.com)$/i;
          if (!window.__bgDomSweeper && !trustedNoSweepRe.test(location.hostname || '')) {
            window.__bgDomSweeper = true;
            const adSrcRe = /(doubleclick|googlesyndication|adnxs|taboola|outbrain|mgid|adsterra|propeller|exoclick|exdynsrv|popads|popcash|a-ads|hilltopads|clickadu|monetag|dable\.io|innity|adbro\.me|revcontent|adskeeper|bidgear|criteo|pubmatic|rubiconproject|openx)/i;
            const sweepAds = () => {
              if (window.__bgAppInBackground) return;
              document.querySelectorAll('iframe, ins.adsbygoogle, amp-ad, amp-sticky-ad, [id^="div-gpt-ad"], [data-google-query-id], [data-ad-slot], .sticky-ad, .sticky-ads, .floating-ad, .floating-ads, .iklan-sticky, .iklan-floating').forEach(el => {
                const src = (el.getAttribute('src') || el.getAttribute('data-src') || '').toLowerCase();
                const id = (el.id || '').toLowerCase();
                if (el.tagName !== 'IFRAME' || adSrcRe.test(src) || id.startsWith('google_ads') || id.startsWith('aswift_')) {
                  el.remove();
                }
              });
              // Remove invisible full-screen click-hijack popunder overlays & adblock scroll locks (capped to 20 direct body children)
              const bodyKids = document.querySelectorAll('body > div, body > a, body > section');
              const kidLimit = Math.min(bodyKids.length, 20);
              for (let i = 0; i < kidLimit; i++) {
                try {
                  const el = bodyKids[i];
                  const st = getComputedStyle(el);
                  const z = parseInt(st.zIndex, 10);
                  if (st.position === 'fixed' && z > 9999) {
                    const rect = el.getBoundingClientRect();
                    const coversScreen = rect.width >= window.innerWidth * 0.82 && rect.height >= window.innerHeight * 0.82;
                    const txt = (el.textContent || '').trim();
                    if (coversScreen && txt.length === 0 && !el.querySelector('video, input, button, form')) {
                      el.remove();
                    } else if (coversScreen && /(disable adblock|turn off adblock|matikan adblock|nonaktifkan adblock|adblocker detected)/i.test(txt)) {
                      el.remove();
                      document.documentElement.style.setProperty('overflow', 'auto', 'important');
                      if (document.body) document.body.style.setProperty('overflow', 'auto', 'important');
                    }
                  }
                } catch (_) {}
              }
            };
            sweepAds();
            const startObserver = () => {
              if (!document.body) return;
              let scheduled = false;
              const obs = new MutationObserver((mutations) => {
                if (scheduled || window.__bgAppInBackground) return;
                let added = false;
                for (let i = 0; i < mutations.length; i++) {
                  if (mutations[i].addedNodes && mutations[i].addedNodes.length > 0) { added = true; break; }
                }
                if (!added) return;
                scheduled = true;
                setTimeout(() => { scheduled = false; sweepAds(); }, 1800);
              });
              obs.observe(document.body, { childList: true, subtree: true });
            };
            if (document.body) startObserver();
            else document.addEventListener('DOMContentLoaded', startObserver, { once: true });
          }
        } catch (_) {}
    """

    private const val ANTI_FINGERPRINT_SCRIPT = """
        try {
          if (!window.__bgAntiFp) {
            window.__bgAntiFp = true;
            if (!navigator.globalPrivacyControl) {
              Object.defineProperty(navigator, 'globalPrivacyControl', { get: () => true });
            }
            if (navigator.doNotTrack !== '1') {
              Object.defineProperty(navigator, 'doNotTrack', { get: () => '1' });
            }
            const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            HTMLCanvasElement.prototype.toDataURL = function() {
              try {
                const ctx = this.getContext('2d');
                if (ctx && this.width > 0 && this.height > 0 && this.width <= 300 && this.height <= 150) {
                  const img = ctx.getImageData(0, 0, 1, 1);
                  img.data[3] = img.data[3] ^ 1;
                  ctx.putImageData(img, 0, 0);
                }
              } catch (_) {}
              return origToDataURL.apply(this, arguments);
            };
          }
        } catch (_) {}
    """

    private const val YOUTUBE_AD_SKIP_SCRIPT = """
        try {
          if (location.hostname.includes('youtube.com') && !window.__bgYtSkip) {
            window.__bgYtSkip = true;
            let wasAd = false;
            let observedPlayer = null;
            const playerObs = new MutationObserver(() => {
              if (!window.__bgAppInBackground) skipYtAds();
            });
            const skipYtAds = () => {
              // Stay completely idle while playing in background so Chromium audio pipeline gets 100% CPU without stutters
              if (window.__bgAppInBackground) return;
              const player = document.querySelector('.html5-video-player');
              if (player && player !== observedPlayer) {
                observedPlayer = player;
                try {
                  playerObs.disconnect();
                  playerObs.observe(player, { attributes: true, attributeFilter: ['class'] });
                } catch (_) {}
              }
              const video = document.querySelector('video.html5-main-video, video');
              const adShowing = !!(player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting')));
              if (adShowing && video) {
                wasAd = true;
                if (isFinite(video.duration) && video.duration > 0) {
                  video.currentTime = video.duration;
                }
                video.muted = true;
                video.playbackRate = 16;
              } else if (wasAd && video) {
                wasAd = false;
                if (video.playbackRate > 4) video.playbackRate = 1;
                if (video.muted) video.muted = false;
              }
              if (adShowing) {
                document.querySelectorAll('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, .ytp-ad-skip-button-slot button, button[aria-label*="Skip"], .ytp-ad-overlay-close-button')
                  .forEach(btn => btn.click());
              }
              // Use textContent (zero layout reflow) instead of innerText
              document.querySelectorAll('ytd-enforcement-message-view-model, tp-yt-paper-dialog').forEach(dlg => {
                const txt = (dlg.textContent || '').toLowerCase();
                if (txt.includes('ad blocker') || txt.includes('pemblokir iklan')) {
                  dlg.remove();
                  if (video && video.paused) video.play().catch(() => {});
                }
              });
              document.querySelectorAll('ytm-promoted-sparkles-web-renderer, ytm-promoted-video-renderer, ytd-ad-slot-renderer, ad-slot-renderer, .ytp-ad-overlay-container, ytm-companion-slot, ytd-banner-promo-renderer, ytm-statement-banner-renderer, ytm-mealbar-promo-renderer')
                .forEach(el => { if (el.style.display !== 'none') el.style.display = 'none'; });
            };
            skipYtAds();
            setInterval(skipYtAds, 2000);
          }
        } catch (_) {}
    """

    /**
     * Enables seamless YouTube & HTML5 media playback in the background (screen off or switched app)
     * and reliably drives the Android MediaStyle Notification controls via RacikodeMediaBridge:
     * - Spoofs Page Visibility API so YouTube never auto-pauses on tab/app hide
     * - Hooks HTMLMediaElement.prototype.play/pause AND capture-phase playing/pause events
     * - Tracks SPA video title updates cleanly
     */
    const val BACKGROUND_MEDIA_SCRIPT = """
        try {
          if (!window.__bgMediaAlive) {
            window.__bgMediaAlive = true;

            const spoofProp = (obj, prop, val) => {
              try {
                Object.defineProperty(obj, prop, { get: () => val, configurable: true });
              } catch (_) {}
            };
            spoofProp(document, 'hidden', false);
            spoofProp(document, 'webkitHidden', false);
            spoofProp(document, 'visibilityState', 'visible');
            spoofProp(document, 'webkitVisibilityState', 'visible');

            const blockedEvents = new Set(['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze']);
            const origDocAdd = Document.prototype.addEventListener;
            Document.prototype.addEventListener = function(type, listener, options) {
              if (typeof type === 'string' && blockedEvents.has(type.toLowerCase())) return;
              return origDocAdd.call(this, type, listener, options);
            };
            const origWinAdd = Window.prototype.addEventListener;
            Window.prototype.addEventListener = function(type, listener, options) {
              if (typeof type === 'string' && blockedEvents.has(type.toLowerCase())) return;
              return origWinAdd.call(this, type, listener, options);
            };

            let lastSentKey = '';
            const resolveMeta = () => {
              const ms = navigator.mediaSession && navigator.mediaSession.metadata;
              const rawTitle = (ms && ms.title) || document.title || location.hostname;
              const cleanTitle = String(rawTitle).replace(/\s*-\s*YouTube$/i, '').trim() || location.hostname;
              const artist = (ms && ms.artist) || location.hostname.replace(/^www\./, '').replace(/^m\./, '');
              return { title: cleanTitle, artist: String(artist) };
            };

            const getPrimaryMedia = () => {
              const els = Array.from(document.querySelectorAll('video, audio'));
              return els.find(m => !m.paused && !m.ended)
                || els.find(m => isFinite(m.duration) && m.duration > 0)
                || els[0]
                || null;
            };

            // Event-driven updates ONLY (no 2s IPC spam — Android MediaSession advances seekbar natively at 1.0x!)
            const notifyMediaState = (isPlaying, force) => {
              try {
                if (!window.RacikodeMediaBridge) return;
                if (!isPlaying && window.__bgNativeAudioHandoff) return;
                const meta = resolveMeta();
                const media = getPrimaryMedia();
                const posMs = (media && isFinite(media.currentTime) && media.currentTime >= 0)
                  ? Math.floor(media.currentTime * 1000) : 0;
                const durMs = (media && isFinite(media.duration) && media.duration > 0)
                  ? Math.floor(media.duration * 1000) : 0;
                const key = (isPlaying ? '1|' : '0|') + meta.title + '|' + meta.artist + '|' + durMs;
                if (!force && key === lastSentKey) return;
                lastSentKey = key;
                window.RacikodeMediaBridge.onMediaStateChanged(!!isPlaying, meta.title, meta.artist, posMs, durMs);
              } catch (_) {}
            };

            window.__bgResetMediaKey = () => { lastSentKey = ''; };

            const anyActiveMedia = () => {
              const els = document.querySelectorAll('video, audio');
              for (let i = 0; i < els.length; i++) {
                const m = els[i];
                // Do NOT require readyState >= 2: brief network buffering dips readyState to 1 while still playing!
                if (!m.paused && !m.ended) return true;
              }
              return false;
            };

            // Capture-phase listeners observe real HTML5 playback cleanly without fighting the player
            origDocAdd.call(document, 'play', (e) => {
              if (e && e.target && (e.target.tagName === 'VIDEO' || e.target.tagName === 'AUDIO')) {
                window.__bgUserPaused = false;
                notifyMediaState(true, false);
              }
            }, true);
            origDocAdd.call(document, 'playing', (e) => {
              if (e && e.target && (e.target.tagName === 'VIDEO' || e.target.tagName === 'AUDIO')) {
                window.__bgUserPaused = false;
                notifyMediaState(true, false);
              }
            }, true);
            origDocAdd.call(document, 'loadedmetadata', (e) => {
              if (e && e.target && (e.target.tagName === 'VIDEO' || e.target.tagName === 'AUDIO')) {
                if (anyActiveMedia()) notifyMediaState(true, false);
              }
            }, true);
            origDocAdd.call(document, 'durationchange', (e) => {
              if (e && e.target && (e.target.tagName === 'VIDEO' || e.target.tagName === 'AUDIO')) {
                if (anyActiveMedia()) notifyMediaState(true, false);
              }
            }, true);
            origDocAdd.call(document, 'seeked', (e) => {
              if (e && e.target && (e.target.tagName === 'VIDEO' || e.target.tagName === 'AUDIO')) {
                notifyMediaState(anyActiveMedia(), true);
              }
            }, true);
            origDocAdd.call(document, 'pause', (e) => {
              if (e && e.target && (e.target.tagName === 'VIDEO' || e.target.tagName === 'AUDIO')) {
                if (window.__bgNativeAudioHandoff) return;
                setTimeout(() => {
                  if (window.__bgNativeAudioHandoff) return;
                  notifyMediaState(anyActiveMedia(), false);
                }, 350);
              }
            }, true);
            origDocAdd.call(document, 'ended', () => {
              if (window.__bgNativeAudioHandoff) return;
              setTimeout(() => notifyMediaState(anyActiveMedia(), false), 200);
            }, true);

            // Gentle watchdog (every 15s, YouTube only) to auto-dismiss "Continue watching?" idle dialogs
            if (location.hostname.includes('youtube.com')) {
              setInterval(() => {
                if (window.__bgNativeAudioHandoff) return;
                document.querySelectorAll('yt-confirm-dialog-renderer #confirm-button, ytm-confirm-dialog-renderer button, tp-yt-paper-dialog #confirm-button').forEach(btn => {
                  const txt = (btn.textContent || '').toLowerCase();
                  if (txt.includes('yes') || txt.includes('continue') || txt.includes('ya') || txt.includes('lanjut')) {
                    btn.click();
                  }
                });
              }, 15000);
            }
          }
        } catch (_) {}
    """

    fun buildMediaSeekJs(deltaSeconds: Int): String = """
        (function() {
          const media = Array.from(document.querySelectorAll('video, audio'));
          const target = media.find(m => !m.paused && !m.ended) || media.find(m => m.readyState > 0) || media[0];
          if (target && isFinite(target.currentTime)) {
            const next = Math.max(0, target.currentTime + ($deltaSeconds));
            target.currentTime = isFinite(target.duration) ? Math.min(target.duration, next) : next;
          }
        })();
    """.trimIndent()

    fun buildMediaSeekToJs(positionSeconds: Double): String = """
        (function() {
          const media = Array.from(document.querySelectorAll('video, audio'));
          const target = media.find(m => !m.paused && !m.ended) || media.find(m => m.readyState > 0) || media[0];
          if (target) {
            const safe = Math.max(0, $positionSeconds);
            target.currentTime = (isFinite(target.duration) && target.duration > 0) ? Math.min(target.duration, safe) : safe;
          }
        })();
    """.trimIndent()

    const val MEDIA_PLAY_JS = """
        (function() {
          window.__bgUserPaused = false;
          const media = Array.from(document.querySelectorAll('video, audio'));
          const first = media.find(m => m.readyState > 0) || media[0];
          if (first) {
            first.play().catch(() => {});
            return 'playing';
          }
          return 'none';
        })();
    """

    const val MEDIA_ENSURE_PLAYING_JS = """
        (function() {
          try {
            window.__bgNativeAudioHandoff = false;
            if (window.__bgUserPaused) return 'user_paused';
            const media = Array.from(document.querySelectorAll('video, audio'));
            const target = media.find(m => !m.paused && !m.ended) || media.find(m => m.readyState > 0) || media[0];
            if (target && target.paused && !target.ended) {
              target.play().catch(() => {});
              return 'resumed';
            }
          } catch (_) {}
          return 'ok';
        })();
    """

    const val MEDIA_PLAY_PAUSE_TOGGLE_JS = """
        (function() {
          const media = Array.from(document.querySelectorAll('video, audio'));
          const playing = media.find(m => !m.paused && !m.ended);
          if (playing) {
            window.__bgUserPaused = true;
            playing.pause();
            return 'paused';
          }
          window.__bgUserPaused = false;
          const first = media.find(m => m.readyState > 0) || media[0];
          if (first) {
            first.play().catch(() => {});
            return 'playing';
          }
          return 'none';
        })();
    """

    const val MEDIA_PAUSE_ALL_JS = """
        (function() {
          window.__bgUserPaused = true;
          document.querySelectorAll('video, audio').forEach(m => { try { m.pause(); } catch(_){} });
        })();
    """

    /**
     * Gentle recovery when returning to a paused YouTube video after being backgrounded:
     * Only activates if the player actually entered an error state (expired stream or MediaCodec error),
     * preserving the exact playback position and never disturbing a healthy paused player.
     */
    const val YOUTUBE_FOREGROUND_RECOVERY_JS = """
        (function() {
          try {
            if (!location.hostname.includes('youtube.com')) return;
            const video = document.querySelector('video.html5-main-video, video');
            const errOverlay = document.querySelector(
              '.ytp-error, ytm-player-error-message-renderer, .player-error-message-container, [class*="error-screen"]'
            );
            const hasOverlayErr = !!(errOverlay && errOverlay.offsetParent !== null && (errOverlay.innerText || '').trim().length > 0);
            const hasVideoErr = !!(video && (video.error || (video.networkState === 3 && video.readyState === 0)));
            if (!hasOverlayErr && !hasVideoErr) return;

            const savedSec = (video && isFinite(video.currentTime) && video.currentTime > 1)
              ? Math.floor(video.currentTime) : 0;
            const retryBtn = document.querySelector(
              'button[aria-label*="Retry"], button[aria-label*="Coba lagi"], .ytp-error-content button'
            );
            if (retryBtn) {
              retryBtn.click();
              return;
            }
            const u = new URL(location.href);
            if (u.pathname.startsWith('/watch') || u.pathname.startsWith('/shorts/')) {
              if (savedSec > 0) u.searchParams.set('t', savedSec + 's');
              location.replace(u.toString());
            }
          } catch (_) {}
        })();
    """

    const val VIDEO_ENTER_FULLSCREEN_JS = """
        (function() {
          try {
            if (document.fullscreenElement || document.webkitFullscreenElement) return;
            const ytBtn = document.querySelector('button.fullscreen-icon, .ytp-fullscreen-button, button[aria-label*="Full screen"], button[aria-label*="Layar penuh"]');
            if (ytBtn) { ytBtn.click(); return; }
            const videos = Array.from(document.querySelectorAll('video'));
            const target = videos.find(v => !v.paused && !v.ended) || videos[0];
            if (target) {
              if (target.requestFullscreen) target.requestFullscreen().catch(() => {});
              else if (target.webkitRequestFullscreen) target.webkitRequestFullscreen();
              else if (target.webkitEnterFullscreen) target.webkitEnterFullscreen();
            }
          } catch (_) {}
        })();
    """

    const val VIDEO_EXIT_FULLSCREEN_JS = """
        (function() {
          try {
            if (document.fullscreenElement && document.exitFullscreen) {
              document.exitFullscreen().catch(() => {});
            } else if (document.webkitFullscreenElement && document.webkitExitFullscreen) {
              document.webkitExitFullscreen();
            }
          } catch (_) {}
        })();
    """

    const val DNS_PREFETCH_SCRIPT = """
        try {
          if (!window.__bgDnsPrefetchDone) {
            window.__bgDnsPrefetchDone = true;
            const runPrefetch = () => {
              const head = document.head;
              if (!head) return;
              const seen = new Set([location.hostname]);
              const anchors = document.querySelectorAll('a[href^="https://"]');
              let added = 0;
              for (let i = 0; i < anchors.length && added < 8; i++) {
                try {
                  const u = new URL(anchors[i].href);
                  if (!seen.has(u.hostname)) {
                    seen.add(u.hostname);
                    const l = document.createElement('link');
                    l.rel = 'dns-prefetch';
                    l.href = '//' + u.hostname;
                    head.appendChild(l);
                    added++;
                  }
                } catch (_) {}
              }
            };
            if (window.requestIdleCallback) requestIdleCallback(runPrefetch, { timeout: 1500 });
            else setTimeout(runPrefetch, 900);
          }
        } catch (_) {}
    """

    const val VIDEO_SNIFFER_PASSIVE_SCRIPT = """
        try {
          if (!window.__bgVideoSnifferInstalled) {
            window.__bgVideoSnifferInstalled = true;
            const reported = new Set();
            const vidUrlRe = /(\.mp4|\.m4v|\.webm|\.mkv|\.mov|\.m3u8|\.mpd|videoplayback|mime=video|mime%3dvideo|video\.twimg\.com|v\.redd\.it)/i;

            const emitItems = (items, forceEmpty) => {
              try {
                if (!window.RacikodeVideoBridge) return;
                if (!forceEmpty && (!items || items.length === 0)) return;
                window.RacikodeVideoBridge.onVideosFound(
                  location.href || '',
                  document.title || '',
                  JSON.stringify(items || [])
                );
              } catch (_) {}
            };

            const collectVideoElements = (forceRescan) => {
              const found = [];
              const pushItem = (item) => {
                if (!item || !item.url) return;
                const u = String(item.url).trim();
                if (!u || u.startsWith('blob:') || u.startsWith('data:') || u.startsWith('javascript:')) return;
                const key = u + '|' + (item.height || 0) + '|' + (item.durationSec || 0);
                if (!forceRescan && reported.has(key)) return;
                reported.add(key);
                found.push(item);
              };

              const pageTitle = (document.title || '').trim();
              const videos = document.querySelectorAll('video');
              for (let i = 0; i < videos.length; i++) {
                const v = videos[i];
                const poster = v.poster || v.getAttribute('data-poster') || '';
                const width = v.videoWidth || parseInt(v.getAttribute('width') || '0', 10) || 0;
                const height = v.videoHeight || parseInt(v.getAttribute('height') || '0', 10) || 0;
                const dur = (isFinite(v.duration) && v.duration > 0) ? Math.floor(v.duration) : 0;
                const vTitle = v.getAttribute('title') || v.getAttribute('aria-label') || pageTitle;

                const directUrls = [
                  v.currentSrc,
                  v.src,
                  v.getAttribute('src'),
                  v.getAttribute('data-src'),
                  v.getAttribute('data-video-url'),
                  v.getAttribute('data-mp4'),
                  v.getAttribute('data-hls')
                ];
                for (let j = 0; j < directUrls.length; j++) {
                  const u = directUrls[j];
                  if (u && typeof u === 'string' && !u.startsWith('blob:')) {
                    pushItem({
                      url: u,
                      title: vTitle,
                      mimeType: '',
                      width: width,
                      height: height,
                      durationSec: dur,
                      poster: poster,
                      quality: v.getAttribute('data-quality') || '',
                      source: 'dom'
                    });
                  }
                }

                const sources = v.querySelectorAll('source');
                for (let s = 0; s < sources.length; s++) {
                  const srcEl = sources[s];
                  const su = srcEl.src || srcEl.getAttribute('src') || srcEl.getAttribute('data-src') || '';
                  if (su && !su.startsWith('blob:')) {
                    const label = srcEl.getAttribute('label') || srcEl.getAttribute('res') || srcEl.getAttribute('size') || srcEl.getAttribute('data-quality') || '';
                    pushItem({
                      url: su,
                      title: vTitle,
                      mimeType: srcEl.type || srcEl.getAttribute('type') || '',
                      width: width,
                      height: height,
                      durationSec: dur,
                      poster: poster,
                      quality: label,
                      source: 'dom'
                    });
                  }
                }
              }

              // OpenGraph & Twitter Card video meta tags
              const metas = document.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
              for (let m = 0; m < metas.length; m++) {
                const content = metas[m].getAttribute('content') || '';
                if (content && vidUrlRe.test(content)) {
                  pushItem({
                    url: content,
                    title: pageTitle,
                    mimeType: '',
                    width: 0,
                    height: 0,
                    durationSec: 0,
                    poster: '',
                    quality: '',
                    source: 'meta'
                  });
                }
              }

              // JSON-LD VideoObject structured data
              const ldScripts = document.querySelectorAll('script[type="application/ld+json"]');
              for (let k = 0; k < ldScripts.length; k++) {
                try {
                  const txt = ldScripts[k].textContent || '';
                  if (!txt || !txt.includes('contentUrl')) continue;
                  const parsed = JSON.parse(txt);
                  const queue = Array.isArray(parsed) ? parsed.slice() : [parsed];
                  while (queue.length > 0) {
                    const node = queue.shift();
                    if (!node || typeof node !== 'object') continue;
                    if (Array.isArray(node['@graph'])) {
                      for (let g = 0; g < node['@graph'].length; g++) queue.push(node['@graph'][g]);
                    }
                    if (typeof node.contentUrl === 'string' && node.contentUrl.startsWith('http')) {
                      pushItem({
                        url: node.contentUrl,
                        title: (typeof node.name === 'string' && node.name) || pageTitle,
                        mimeType: typeof node.encodingFormat === 'string' ? node.encodingFormat : '',
                        width: parseInt(node.width || '0', 10) || 0,
                        height: parseInt(node.height || '0', 10) || 0,
                        durationSec: 0,
                        poster: typeof node.thumbnailUrl === 'string' ? node.thumbnailUrl : (Array.isArray(node.thumbnailUrl) ? (node.thumbnailUrl[0] || '') : ''),
                        quality: '',
                        source: 'meta'
                      });
                    }
                  }
                } catch (_) {}
              }

              // Direct anchor links to downloadable video files
              const anchors = document.querySelectorAll('a[href]');
              for (let a = 0; a < anchors.length && a < 400; a++) {
                const href = anchors[a].href || '';
                if (href && /\.(mp4|m4v|webm|mkv|mov|m3u8)(\?|#|$)/i.test(href)) {
                  const aTitle = (anchors[a].getAttribute('download') || anchors[a].innerText || '').trim();
                  pushItem({
                    url: href,
                    title: aTitle.length > 2 ? aTitle : pageTitle,
                    mimeType: '',
                    width: 0,
                    height: 0,
                    durationSec: 0,
                    poster: '',
                    quality: '',
                    source: 'link'
                  });
                }
              }

              // Performance Resource Timing captures video/HLS streams already fetched by players
              if (forceRescan && window.performance && performance.getEntriesByType) {
                const entries = performance.getEntriesByType('resource') || [];
                for (let r = 0; r < entries.length; r++) {
                  const name = entries[r] && entries[r].name ? String(entries[r].name) : '';
                  if (name && vidUrlRe.test(name)) {
                    pushItem({
                      url: name,
                      title: pageTitle,
                      mimeType: '',
                      width: 0,
                      height: 0,
                      durationSec: 0,
                      poster: '',
                      quality: '',
                      source: 'network'
                    });
                  }
                }
              }

              // YouTube live player response extraction (intercepted /youtubei/v1/player + movie_player + ytInitialPlayerResponse)
              try {
                const curVidMatch = location.href.match(/(?:[?&]v=|\/shorts\/|\/live\/)([A-Za-z0-9_-]{11})/);
                const curVidId = curVidMatch ? curVidMatch[1] : '';
                const mp = document.getElementById('movie_player');
                const candidates = [
                  window.__bgLastYtPlayerResponse,
                  mp && typeof mp.getPlayerResponse === 'function' ? mp.getPlayerResponse() : null,
                  window.ytInitialPlayerResponse
                ].filter(r => r && r.streamingData);
                const ytResp = (curVidId
                  ? candidates.find(r => r.videoDetails && r.videoDetails.videoId === curVidId)
                  : null) || candidates[0] || null;
                const sd = ytResp && ytResp.streamingData;
                const ytTitle = (ytResp && ytResp.videoDetails && ytResp.videoDetails.title) || pageTitle;
                const ytDur = parseInt((ytResp && ytResp.videoDetails && ytResp.videoDetails.lengthSeconds) || '0', 10) || 0;
                if (sd) {
                  if (typeof sd.hlsManifestUrl === 'string' && sd.hlsManifestUrl.startsWith('http')) {
                    pushItem({
                      url: sd.hlsManifestUrl,
                      title: ytTitle,
                      mimeType: 'application/vnd.apple.mpegurl',
                      width: 0,
                      height: 0,
                      durationSec: ytDur,
                      poster: '',
                      quality: 'HLS',
                      source: 'yt_live'
                    });
                  }
                  if (Array.isArray(sd.formats)) {
                    for (let f = 0; f < sd.formats.length; f++) {
                      const fmt = sd.formats[f];
                      if (fmt && typeof fmt.url === 'string' && fmt.url.startsWith('http')) {
                        pushItem({
                          url: fmt.url,
                          title: ytTitle,
                          mimeType: (fmt.mimeType || 'video/mp4').split(';')[0],
                          width: fmt.width || 0,
                          height: fmt.height || 0,
                          durationSec: ytDur,
                          poster: '',
                          quality: fmt.qualityLabel || '',
                          source: 'yt_live'
                        });
                      }
                    }
                  }
                  if (Array.isArray(sd.adaptiveFormats)) {
                    let bestAudio = '';
                    let bestAudioBr = 0;
                    for (let a = 0; a < sd.adaptiveFormats.length; a++) {
                      const af = sd.adaptiveFormats[a];
                      if (af && typeof af.url === 'string' && af.url.startsWith('http') && String(af.mimeType || '').startsWith('audio/mp4')) {
                        const br = af.bitrate || 0;
                        if (br >= bestAudioBr) { bestAudioBr = br; bestAudio = af.url; }
                      }
                    }
                    if (bestAudio) {
                      for (let v = 0; v < sd.adaptiveFormats.length; v++) {
                        const vf = sd.adaptiveFormats[v];
                        const mt = String((vf && vf.mimeType) || '');
                        if (vf && typeof vf.url === 'string' && vf.url.startsWith('http') && mt.startsWith('video/mp4') && mt.includes('avc1') && (vf.height || 0) >= 360) {
                          pushItem({
                            url: vf.url,
                            audioUrl: bestAudio,
                            title: ytTitle,
                            mimeType: 'video/mp4',
                            width: vf.width || 0,
                            height: vf.height || 0,
                            durationSec: ytDur,
                            poster: '',
                            quality: vf.qualityLabel || '',
                            source: 'yt_live'
                          });
                        }
                      }
                    }
                  }
                }
              } catch (_) {}

              // Universal inline <script> config extractor (JWPlayer, Video.js, Plyr, Clappr, DPlayer, TikTok, IG, anime/movie sites)
              if (forceRescan && !location.hostname.includes('youtube.com')) {
                try {
                  const scripts = document.querySelectorAll('script:not([src])');
                  const inlineVidRe = /https?:\\?\/\\?\/[^"'\s<>\\]+?\.(?:m3u8|mp4|webm|mpd)(?:\\?\/[^"'\s<>]*)?(?:\?[^"'\s<>]*)?/gi;
                  let matchedInline = 0;
                  for (let si = 0; si < scripts.length && matchedInline < 12; si++) {
                    const txt = scripts[si].textContent || '';
                    if (txt.length < 20 || txt.length > 180000) continue;
                    if (!txt.includes('.m3u8') && !txt.includes('.mp4') && !txt.includes('.mpd')) continue;
                    const hits = txt.match(inlineVidRe);
                    if (!hits) continue;
                    for (let hi = 0; hi < hits.length && matchedInline < 12; hi++) {
                      const clean = hits[hi].replace(/\\\//g, '/').replace(/\\u0026/g, '&');
                      if (clean.length > 12 && !clean.includes('ad_') && !clean.includes('vast')) {
                        pushItem({
                          url: clean,
                          title: pageTitle,
                          mimeType: '',
                          width: 0,
                          height: 0,
                          durationSec: 0,
                          poster: '',
                          quality: '',
                          source: 'network'
                        });
                        matchedInline++;
                      }
                    }
                  }
                } catch (_) {}
              }

              // Scan same-origin iframes for embedded <video> players
              try {
                const frames = document.querySelectorAll('iframe');
                for (let fi = 0; fi < frames.length && fi < 8; fi++) {
                  try {
                    const fDoc = frames[fi].contentDocument;
                    if (!fDoc) continue;
                    const fVids = fDoc.querySelectorAll('video, video source');
                    for (let fv = 0; fv < fVids.length; fv++) {
                      const el = fVids[fv];
                      const fu = el.currentSrc || el.src || el.getAttribute('src') || '';
                      if (fu && !fu.startsWith('blob:')) {
                        pushItem({
                          url: new URL(fu, fDoc.URL || location.href).href,
                          title: pageTitle,
                          mimeType: el.type || '',
                          width: el.videoWidth || 0,
                          height: el.videoHeight || 0,
                          durationSec: (isFinite(el.duration) && el.duration > 0) ? Math.floor(el.duration) : 0,
                          poster: el.poster || '',
                          quality: '',
                          source: 'dom'
                        });
                      }
                    }
                  } catch (_) {}
                }
              } catch (_) {}

              return found;
            };

            window.__bgRunVideoDeepScan = (forceRescan) => {
              const items = collectVideoElements(!!forceRescan);
              emitItems(items, !!forceRescan);
              return items.length;
            };
          }
        } catch (_) {}
    """

    /**
     * Self-contained 100% On-Demand Video Deep Scan:
     * Only evaluated when the user taps the Video Grabber button — ZERO CPU/DOM/network overhead
     * during normal browsing or YouTube playback!
     */
    val VIDEO_DEEP_SCAN_JS: String = """
        (function() {
          try {
            $VIDEO_SNIFFER_PASSIVE_SCRIPT
            if (typeof window.__bgRunVideoDeepScan === 'function') {
              return window.__bgRunVideoDeepScan(true);
            }
          } catch (_) {}
          try {
            if (window.RacikodeVideoBridge) {
              window.RacikodeVideoBridge.onVideosFound(location.href || '', document.title || '', '[]');
            }
          } catch (_) {}
          return 0;
        })();
    """.trimIndent()

    /**
     * Captures exact current YouTube video playback state (playing, currentTime, duration, title, artist, url)
     * in <3ms for seamless Native Media3 ExoPlayer background audio handoff.
     */
    const val YOUTUBE_SNAPSHOT_PLAYBACK_JS = """
        (function() {
          try {
            const v = document.querySelector('video.html5-main-video, video');
            const ms = navigator.mediaSession && navigator.mediaSession.metadata;
            const title = ((ms && ms.title) || document.title || 'YouTube').replace(/\s*-\s*YouTube$/i, '').trim();
            const artist = (ms && ms.artist) || 'YouTube';
            const playing = !!(v && !v.paused && !v.ended);
            const posMs = (v && isFinite(v.currentTime) && v.currentTime >= 0) ? Math.floor(v.currentTime * 1000) : 0;
            const durMs = (v && isFinite(v.duration) && v.duration > 0) ? Math.floor(v.duration * 1000) : 0;
            return JSON.stringify({ playing: playing, posMs: posMs, durMs: durMs, title: title, artist: artist, url: location.href || '' });
          } catch (_) {
            return '';
          }
        })();
    """

    fun buildYoutubeSyncResumeJs(positionMs: Long, resumePlay: Boolean): String {
        val sec = (positionMs.coerceAtLeast(0L) / 1000.0)
        return """
            (function() {
              try {
                window.__bgNativeAudioHandoff = false;
                if (typeof window.__bgResetMediaKey === 'function') window.__bgResetMediaKey();
                const v = document.querySelector('video.html5-main-video, video');
                if (!v) return;
                if (isFinite($sec)) {
                  v.currentTime = (isFinite(v.duration) && v.duration > 0) ? Math.min(v.duration - 0.5, $sec) : $sec;
                }
                if (${if (resumePlay) "true" else "false"}) {
                  window.__bgUserPaused = false;
                  v.play().catch(() => {});
                } else {
                  window.__bgUserPaused = true;
                  v.pause();
                }
              } catch (_) {}
            })();
        """.trimIndent()
    }

    const val BLOB_INTERCEPT_SCRIPT = """
        try {
          if (!window.__racikodeBlobHooked) {
            window.__racikodeBlobHooked = true;
            document.addEventListener('click', function(e) {
              const anchor = e.target && e.target.closest ? e.target.closest('a[href^="blob:"], a[href^="data:"]') : null;
              if (!anchor) return;
              const href = anchor.getAttribute('href');
              if (!href) return;
              e.preventDefault();
              const suggestedName = anchor.getAttribute('download') || 'download_file';
              fetch(href).then(r => r.blob()).then(blob => {
                const reader = new FileReader();
                reader.onloadend = function() {
                  if (window.RacikodeBlobBridge && typeof reader.result === 'string') {
                    window.RacikodeBlobBridge.saveBase64File(reader.result, suggestedName, blob.type || 'application/octet-stream');
                  }
                };
                reader.readAsDataURL(blob);
              }).catch(() => {});
            }, true);
          }
        } catch (_) {}
    """

    const val READER_MODE_SCRIPT = """
        (function() {
          if (window.__racikodeReaderActive) {
            location.reload();
            return;
          }
          window.__racikodeReaderActive = true;
          const title = document.querySelector('h1')?.innerText || document.title || 'Article';
          const root = document.querySelector('article, main, [role="main"], .post-content, .article-content') || document.body;
          const blocks = Array.from(root.querySelectorAll('h1,h2,h3,p,blockquote,pre,ul,ol'))
            .filter(el => el.innerText && el.innerText.trim().length > 25)
            .map(el => el.outerHTML)
            .join('');
          if (!blocks) return;
          document.head.innerHTML = '<meta name="viewport" content="width=device-width, initial-scale=1.0">' +
            '<style>body{max-width:680px;margin:0 auto;padding:24px 20px 120px;font-family:-apple-system,system-ui,sans-serif;font-size:18px;line-height:1.72;background:#111214;color:#ECEEF2;}h1,h2,h3{line-height:1.3;color:#FFFFFF;}a{color:#5AC8FA;}blockquote{border-left:3px solid #0A84FF;padding-left:14px;color:#B8C0CC;}pre{background:#1B1D22;padding:12px;border-radius:10px;overflow-x:auto;}</style>';
          document.body.innerHTML = '<h1>' + title.replace(/</g, '&lt;') + '</h1>' + blocks;
        })();
    """
}
