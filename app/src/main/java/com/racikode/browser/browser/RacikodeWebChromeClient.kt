package com.racikode.browser.browser

import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.racikode.browser.adblock.AdBlockEngine
import com.racikode.browser.data.BrowserPreferences

class RacikodeWebChromeClient(
    private val tabId: String,
    private val adBlockEngine: AdBlockEngine,
    private val preferencesProvider: () -> BrowserPreferences,
    private val currentUrlProvider: () -> String,
    private val onProgressChangedCallback: (Int) -> Unit,
    private val onTitleChangedCallback: (String) -> Unit,
    private val onFaviconChangedCallback: (Bitmap?) -> Unit,
    private val onOpenNewTabUrl: (String) -> Unit,
    private val onExternalAppUrl: (String) -> Unit,
    private val onShowCustomViewCallback: (View, CustomViewCallback) -> Unit,
    private val onHideCustomViewCallback: () -> Unit,
    private val onShowFileChooserCallback: (ValueCallback<Array<Uri>>, FileChooserParams) -> Boolean,
    private val onDialogRequest: (WebDialogRequest) -> Unit
) : WebChromeClient() {

    companion object {
        // Tiny 4-byte transparent poster replaces Android System WebView's giant stretched grey play button
        private val TRANSPARENT_VIDEO_POSTER: Bitmap by lazy {
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun getDefaultVideoPoster(): Bitmap = TRANSPARENT_VIDEO_POSTER

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        onProgressChangedCallback(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        if (!title.isNullOrBlank()) {
            onTitleChangedCallback(title)
        }
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        onFaviconChangedCallback(icon)
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        val prefs = preferencesProvider()
        if (!isUserGesture) {
            adBlockEngine.recordBlocked(tabId, "popup://blocked", currentUrlProvider(), "Auto-Popup Blocked")
            return false
        }
        val hit = view?.hitTestResult
        val targetUrl = hit?.extra
        // When tapping a video player (not an actual anchor link), hitTestResult is UNKNOWN_TYPE/SRC_IMAGE_TYPE
        // with no anchor URL — streaming sites use this to spawn pop-under tabs & external app redirects!
        val isNonAnchorTap = hit == null ||
            (hit.type != WebView.HitTestResult.SRC_ANCHOR_TYPE &&
                hit.type != WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)

        if (prefs.shieldsEnabled && prefs.blockVideoClickHijack && isNonAnchorTap && targetUrl.isNullOrBlank()) {
            adBlockEngine.recordBlocked(tabId, "popup://video-hijack", currentUrlProvider(), "Video Pop-under Blocked")
            return false
        }

        if (!targetUrl.isNullOrBlank()) {
            if (prefs.shieldsEnabled &&
                (adBlockEngine.isPopupOrAdRedirect(targetUrl, currentUrlProvider()) ||
                    (prefs.blockVideoClickHijack && adBlockEngine.isHijackOrForcedAppRedirect(targetUrl, currentUrlProvider())))
            ) {
                adBlockEngine.recordBlocked(tabId, targetUrl, currentUrlProvider(), "Ad Popup Blocked")
                return false
            }
            onOpenNewTabUrl(targetUrl)
            return true
        }

        // Resolve window.open URL via lightweight transport WebView (auto-destroyed after timeout to prevent leaks)
        val ctx = view?.context ?: return false
        val transportWebView = WebView(ctx)
        var destroyed = false
        val safeDestroy = {
            if (!destroyed) {
                destroyed = true
                runCatching {
                    transportWebView.stopLoading()
                    transportWebView.destroy()
                }
            }
        }
        mainHandler.postDelayed({ safeDestroy() }, 10_000L)
        transportWebView.webViewClient = object : android.webkit.WebViewClient() {
            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                safeDestroy()
                return true
            }

            override fun shouldOverrideUrlLoading(v: WebView?, req: android.webkit.WebResourceRequest?): Boolean {
                val url = req?.url?.toString() ?: run {
                    safeDestroy()
                    return true
                }
                val lower = url.lowercase()
                val p = preferencesProvider()
                if (p.shieldsEnabled && (adBlockEngine.isPopupOrAdRedirect(url, currentUrlProvider()) ||
                        (p.blockVideoClickHijack && adBlockEngine.isHijackOrForcedAppRedirect(url, currentUrlProvider())))
                ) {
                    adBlockEngine.recordBlocked(tabId, url, currentUrlProvider(), "Video Pop-under Blocked")
                } else if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("about:")) {
                    if (p.shieldsEnabled && p.blockVideoClickHijack) {
                        adBlockEngine.recordBlocked(tabId, url, currentUrlProvider(), "Forced App Hijack Blocked")
                    } else {
                        onExternalAppUrl(url)
                    }
                } else {
                    onOpenNewTabUrl(url)
                }
                safeDestroy()
                return true
            }
        }
        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: run {
            safeDestroy()
            return false
        }
        transport.webView = transportWebView
        resultMsg.sendToTarget()
        return true
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            onShowCustomViewCallback(view, callback)
        }
    }

    override fun onHideCustomView() {
        onHideCustomViewCallback()
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?
    ): Boolean {
        if (filePathCallback == null || fileChooserParams == null) return false
        return onShowFileChooserCallback(filePathCallback, fileChooserParams)
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        if (request == null) return
        val origin = request.origin?.toString().orEmpty()
        val resources = request.resources.toList()
        val prefs = preferencesProvider()

        // Widevine DRM (Encrypted Media Extensions): grant RESOURCE_PROTECTED_MEDIA_ID seamlessly on HTTPS when enabled
        val isPureProtectedMedia = resources.isNotEmpty() &&
            resources.all { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
        if (isPureProtectedMedia) {
            mainHandler.post {
                if (prefs.widevineDrmEnabled && origin.startsWith("https://", ignoreCase = true)) {
                    runCatching { request.grant(request.resources) }
                } else {
                    runCatching { request.deny() }
                }
            }
            return
        }

        // If Widevine DRM is disabled, filter out protected media from mixed requests
        val filtered = if (!prefs.widevineDrmEnabled) {
            resources.filterNot { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
        } else {
            resources
        }
        if (filtered.isEmpty()) {
            mainHandler.post { runCatching { request.deny() } }
            return
        }

        onDialogRequest(
            WebDialogRequest.WebPermission(
                origin = origin,
                resources = filtered,
                request = request
            )
        )
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?
    ) {
        if (origin == null || callback == null) return
        onDialogRequest(WebDialogRequest.GeolocationPrompt(origin, callback))
    }

    override fun onJsAlert(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        if (result == null) return false
        onDialogRequest(WebDialogRequest.JsAlert(url.orEmpty(), message.orEmpty(), result))
        return true
    }

    override fun onJsConfirm(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        if (result == null) return false
        onDialogRequest(WebDialogRequest.JsConfirm(url.orEmpty(), message.orEmpty(), result))
        return true
    }

    override fun onJsPrompt(
        view: WebView?,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult?
    ): Boolean {
        if (result == null) return false
        onDialogRequest(
            WebDialogRequest.JsPrompt(
                url = url.orEmpty(),
                message = message.orEmpty(),
                defaultValue = defaultValue.orEmpty(),
                result = result
            )
        )
        return true
    }
}
