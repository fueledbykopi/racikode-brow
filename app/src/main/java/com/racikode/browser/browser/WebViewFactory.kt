package com.racikode.browser.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.ServiceWorkerControllerCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.racikode.browser.adblock.AdBlockEngine
import com.racikode.browser.adblock.ResourceType
import com.racikode.browser.adblock.WebScripts
import com.racikode.browser.data.BrowserPreferences
import com.racikode.browser.download.AdvancedDownloadEngine
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.PendingDownloadRequest
import java.io.ByteArrayInputStream

class BackgroundCapableWebView(
    context: Context,
    private val allowBackgroundPlayback: (() -> Boolean)? = null
) : WebView(context) {

    private fun shouldKeepVisibleInBackground(): Boolean {
        return runCatching { allowBackgroundPlayback?.invoke() == true }.getOrDefault(false)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (visibility != View.VISIBLE && shouldKeepVisibleInBackground()) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (visibility != View.VISIBLE && shouldKeepVisibleInBackground()) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }
}

object WebViewFactory {

    private var serviceWorkerHooked = false

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"

    fun initServiceWorkerAdBlock(
        adBlockEngine: AdBlockEngine,
        preferencesProvider: () -> BrowserPreferences
    ) {
        if (serviceWorkerHooked) return
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)) {
            runCatching {
                ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(
                    object : ServiceWorkerClientCompat() {
                        override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? {
                            return runCatching {
                                val prefs = preferencesProvider()
                                if (!prefs.shieldsEnabled) return null
                                val reqUrl = request.url?.toString() ?: return null
                                val decision = adBlockEngine.shouldBlock(
                                    requestUrl = reqUrl,
                                    pageUrl = null,
                                    resourceType = ResourceType.SCRIPT,
                                    globalShieldsEnabled = true
                                )
                                if (decision.shouldBlock) {
                                    adBlockEngine.recordBlocked("sw", reqUrl, null, decision.reason)
                                    return emptyBlockedResponse()
                                }
                                null
                            }.getOrNull()
                        }
                    }
                )
                serviceWorkerHooked = true
            }
        }
    }

    fun shouldPreferNativeDarkWeb(prefs: BrowserPreferences): Boolean {
        return prefs.preferNativeWebsiteDarkMode || prefs.forceDarkWeb
    }

    private fun createThemedWebViewContext(context: Context, preferDark: Boolean): Context {
        return runCatching {
            val cfg = Configuration(context.resources.configuration)
            val nightFlag = if (preferDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightFlag
            android.view.ContextThemeWrapper(context, 0).apply {
                applyOverrideConfiguration(cfg)
            }
        }.getOrElse { context }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun createWebView(
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        desktopMode: Boolean,
        prefs: BrowserPreferences,
        preferencesProvider: () -> BrowserPreferences,
        isTabActivelyPlaying: () -> Boolean = { false },
        downloadEngine: AdvancedDownloadEngine,
        webViewClient: RacikodeWebViewClient,
        webChromeClient: RacikodeWebChromeClient,
        onMediaStateChanged: (tabId: String, isPlaying: Boolean, title: String, artist: String, positionMs: Long, durationMs: Long) -> Unit,
        onVideosDiscovered: (tabId: String, pageUrl: String, pageTitle: String, jsonPayload: String, userAgent: String) -> Unit,
        onPendingDownload: (PendingDownloadRequest) -> Unit,
        onScrollChanged: (deltaY: Int, scrollY: Int, atBottom: Boolean) -> Unit,
        onLongPressContext: (WebDialogRequest.LinkContextMenu) -> Unit
    ): WebView {
        val preferDark = shouldPreferNativeDarkWeb(prefs)
        val webContext = createThemedWebViewContext(context, preferDark)
        val allowBgCheck: () -> Boolean = {
            preferencesProvider().backgroundMediaPlayback && isTabActivelyPlaying()
        }
        val webView = runCatching {
            BackgroundCapableWebView(
                context = webContext,
                allowBackgroundPlayback = allowBgCheck
            )
        }.getOrElse {
            BackgroundCapableWebView(
                context = context,
                allowBackgroundPlayback = allowBgCheck
            )
        }.apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            // LAYER_TYPE_NONE avoids allocating a redundant ~10 MB full-screen offscreen FBO texture per tab
            // while still keeping full Chromium GPU hardware acceleration via Manifest hardwareAccelerated="true".
            setLayerType(View.LAYER_TYPE_NONE, null)
            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }

        configureSettings(webView, desktopMode, prefs, isPrivate)
        webViewClient.currentUserAgent = webView.settings.userAgentString

        webView.addJavascriptInterface(BlobDownloadBridge(downloadEngine), "RacikodeBlobBridge")
        webView.addJavascriptInterface(
            MediaPlaybackBridge(tabId, onMediaStateChanged),
            "RacikodeMediaBridge"
        )
        webView.addJavascriptInterface(
            VideoSnifferBridge(
                tabId = tabId,
                userAgentProvider = { webViewClient.currentUserAgent },
                onVideosDiscoveredCallback = onVideosDiscovered
            ),
            "RacikodeVideoBridge"
        )
        webView.webViewClient = webViewClient
        webView.webChromeClient = webChromeClient

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            runCatching {
                val baseScript = WebScripts.buildDocumentStartScript(
                    enableShields = prefs.shieldsEnabled,
                    enableAntiFingerprint = prefs.shieldsEnabled && prefs.antiFingerprinting,
                    enableVideoClickHijack = prefs.shieldsEnabled && prefs.blockVideoClickHijack,
                    enableBackgroundMedia = prefs.backgroundMediaPlayback,
                    preferDarkColorScheme = preferDark
                )
                WebViewCompat.addDocumentStartJavaScript(webView, baseScript, setOf("*"))
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            if (url.startsWith("data:", ignoreCase = true)) {
                val name = DownloadChunkPlanner.resolveFileName(url, contentDisposition, mimetype)
                downloadEngine.saveBase64Data(url, name, mimetype)
                return@setDownloadListener
            }
            val fileName = DownloadChunkPlanner.resolveFileName(url, contentDisposition, mimetype)
            onPendingDownload(
                PendingDownloadRequest(
                    url = url,
                    suggestedFileName = fileName,
                    mimeType = mimetype.ifBlank { "application/octet-stream" },
                    contentLength = contentLength,
                    userAgent = userAgent.ifBlank { webView.settings.userAgentString },
                    referer = webView.url.orEmpty()
                )
            )
        }

        webView.setOnScrollChangeListener { v, _, scrollY, _, oldScrollY ->
            val atBottom = !v.canScrollVertically(1)
            onScrollChanged(scrollY - oldScrollY, scrollY, atBottom)
        }

        webView.setOnLongClickListener {
            val hit = webView.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE,
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val extra = hit.extra
                    if (!extra.isNullOrBlank()) {
                        onLongPressContext(
                            WebDialogRequest.LinkContextMenu(
                                url = if (hit.type != WebView.HitTestResult.IMAGE_TYPE) extra else null,
                                imageUrl = if (hit.type != WebView.HitTestResult.SRC_ANCHOR_TYPE) extra else null,
                                title = webView.title
                            )
                        )
                        return@setOnLongClickListener true
                    }
                }
            }
            false
        }

        return webView
    }

    @Volatile
    private var lastSyncedDarkCookie: Boolean? = null

    fun darkWebHeaders(prefs: BrowserPreferences): Map<String, String> {
        return if (shouldPreferNativeDarkWeb(prefs)) {
            mapOf("Sec-CH-Prefers-Color-Scheme" to "dark")
        } else {
            emptyMap()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureSettings(
        webView: WebView,
        desktopMode: Boolean,
        prefs: BrowserPreferences,
        isPrivate: Boolean
    ) {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = !isPrivate
        settings.loadsImagesAutomatically = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        settings.offscreenPreRaster = prefs.offscreenPreRaster
        settings.textZoom = prefs.textZoom
        settings.safeBrowsingEnabled = true
        settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, !prefs.blockThirdPartyCookies && !isPrivate)
        val wantDarkNative = shouldPreferNativeDarkWeb(prefs)
        if (!isPrivate && lastSyncedDarkCookie != wantDarkNative) {
            syncYoutubeDarkCookie(wantDarkNative)
        }

        // Native-first website dark mode:
        // - On Android 10-12 (API 29-32): enable FORCE_DARK_ON with WEB_THEME_DARKENING_ONLY so Chromium
        //   evaluates CSS `@media (prefers-color-scheme: dark)` natively WITHOUT forcing algorithmic inversion!
        // - On Android 13+ (API 33+): Chromium reads the WebView Context's UI_MODE_NIGHT_YES for native
        //   `@media (prefers-color-scheme: dark)` while setAlgorithmicDarkeningAllowed(false) prevents double inversion.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                runCatching {
                    WebSettingsCompat.setForceDark(
                        settings,
                        if (wantDarkNative) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
                    )
                }
            }
            @Suppress("DEPRECATION")
            if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
                runCatching {
                    WebSettingsCompat.setForceDarkStrategy(
                        settings,
                        WebSettingsCompat.DARK_STRATEGY_WEB_THEME_DARKENING_ONLY
                    )
                }
            }
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
            }
        }
    }

    private val cookieFlushExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "BrowserGuwehCookieFlush").apply { isDaemon = true }
    }

    fun syncYoutubeDarkCookie(preferDarkWeb: Boolean) {
        lastSyncedDarkCookie = preferDarkWeb
        runCatching {
            val cm = CookieManager.getInstance()
            val prefVal = if (preferDarkWeb) "PREF=f6=400; Path=/; Domain=.youtube.com; SameSite=Lax"
            else "PREF=f6=80000; Path=/; Domain=.youtube.com; SameSite=Lax"
            cm.setCookie("https://m.youtube.com", prefVal)
            cm.setCookie("https://www.youtube.com", prefVal)

            val wikiPref = if (preferDarkWeb) "skin-theme-clientpref-night" else "skin-theme-clientpref-day"
            cm.setCookie("https://en.m.wikipedia.org", "enwikimwclientpreferences=$wikiPref; Path=/; SameSite=Lax")
            cm.setCookie("https://en.wikipedia.org", "enwikimwclientpreferences=$wikiPref; Path=/; SameSite=Lax")
            cm.setCookie("https://id.m.wikipedia.org", "idwikimwclientpreferences=$wikiPref; Path=/; SameSite=Lax")
            cm.setCookie("https://id.wikipedia.org", "idwikimwclientpreferences=$wikiPref; Path=/; SameSite=Lax")
            // Never call cm.flush() synchronously on the UI thread (causes 50-150ms disk stall on tab creation)
            cookieFlushExecutor.execute {
                runCatching { cm.flush() }
            }
        }
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            200,
            "OK",
            mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Cache-Control" to "no-store"
            ),
            ByteArrayInputStream(ByteArray(0))
        )
    }
}
