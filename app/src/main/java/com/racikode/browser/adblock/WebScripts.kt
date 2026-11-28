package com.racikode.browser.adblock

/**
 * High-performance JavaScript payloads injected into WebView pages for
 * Brave-style cosmetic ad hiding, YouTube ad-skipping, anti-adblock defusal,
 * anti-fingerprinting, Reader Mode extraction, and Blob download interception.
 */
object WebScripts {

    fun buildShieldsScript(
        cosmeticCss: String,
        enableCosmetic: Boolean,
        enableAntiAdblock: Boolean,
        enableAntiFingerprint: Boolean,
        enableYoutubeAdSkip: Boolean,
        forceDarkCss: Boolean
    ): String {
        val escapedCss = cosmeticCss
            .replace("\\", "\\\\")
            .replace("`", "\\`")
            .replace("$", "\\$")

        return """
            (function() {
              if (window.__racikodeShieldsApplied) return;
              window.__racikodeShieldsApplied = true;

              ${if (enableAntiAdblock) ANTI_ADBLOCK_DEFUSER else ""}
              ${if (enableAntiFingerprint) ANTI_FINGERPRINT_SCRIPT else ""}
              ${if (enableCosmetic && escapedCss.isNotEmpty()) buildCosmeticInjector(escapedCss) else ""}
              ${if (enableYoutubeAdSkip) YOUTUBE_AD_SKIP_SCRIPT else ""}
              ${if (forceDarkCss) FORCE_DARK_FALLBACK_SCRIPT else ""}
              $BLOB_INTERCEPT_SCRIPT
            })();
        """.trimIndent()
    }

    private fun buildCosmeticInjector(escapedCss: String): String = """
        try {
          const injectCss = () => {
            const target = document.head || document.documentElement;
            if (!target) return;
            let style = document.getElementById('racikode-cosmetic-style');
            if (!style) {
              style = document.createElement('style');
              style.id = 'racikode-cosmetic-style';
              style.type = 'text/css';
              style.textContent = `$escapedCss`;
              target.appendChild(style);
            }
          };
          injectCss();
          if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', injectCss, { once: true });
          }
        } catch (_) {}
    """.trimIndent()

    private const val ANTI_ADBLOCK_DEFUSER = """
        try {
          Object.defineProperty(window, 'canRunAds', { get: () => true, set: () => {} });
          Object.defineProperty(window, 'isAdBlockActive', { get: () => false, set: () => {} });
          Object.defineProperty(window, 'adBlockEnabled', { get: () => false, set: () => {} });
          window.google_ad_status = 1;
          window.open = (function(origOpen) {
            return function(url, name, specs) {
              if (typeof url === 'string' && /(popads|popcash|propeller|adsterra|clickadu|monetag|exoclick)/i.test(url)) {
                return null;
              }
              return origOpen.apply(window, arguments);
            };
          })(window.open);
        } catch (_) {}
    """

    private const val ANTI_FINGERPRINT_SCRIPT = """
        try {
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
        } catch (_) {}
    """

    private const val YOUTUBE_AD_SKIP_SCRIPT = """
        try {
          if (location.hostname.includes('youtube.com')) {
            const skipYtAds = () => {
              const player = document.querySelector('.html5-video-player');
              const video = document.querySelector('video.html5-main-video');
              if (player && player.classList.contains('ad-showing') && video) {
                if (isFinite(video.duration) && video.duration > 0) {
                  video.currentTime = video.duration;
                }
                video.muted = true;
                video.playbackRate = 16;
              }
              const skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');
              if (skipBtn) skipBtn.click();
              document.querySelectorAll('ytm-promoted-sparkles-web-renderer, ytm-promoted-video-renderer, ytd-ad-slot-renderer, .ytp-ad-overlay-container')
                .forEach(el => { el.style.display = 'none'; });
            };
            setInterval(skipYtAds, 450);
          }
        } catch (_) {}
    """

    private const val FORCE_DARK_FALLBACK_SCRIPT = """
        try {
          if (!document.getElementById('racikode-force-dark')) {
            const ds = document.createElement('style');
            ds.id = 'racikode-force-dark';
            ds.textContent = 'html{filter:invert(0.92) hue-rotate(180deg)!important;background:#0a0a0a!important;}img,video,picture,canvas,svg,[style*="background-image"]{filter:invert(1) hue-rotate(180deg)!important;}';
            (document.head || document.documentElement).appendChild(ds);
          }
        } catch (_) {}
    """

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
