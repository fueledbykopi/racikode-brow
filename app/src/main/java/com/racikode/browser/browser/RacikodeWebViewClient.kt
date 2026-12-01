package com.racikode.browser.browser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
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
import java.util.concurrent.ConcurrentHashMap

class RacikodeWebViewClient(
    private val tabId: String,
    private val context: Context,
    private val adBlockEngine: AdBlockEngine,
    private val database: BrowserDatabase,
    private val preferencesProvider: () -> BrowserPreferences,
    private val isPrivate: Boolean,
    private val onPageStartedCallback: (url: String) -> Unit,
    private val onPageFinishedCallback: (url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onSslErrorDialog: (WebDialogRequest.SslWarning) -> Unit,
    private val onExternalAppDialog: (WebDialogRequest.ExternalAppPrompt) -> Unit
) : WebViewClient() {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var currentPageUrl: String = ""

    private val httpsFallbackHosts = ConcurrentHashMap.newKeySet<String>()

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val prefs = preferencesProvider()
        val url = request.url.toString()
        val pageUrl = currentPageUrl.ifBlank { url }
        val pageDomain = UrlUtils.extractDomain(pageUrl)
        val siteSettings = database.getSiteShields(pageDomain, prefs)

        if (!prefs.shieldsEnabled || !siteSettings.shieldsEnabled) {
            return super.shouldInterceptRequest(view, request)
        }

        val resourceType = inferResourceType(request, url)
        val decision = adBlockEngine.shouldBlock(
            requestUrl = url,
            pageUrl = pageUrl,
            resourceType = resourceType,
            siteSettings = siteSettings,
            globalShieldsEnabled = prefs.shieldsEnabled
        )

        if (decision.shouldBlock) {
            adBlockEngine.recordBlocked(tabId, url, pageUrl, decision.reason)
            return WebViewFactory.emptyBlockedResponse()
        }

        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val rawUrl = request.url.toString()
        val lower = rawUrl.lowercase()

        // Block known ad/popunder redirects
        if (adBlockEngine.isPopupOrAdRedirect(rawUrl, currentPageUrl)) {
            adBlockEngine.recordBlocked(tabId, rawUrl, currentPageUrl, "Popup Redirect Blocked")
            return true
        }

        // Always intercept intent:// and custom external app schemes and ask user first!
        val isNonWebScheme = !lower.startsWith("http://") &&
            !lower.startsWith("https://") &&
            !lower.startsWith("about:") &&
            !lower.startsWith("blob:") &&
            !lower.startsWith("data:") &&
            !lower.startsWith("javascript:")

        if (isNonWebScheme) {
            handleExternalAppUrl(view, rawUrl)
            return true
        }

        val prefs = preferencesProvider()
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

        return false
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        currentPageUrl = url
        onPageStartedCallback(url)
        injectShields(view, url)
    }

    override fun onPageCommitVisible(view: WebView, url: String) {
        super.onPageCommitVisible(view, url)
        injectShields(view, url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        currentPageUrl = url
        injectShields(view, url)
        val title = view.title
        if (!isPrivate && url.startsWith("http")) {
            database.recordHistory(title.orEmpty().ifBlank { url }, url)
        }
        onPageFinishedCallback(url, title, view.canGoBack(), view.canGoForward())
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError
    ) {
        super.onReceivedError(view, request, error)
        if (request.isForMainFrame) {
            val failedUrl = request.url.toString()
            if (failedUrl.startsWith("https://")) {
                val host = UrlUtils.extractDomain(failedUrl)
                if (host.isNotEmpty() && httpsFallbackHosts.add(host)) {
                    // Only fallback when user came from upgraded HTTP or connection refused
                    if (error.errorCode == ERROR_CONNECT || error.errorCode == ERROR_FAILED_SSL_HANDSHAKE) {
                        view.loadUrl("http://" + failedUrl.removePrefix("https://"))
                    }
                }
            }
        }
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: SslError
    ) {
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
            forceDarkWeb = prefs.forceDarkWeb,
            enableBackgroundMedia = prefs.backgroundMediaPlayback
        )
        view.evaluateJavascript(js, null)
    }

    private fun inferResourceType(request: WebResourceRequest, url: String): ResourceType {
        if (request.isForMainFrame) return ResourceType.MAIN_FRAME
        val accept = request.requestHeaders["Accept"]?.lowercase().orEmpty()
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
