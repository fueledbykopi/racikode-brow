package com.racikode.browser.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.racikode.browser.adblock.AdBlockEngine
import com.racikode.browser.adblock.TrackingParamStripper
import com.racikode.browser.adblock.WebScripts
import com.racikode.browser.data.BrowserDatabase
import com.racikode.browser.data.PreferencesManager
import com.racikode.browser.download.AdvancedDownloadEngine
import com.racikode.browser.download.PendingDownloadRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TabManager(
    private val context: Context,
    private val preferences: PreferencesManager,
    private val database: BrowserDatabase,
    private val adBlockEngine: AdBlockEngine,
    private val downloadEngine: AdvancedDownloadEngine
) {
    private val webViews = ConcurrentHashMap<String, WebView>()
    private val webClients = ConcurrentHashMap<String, RacikodeWebViewClient>()

    private val _tabs = MutableStateFlow<List<BrowserTab>>(emptyList())
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    private val _activeMode = MutableStateFlow(TabGroupMode.NORMAL)
    val activeMode: StateFlow<TabGroupMode> = _activeMode.asStateFlow()

    private val _isBarCollapsed = MutableStateFlow(false)
    val isBarCollapsed: StateFlow<Boolean> = _isBarCollapsed.asStateFlow()

    private val _findInPage = MutableStateFlow(FindInPageState())
    val findInPage: StateFlow<FindInPageState> = _findInPage.asStateFlow()

    private val _pendingDownload = MutableStateFlow<PendingDownloadRequest?>(null)
    val pendingDownload: StateFlow<PendingDownloadRequest?> = _pendingDownload.asStateFlow()

    private val _activeDialog = MutableStateFlow<WebDialogRequest?>(null)
    val activeDialog: StateFlow<WebDialogRequest?> = _activeDialog.asStateFlow()

    var fileChooserLauncher: ((ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean)? = null
    var onShowFullscreenView: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null
    var onHideFullscreenView: (() -> Unit)? = null

    init {
        WebViewFactory.initServiceWorkerAdBlock(adBlockEngine) { preferences.state.value }
        createTab(isPrivate = false, initialUrl = null, select = true)
    }

    val activeTab: BrowserTab?
        get() = _tabs.value.firstOrNull { it.id == _activeTabId.value }

    fun tabsForMode(mode: TabGroupMode): List<BrowserTab> {
        val wantPrivate = mode == TabGroupMode.PRIVATE
        return _tabs.value.filter { it.isPrivate == wantPrivate }
    }

    fun switchMode(mode: TabGroupMode) {
        _activeMode.value = mode
        val matching = tabsForMode(mode)
        if (matching.isEmpty()) {
            createTab(isPrivate = mode == TabGroupMode.PRIVATE, initialUrl = null, select = true)
        } else {
            selectTab(matching.first().id)
        }
    }

    fun createTab(
        isPrivate: Boolean = _activeMode.value == TabGroupMode.PRIVATE,
        initialUrl: String? = null,
        select: Boolean = true
    ): BrowserTab {
        val id = UUID.randomUUID().toString()
        val hasUrl = !initialUrl.isNullOrBlank()
        val tab = BrowserTab(
            id = id,
            title = if (hasUrl) UrlUtils.formatDisplayHost(initialUrl) else if (isPrivate) "Private Browsing" else "Start Page",
            url = initialUrl.orEmpty(),
            isPrivate = isPrivate,
            isDesktopMode = preferences.state.value.desktopModeDefault,
            textZoom = preferences.state.value.textZoom,
            isStartPage = !hasUrl
        )
        _tabs.update { it + tab }
        if (select) {
            _activeMode.value = if (isPrivate) TabGroupMode.PRIVATE else TabGroupMode.NORMAL
            _activeTabId.value = id
            _isBarCollapsed.value = false
        }
        if (hasUrl && initialUrl != null) {
            loadInTab(id, initialUrl)
        }
        return tab
    }

    fun selectTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        captureThumbnailForActiveTab()
        _activeMode.value = if (target.isPrivate) TabGroupMode.PRIVATE else TabGroupMode.NORMAL
        _activeTabId.value = tabId
        _isBarCollapsed.value = false
        closeFindInPage()
    }

    fun switchAdjacentTab(directionDelta: Int) {
        val list = tabsForMode(_activeMode.value)
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == _activeTabId.value }
        if (currentIdx < 0) return
        val nextIdx = (currentIdx + directionDelta).coerceIn(0, list.lastIndex)
        if (nextIdx != currentIdx) {
            selectTab(list[nextIdx].id)
        }
    }

    fun closeTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        destroyWebView(tabId)
        adBlockEngine.resetTabCount(tabId)

        val remaining = _tabs.value.filterNot { it.id == tabId }
        _tabs.value = remaining

        val modeTabs = remaining.filter { it.isPrivate == target.isPrivate }
        if (_activeTabId.value == tabId) {
            if (modeTabs.isNotEmpty()) {
                _activeTabId.value = modeTabs.last().id
            } else {
                createTab(isPrivate = target.isPrivate, initialUrl = null, select = true)
            }
        }
    }

    fun closeAllTabs(mode: TabGroupMode) {
        val wantPrivate = mode == TabGroupMode.PRIVATE
        val toClose = _tabs.value.filter { it.isPrivate == wantPrivate }
        toClose.forEach {
            destroyWebView(it.id)
            adBlockEngine.resetTabCount(it.id)
        }
        _tabs.update { list -> list.filterNot { it.isPrivate == wantPrivate } }
        if (_activeMode.value == mode) {
            createTab(isPrivate = wantPrivate, initialUrl = null, select = true)
        }
    }

    fun navigateActive(rawInput: String) {
        val tab = activeTab ?: return
        val resolved = UrlUtils.resolveInput(rawInput, preferences.state.value.searchEngine)
        if (resolved.isBlank()) return
        loadInTab(tab.id, resolved)
    }

    fun loadInTab(tabId: String, rawUrl: String) {
        val prefs = preferences.state.value
        val cleanedUrl = if (prefs.shieldsEnabled && prefs.stripTrackingParams) {
            TrackingParamStripper.strip(rawUrl)
        } else rawUrl

        val upgradedUrl = if (prefs.shieldsEnabled && prefs.httpsUpgrade) {
            val upgraded = UrlUtils.upgradeToHttps(cleanedUrl)
            if (upgraded != null) {
                adBlockEngine.recordHttpsUpgrade()
                upgraded
            } else cleanedUrl
        } else cleanedUrl

        updateTab(tabId) {
            it.copy(
                url = upgradedUrl,
                isStartPage = false,
                isLoading = true,
                progress = 8,
                isReaderMode = false
            )
        }
        val wv = getOrCreateWebView(tabId)
        webClients[tabId]?.currentPageUrl = upgradedUrl
        wv.loadUrl(upgradedUrl)
    }

    fun showStartPageForActive() {
        val tab = activeTab ?: return
        _isBarCollapsed.value = false
        updateTab(tab.id) {
            it.copy(
                isStartPage = true,
                title = if (it.isPrivate) "Private Browsing" else "Start Page",
                url = "",
                isLoading = false,
                progress = 0
            )
        }
    }

    fun goBack(): Boolean {
        val tab = activeTab ?: return false
        if (tab.isStartPage) return false
        val wv = webViews[tab.id] ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            showStartPageForActive()
            true
        }
    }

    fun goForward() {
        val tab = activeTab ?: return
        val wv = webViews[tab.id] ?: return
        if (tab.isStartPage) {
            updateTab(tab.id) { it.copy(isStartPage = false) }
        } else if (wv.canGoForward()) {
            wv.goForward()
        }
    }

    fun reloadOrStop() {
        val tab = activeTab ?: return
        if (tab.isStartPage) return
        val wv = webViews[tab.id] ?: return
        if (tab.isLoading) {
            wv.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false) }
        } else {
            wv.reload()
        }
    }

    fun toggleDesktopMode() {
        val tab = activeTab ?: return
        val next = !tab.isDesktopMode
        updateTab(tab.id) { it.copy(isDesktopMode = next) }
        webViews[tab.id]?.let { wv ->
            WebViewFactory.configureSettings(wv, next, preferences.state.value, tab.isPrivate)
            if (!tab.isStartPage) wv.reload()
        }
    }

    fun toggleReaderMode() {
        val tab = activeTab ?: return
        if (tab.isStartPage) return
        updateTab(tab.id) { it.copy(isReaderMode = !it.isReaderMode) }
        webViews[tab.id]?.evaluateJavascript(WebScripts.READER_MODE_SCRIPT, null)
    }

    fun adjustTextZoom(delta: Int) {
        val tab = activeTab ?: return
        val next = (tab.textZoom + delta).coerceIn(50, 200)
        preferences.setTextZoom(next)
        updateTab(tab.id) { it.copy(textZoom = next) }
        webViews[tab.id]?.settings?.textZoom = next
    }

    fun applyPreferencesToActiveWebViews() {
        val prefs = preferences.state.value
        _tabs.value.forEach { tab ->
            webViews[tab.id]?.let { wv ->
                WebViewFactory.configureSettings(wv, tab.isDesktopMode, prefs, tab.isPrivate)
            }
        }
    }

    fun openFindInPage() {
        _findInPage.value = FindInPageState(isActive = true)
    }

    fun updateFindQuery(query: String) {
        val tab = activeTab ?: return
        _findInPage.update { it.copy(query = query) }
        val wv = webViews[tab.id] ?: return
        if (query.isEmpty()) {
            wv.clearMatches()
            _findInPage.update { it.copy(currentMatch = 0, totalMatches = 0) }
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        val tab = activeTab ?: return
        webViews[tab.id]?.findNext(forward)
    }

    fun closeFindInPage() {
        activeTab?.id?.let { webViews[it]?.clearMatches() }
        _findInPage.value = FindInPageState(isActive = false)
    }

    fun setBarCollapsed(collapsed: Boolean) {
        if (!preferences.state.value.autoHideBottomBar) {
            _isBarCollapsed.value = false
            return
        }
        _isBarCollapsed.value = collapsed
    }

    fun dismissPendingDownload() {
        _pendingDownload.value = null
    }

    fun dismissDialog() {
        _activeDialog.value = null
    }

    fun getOrCreateWebView(tabId: String): WebView {
        webViews[tabId]?.let { return it }
        val tab = _tabs.value.firstOrNull { it.id == tabId }
            ?: BrowserTab(id = tabId, isStartPage = true)

        val client = RacikodeWebViewClient(
            tabId = tabId,
            context = context,
            adBlockEngine = adBlockEngine,
            database = database,
            preferencesProvider = { preferences.state.value },
            isPrivate = tab.isPrivate,
            onPageStartedCallback = { url ->
                adBlockEngine.resetTabCount(tabId)
                updateTab(tabId) {
                    it.copy(
                        url = url,
                        isStartPage = false,
                        isLoading = true,
                        progress = 10
                    )
                }
            },
            onPageFinishedCallback = { url, title, canBack, canFwd ->
                updateTab(tabId) {
                    it.copy(
                        url = url,
                        title = title?.takeIf { t -> t.isNotBlank() } ?: UrlUtils.formatDisplayHost(url),
                        isLoading = false,
                        progress = 100,
                        canGoBack = canBack,
                        canGoForward = canFwd
                    )
                }
            },
            onSslErrorDialog = { warning ->
                _activeDialog.value = warning
            }
        )
        webClients[tabId] = client

        val chrome = RacikodeWebChromeClient(
            tabId = tabId,
            adBlockEngine = adBlockEngine,
            currentUrlProvider = { client.currentPageUrl },
            onProgressChangedCallback = { progress ->
                updateTab(tabId) {
                    it.copy(
                        progress = progress,
                        isLoading = progress in 1..99
                    )
                }
            },
            onTitleChangedCallback = { title ->
                updateTab(tabId) { it.copy(title = title) }
            },
            onFaviconChangedCallback = { icon ->
                updateTab(tabId) { it.copy(favicon = icon) }
            },
            onOpenNewTabUrl = { newUrl ->
                createTab(isPrivate = tab.isPrivate, initialUrl = newUrl, select = true)
            },
            onShowCustomViewCallback = { view, callback ->
                onShowFullscreenView?.invoke(view, callback)
            },
            onHideCustomViewCallback = {
                onHideFullscreenView?.invoke()
            },
            onShowFileChooserCallback = { cb, params ->
                fileChooserLauncher?.invoke(cb, params) ?: false
            },
            onDialogRequest = { req ->
                _activeDialog.value = req
            }
        )

        val wv = WebViewFactory.createWebView(
            context = context,
            isPrivate = tab.isPrivate,
            desktopMode = tab.isDesktopMode,
            prefs = preferences.state.value,
            downloadEngine = downloadEngine,
            webViewClient = client,
            webChromeClient = chrome,
            onPendingDownload = { req ->
                if (preferences.state.value.askBeforeDownload) {
                    _pendingDownload.value = req
                } else {
                    downloadEngine.enqueueDownload(
                        url = req.url,
                        suggestedFileName = req.suggestedFileName,
                        mimeType = req.mimeType,
                        userAgent = req.userAgent,
                        referer = req.referer
                    )
                }
            },
            onScrollChanged = { deltaY, scrollY ->
                if (!preferences.state.value.autoHideBottomBar) return@createWebView
                if (scrollY <= 24 || deltaY < -14) {
                    _isBarCollapsed.value = false
                } else if (deltaY > 18 && scrollY > 120) {
                    _isBarCollapsed.value = true
                }
            },
            onLongPressContext = { ctxMenu ->
                _activeDialog.value = ctxMenu
            }
        )

        wv.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            _findInPage.update {
                it.copy(
                    currentMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                    totalMatches = numberOfMatches
                )
            }
        }

        webViews[tabId] = wv
        return wv
    }

    fun captureThumbnailForActiveTab() {
        val tab = activeTab ?: return
        if (tab.isStartPage) return
        val wv = webViews[tab.id] ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        runCatching {
            val scale = 0.28f
            val bmpWidth = (wv.width * scale).toInt().coerceAtLeast(120)
            val bmpHeight = (wv.height * scale).toInt().coerceAtLeast(160)
            val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            wv.draw(canvas)
            updateTab(tab.id) { it.copy(thumbnail = bitmap) }
        }
    }

    fun clearAllWebViewData(includeCookies: Boolean) {
        if (includeCookies) {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
            android.webkit.CookieManager.getInstance().flush()
        }
        android.webkit.WebStorage.getInstance().deleteAllData()
        webViews.values.forEach { it.clearCache(true) }
    }

    private fun destroyWebView(tabId: String) {
        webClients.remove(tabId)
        webViews.remove(tabId)?.let { wv ->
            wv.stopLoading()
            wv.removeAllViews()
            wv.destroy()
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) transform(it) else it }
        }
    }
}
