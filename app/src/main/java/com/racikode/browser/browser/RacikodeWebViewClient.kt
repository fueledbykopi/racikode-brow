package com.racikode.browser.browser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.racikode.browser.adblock.AdBlockEngine
import com.racikode.browser.adblock.ResourceType
import com.racikode.browser.adblock.TrackingParamStripper
import com.racikode.browser.adblock.WebScripts
import com.racikode.browser.data.BrowserDatabase
import com.racikode.browser.data.BrowserPreferences
import com.racikode.browser.network.DnsOverHttpsResolver
import com.racikode.browser.network.DnsProvider
import com.racikode.browser.video.VideoSnifferEngine
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class RacikodeWebViewClient(
    private val tabId: String,
    private val context: Context,
    private val adBlockEngine: AdBlockEngine,
    private val database: BrowserDatabase,
    private val dnsResolver: DnsOverHttpsResolver,
    private val videoSnifferEngine: VideoSnifferEngine,
    private val preferencesProvider: () -> BrowserPreferences,
    private val isPrivate: Boolean,
    private val onPageStartedCallback: (url: String) -> Unit,
    private val onPageFinishedCallback: (url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onUrlChangedCallback: (url: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit = { _, _, _ -> },
    private val onRenderProcessGoneCallback: (tabId: String) -> Unit = {},
    private val onSslErrorDialog: (WebDialogRequest.SslWarning) -> Unit,
    private val onExternalAppDialog: (WebDialogRequest.ExternalAppPrompt) -> Unit,
    private val baseHttpClient: OkHttpClient? = null
) : WebViewClient() {

    data class BufferedMediaRequest(
        val pageUrl: String,
        val pageTitle: String,
        val requestUrl: String,
        val acceptHeader: String?,
        val referer: String?,
        val userAgent: String?
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bufferedMediaRequests = java.util.concurrent.ConcurrentLinkedDeque<BufferedMediaRequest>()

    @Volatile
    var currentPageUrl: String = ""
        set(value) {
            if (field != value) {
                field = value
                currentPageDomain = UrlUtils.extractDomain(value)
            }
        }

    @Volatile
    var currentPageDomain: String = ""
        private set

    @Volatile
    var currentPageTitle: String = ""

    @Volatile
    var currentUserAgent: String = WebViewFactory.MOBILE_USER_AGENT

    @Volatile
    private var lastCosmeticInjectedUrl: String = ""

    private val httpsFallbackHosts = ConcurrentHashMap.newKeySet<String>()
    private val dohTunnelHosts = ConcurrentHashMap.newKeySet<String>()

    private val dohHttpClient: OkHttpClient
        get() = getSharedDohClient(dnsResolver, baseHttpClient)

    fun drainBufferedMediaRequests(): List<BufferedMediaRequest> {
        val out = ArrayList<BufferedMediaRequest>(bufferedMediaRequests.size)
        while (true) {
            val item = bufferedMediaRequests.pollFirst() ?: break
            out.add(item)
        }
        return out
    }

    fun clearBufferedMediaRequests() {
        bufferedMediaRequests.clear()
    }

    companion object {
        @Volatile
        private var sharedDohClient: OkHttpClient? = null

        private fun getSharedDohClient(dnsResolver: DnsOverHttpsResolver, baseClient: OkHttpClient?): OkHttpClient {
            return sharedDohClient ?: synchronized(this) {
                sharedDohClient ?: (baseClient?.newBuilder() ?: OkHttpClient.Builder()
                    .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                    .connectionPool(ConnectionPool(10, 3, TimeUnit.MINUTES))
                    .dns(dnsResolver))
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()
                    .also { sharedDohClient = it }
            }
        }
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        // NEVER return false (which instructs Android to kill the entire browser process!).
        // Instead cleanly destroy & recover the dead WebView on the main thread.
        mainHandler.post {
            onRenderProcessGoneCallback(tabId)
        }
        return true
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        if (request == null) return null
        return runCatching {
            val prefs = preferencesProvider()
            val url = request.url?.toString() ?: return super.shouldInterceptRequest(view, request)
            val pageUrl = currentPageUrl.ifBlank { url }
            val pageDomain = currentPageDomain.ifBlank { UrlUtils.extractDomain(pageUrl) }
            val siteSettings = database.getSiteShields(pageDomain, prefs)

            if (prefs.shieldsEnabled && siteSettings.shieldsEnabled) {
                val resourceType = inferResourceType(request, url)
                val decision = adBlockEngine.shouldBlock(
                    requestUrl = url,
                    pageUrl = pageUrl,
                    resourceType = resourceType,
                    siteSettings = siteSettings,
                    globalShieldsEnabled = prefs.shieldsEnabled,
                    precomputedPageHost = pageDomain
                )

                if (decision.shouldBlock) {
                    adBlockEngine.recordBlocked(tabId, url, pageUrl, decision.reason)
                    return WebViewFactory.emptyBlockedResponse()
                }
            }

            // Ultra-lightweight on-demand ring buffer (ZERO network probes or InnerTube calls until user taps Video Grabber!)
            if (!request.isForMainFrame && looksLikeMediaHint(url)) {
                val headers = request.requestHeaders
                bufferedMediaRequests.addLast(
                    BufferedMediaRequest(
                        pageUrl = pageUrl,
                        pageTitle = currentPageTitle,
                        requestUrl = url,
                        acceptHeader = headers?.get("Accept") ?: headers?.get("accept"),
                        referer = headers?.get("Referer") ?: headers?.get("referer"),
                        userAgent = headers?.get("User-Agent") ?: headers?.get("user-agent") ?: currentUserAgent
                    )
                )
                while (bufferedMediaRequests.size > 24) {
                    bufferedMediaRequests.pollFirst()
                }
            }

            // If host previously failed ISP DNS lookup, transparently tunnel GET requests via chosen DoH/Custom DNS!
            if (prefs.dohWebViewFallback &&
                prefs.dnsProvider != DnsProvider.SYSTEM &&
                request.method.equals("GET", ignoreCase = true)
            ) {
                val reqHost = UrlUtils.extractDomain(url)
                if (reqHost.isNotEmpty() && dohTunnelHosts.contains(reqHost)) {
                    fetchViaDoH(url, request)?.let { return it }
                }
            }

            super.shouldInterceptRequest(view, request)
        }.getOrNull()
    }

    private fun looksLikeMediaHint(url: String): Boolean {
        return url.contains(".m3u8", ignoreCase = true) ||
            url.contains(".mp4", ignoreCase = true) ||
            url.contains(".mpd", ignoreCase = true) ||
            url.contains(".webm", ignoreCase = true) ||
            url.contains("videoplayback", ignoreCase = true)
    }

    private fun fetchViaDoH(url: String, webRequest: WebResourceRequest): WebResourceResponse? {
        return runCatching {
            val reqBuilder = Request.Builder().url(url)
            webRequest.requestHeaders?.forEach { (k, v) ->
                if (!k.equals("Host", true) && !k.equals("Accept-Encoding", true)) {
                    runCatching { reqBuilder.header(k, v) }
                }
            }
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let { cookie ->
                runCatching { reqBuilder.header("Cookie", cookie) }
            }
            val resp = dohHttpClient.newCall(reqBuilder.build()).execute()
            val body = resp.body ?: return null
            val contentType = resp.header("Content-Type") ?: "text/html"
            val mimeType = contentType.substringBefore(';').trim().ifBlank { "text/html" }
            val charset = contentType.substringAfter("charset=", "").substringBefore(';').trim().ifBlank { "UTF-8" }
            val respHeaders = mutableMapOf<String, String>()
            resp.headers.names().forEach { name ->
                if (name.equals("Set-Cookie", true)) {
                    resp.headers.values(name).forEach { c ->
                        CookieManager.getInstance().setCookie(url, c)
                    }
                } else {
                    resp.header(name)?.let { respHeaders[name] = it }
                }
            }
            WebResourceResponse(
                mimeType,
                charset,
                resp.code.coerceIn(100, 599),
                resp.message.ifBlank { "OK" },
                respHeaders,
                body.byteStream()
            )
        }.getOrNull()
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        if (view == null || request == null) return false
        return runCatching {
            val rawUrl = request.url?.toString() ?: return false
            val lower = rawUrl.lowercase()
            val prefs = preferencesProvider()

            // 1. Video Click-Hijack & Forced App Redirect Shield (Default ON, Toggleable)
            if (prefs.shieldsEnabled && prefs.blockVideoClickHijack) {
                if (adBlockEngine.isHijackOrForcedAppRedirect(rawUrl, currentPageUrl)) {
                    adBlockEngine.recordBlocked(tabId, rawUrl, currentPageUrl, "Video Click-Hijack Blocked")
                    return true
                }
            }

            // 2. Block known ad/popunder redirects
            if (prefs.shieldsEnabled && adBlockEngine.isPopupOrAdRedirect(rawUrl, currentPageUrl)) {
                adBlockEngine.recordBlocked(tabId, rawUrl, currentPageUrl, "Popup Redirect Blocked")
                return true
            }

            // 3. Intercept intent:// and custom external app schemes
            val isNonWebScheme = !lower.startsWith("http://") &&
                !lower.startsWith("https://") &&
                !lower.startsWith("about:") &&
                !lower.startsWith("blob:") &&
                !lower.startsWith("data:") &&
                !lower.startsWith("javascript:")

            if (isNonWebScheme) {
                // If Video Click-Hijack Shield is active and the redirect wasn't from a direct user gesture, block silently
                if (prefs.shieldsEnabled && prefs.blockVideoClickHijack && !request.hasGesture()) {
                    adBlockEngine.recordBlocked(tabId, rawUrl, currentPageUrl, "Auto External App Blocked")
                    return true
                }
                handleExternalAppUrl(view, rawUrl)
                return true
            }

            val pageDomain = UrlUtils.extractDomain(rawUrl)
            val siteSettings = database.getSiteShields(pageDomain, prefs)
            var rewritten = rawUrl

            if (prefs.shieldsEnabled && siteSettings.shieldsEnabled && prefs.stripTrackingParams) {
                rewritten = TrackingParamStripper.strip(rewritten)
            }

            if (prefs.shieldsEnabled && siteSettings.httpsUpgrade && !httpsFallbackHosts.contains(pageDomain)) {
                val upgraded = UrlUtils.upgradeToHttps(rewritten)
                if (upgraded != null) {
                    rewritten = upgraded
                    adBlockEngine.recordHttpsUpgrade()
                }
            }

            if (rewritten != rawUrl) {
                view.loadUrl(rewritten)
                return true
            }

            false
        }.getOrDefault(false)
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val safeUrl = url?.takeIf { it.isNotBlank() } ?: return
        if (currentPageUrl.substringBefore('#') != safeUrl.substringBefore('#')) {
            clearBufferedMediaRequests()
            runCatching { videoSnifferEngine.clearTab(tabId) }
        }
        currentPageUrl = safeUrl
        lastCosmeticInjectedUrl = ""
        onPageStartedCallback(safeUrl)
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        super.onPageCommitVisible(view, url)
        if (view == null || url.isNullOrBlank()) return
        if (lastCosmeticInjectedUrl != url) {
            lastCosmeticInjectedUrl = url
            injectShields(view, url)
        }
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        if (view == null || url.isNullOrBlank()) return
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            if (currentPageUrl.substringBefore('#') != url.substringBefore('#')) {
                clearBufferedMediaRequests()
                runCatching { videoSnifferEngine.clearTab(tabId) }
            }
            if (currentPageUrl != url) {
                currentPageUrl = url
            }
            val canBack = runCatching { view.canGoBack() }.getOrDefault(false)
            val canFwd = runCatching { view.canGoForward() }.getOrDefault(false)
            onUrlChangedCallback(url, canBack, canFwd)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (view == null || url.isNullOrBlank()) return
        currentPageUrl = url
        val title = runCatching { view.title }.getOrNull()
        if (!title.isNullOrBlank()) {
            currentPageTitle = title
        }
        if (lastCosmeticInjectedUrl != url) {
            lastCosmeticInjectedUrl = url
            injectShields(view, url)
        }
        if (!isPrivate && url.startsWith("http")) {
            runCatching { database.recordHistory(title.orEmpty().ifBlank { url }, url) }
        }
        val canBack = runCatching { view.canGoBack() }.getOrDefault(false)
        val canFwd = runCatching { view.canGoForward() }.getOrDefault(false)
        onPageFinishedCallback(url, title, canBack, canFwd)
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        if (view == null || request == null || error == null) return
        runCatching {
            if (request.isForMainFrame) {
                val failedUrl = request.url?.toString() ?: return
                val host = UrlUtils.extractDomain(failedUrl)
                val prefs = preferencesProvider()
                // Automatically retry via chosen DoH/Custom DNS when ISP blocks/poisons DNS lookup
                if (prefs.dohWebViewFallback &&
                    prefs.dnsProvider != DnsProvider.SYSTEM &&
                    (error.errorCode == ERROR_HOST_LOOKUP || error.errorCode == ERROR_CONNECT) &&
                    host.isNotEmpty() &&
                    dohTunnelHosts.add(host)
                ) {
                    mainHandler.post { runCatching { view.loadUrl(failedUrl) } }
                    return
                }
                if (failedUrl.startsWith("https://")) {
                    if (host.isNotEmpty() && httpsFallbackHosts.add(host)) {
                        // Only fallback when user came from upgraded HTTP or connection refused
                        if (error.errorCode == ERROR_CONNECT || error.errorCode == ERROR_FAILED_SSL_HANDSHAKE) {
                            runCatching { view.loadUrl("http://" + failedUrl.removePrefix("https://")) }
                        }
                    }
                }
            }
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?
    ) {
        if (handler == null || error == null) {
            handler?.cancel()
            return
        }
        onSslErrorDialog(
            WebDialogRequest.SslWarning(
                url = error.url ?: currentPageUrl,
                error = error,
                handler = handler
            )
        )
    }

    fun handleExternalAppUrl(view: WebView?, rawUrl: String) {
        val prefs = preferencesProvider()
        val lower = rawUrl.lowercase()
        val fallbackUrl = UrlUtils.extractIntentFallbackUrl(rawUrl)

        val resolvedIntent: Intent? = runCatching {
            if (lower.startsWith("intent://")) {
                Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }.getOrNull()

        val resolveInfo = resolvedIntent?.let {
            runCatching { context.packageManager.resolveActivity(it, 0) }.getOrNull()
        }
        val appName = resolveInfo?.loadLabel(context.packageManager)?.toString()?.takeIf { it.isNotBlank() }
        val packageName = resolveInfo?.activityInfo?.packageName
            ?: resolvedIntent?.`package`
            ?: rawUrl.substringBefore(':').takeIf { it.isNotBlank() }

        val launchAction = {
            if (resolvedIntent != null) {
                val launched = runCatching {
                    context.startActivity(resolvedIntent)
                    true
                }.getOrDefault(false)
                if (!launched && !fallbackUrl.isNullOrBlank() && view != null) {
                    mainHandler.post { view.loadUrl(fallbackUrl) }
                }
            } else if (!fallbackUrl.isNullOrBlank() && view != null) {
                mainHandler.post { view.loadUrl(fallbackUrl) }
            }
        }

        if (!prefs.askBeforeOpeningApps) {
            launchAction()
            return
        }

        val sourceDomain = UrlUtils.extractDomain(currentPageUrl).ifBlank { "Situs ini" }
        val prompt = WebDialogRequest.ExternalAppPrompt(
            sourceDomain = sourceDomain,
            targetUrl = rawUrl,
            appName = appName,
            packageName = packageName,
            fallbackUrl = fallbackUrl,
            onAllow = launchAction,
            onFallback = if (!fallbackUrl.isNullOrBlank() && view != null) {
                { mainHandler.post { view.loadUrl(fallbackUrl) } }
            } else null
        )
        mainHandler.post { onExternalAppDialog(prompt) }
    }

    private fun injectShields(view: WebView, url: String) {
        if (!url.startsWith("http")) return
        runCatching {
            val prefs = preferencesProvider()
            val host = UrlUtils.extractDomain(url)
            val siteSettings = database.getSiteShields(host, prefs)
            val shieldsOn = prefs.shieldsEnabled && siteSettings.shieldsEnabled
            val cosmeticCss = if (shieldsOn && siteSettings.cosmeticFiltering) {
                adBlockEngine.getCosmeticCss(host)
            } else ""

            val js = WebScripts.buildPageShieldsScript(
                cosmeticCss = cosmeticCss,
                enableCosmetic = shieldsOn && siteSettings.cosmeticFiltering,
                enableAntiAdblock = shieldsOn,
                enableAntiFingerprint = shieldsOn && siteSettings.antiFingerprinting,
                enableYoutubeAdSkip = shieldsOn,
                enableVideoClickHijack = shieldsOn && prefs.blockVideoClickHijack,
                forceDarkWeb = prefs.forceDarkWeb,
                preferNativeDark = WebViewFactory.shouldPreferNativeDarkWeb(prefs),
                enableBackgroundMedia = prefs.backgroundMediaPlayback,
                enableDnsPrefetch = prefs.dnsPrefetchEnabled,
                includeDocumentStartFallback = !androidx.webkit.WebViewFeature.isFeatureSupported(
                    androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT
                )
            )
            view.evaluateJavascript(js, null)
        }
    }

    private fun inferResourceType(request: WebResourceRequest, url: String): ResourceType {
        if (request.isForMainFrame) return ResourceType.MAIN_FRAME
        val headers = request.requestHeaders
        val accept = (headers?.get("Accept") ?: headers?.get("accept"))?.lowercase().orEmpty()
        val lower = url.lowercase().substringBefore('?')
        return when {
            lower.endsWith(".js") || lower.contains("/js/") -> ResourceType.SCRIPT
            lower.endsWith(".css") || accept.contains("text/css") -> ResourceType.STYLESHEET
            lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".webp") || lower.endsWith(".gif") || accept.startsWith("image/") -> ResourceType.IMAGE
            lower.endsWith(".mp4") || lower.endsWith(".m3u8") || lower.endsWith(".webm") -> ResourceType.MEDIA
            accept.contains("text/html") -> ResourceType.SUB_FRAME
            else -> ResourceType.OTHER
        }
    }
}
