package com.racikode.browser.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Handler
import android.os.Looper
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
import com.racikode.browser.network.DnsOverHttpsResolver
import com.racikode.browser.video.DetectedVideo
import com.racikode.browser.video.VideoSnifferEngine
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
    private val downloadEngine: AdvancedDownloadEngine,
    private val dnsResolver: DnsOverHttpsResolver,
    private val videoSnifferEngine: VideoSnifferEngine,
    private val sharedHttpClient: okhttp3.OkHttpClient? = null
) {
    companion object {
        private const val MAX_LIVE_WEBVIEWS = 3
        private const val MAX_LIVE_WEBVIEWS_LOW_RAM = 2
        private const val MAX_CACHED_THUMBNAILS = 6
    }

    @Volatile
    private var chromiumPrewarmed = false

    /**
     * Quietly warms up Chromium WebView provider, ServiceWorker AdBlock hook & CookieManager
     * on the first UI idle frame so cold app launch has zero Chromium init stall.
     */
    fun prewarmChromiumIfIdle() {
        if (chromiumPrewarmed) return
        chromiumPrewarmed = true
        runCatching {
            WebViewFactory.initServiceWorkerAdBlock(adBlockEngine) { preferences.state.value }
            android.webkit.WebSettings.getDefaultUserAgent(context)
            android.webkit.CookieManager.getInstance()
        }
    }

    private val webViews = ConcurrentHashMap<String, WebView>()
    private val webClients = ConcurrentHashMap<String, RacikodeWebViewClient>()
    private val webViewLastUsedMs = ConcurrentHashMap<String, Long>()
    private val savedTabStates = ConcurrentHashMap<String, android.os.Bundle>()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var lastBarToggleMs: Long = 0L

    @Volatile
    private var lastNormalGroupId: String = TabGroup.DEFAULT_GROUP_ID

    @Volatile
    private var activeMediaTabId: String? = null

    @Volatile
    private var activeMediaPlaying: Boolean = false

    @Volatile
    private var activeMediaTitle: String = ""

    @Volatile
    private var activeMediaArtist: String = ""

    private val _webScrollSettledVersion = MutableStateFlow(0L)
    val webScrollSettledVersion: StateFlow<Long> = _webScrollSettledVersion.asStateFlow()

    private val _webViewRecoveryVersion = MutableStateFlow(0L)
    val webViewRecoveryVersion: StateFlow<Long> = _webViewRecoveryVersion.asStateFlow()

    // Isolated active-tab loading progress (0..100) so progress bar ticks NEVER recompose BrowserScreen or AndroidView!
    private val _activeTabProgress = MutableStateFlow(0)
    val activeTabProgress: StateFlow<Int> = _activeTabProgress.asStateFlow()

    private val scrollSettledRunnable = Runnable {
        _webScrollSettledVersion.value = _webScrollSettledVersion.value + 1L
    }

    private fun scheduleBlurRefreshAfterScroll() {
        val prefs = preferences.state.value
        if (prefs.blurMode != com.racikode.browser.data.BlurMode.REAL ||
            prefs.blurIntensity <= 0.02f ||
            prefs.selectedTheme == com.racikode.browser.ui.theme.BrowserThemeId.SPEED_MODE
        ) return
        mainHandler.removeCallbacks(scrollSettledRunnable)
        mainHandler.postDelayed(scrollSettledRunnable, 240L)
    }

    @Volatile
    private var activeMediaPositionMs: Long = 0L

    @Volatile
    private var activeMediaDurationMs: Long = 0L

    private val _tabs = MutableStateFlow<List<BrowserTab>>(emptyList())
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    private val _activeGroupId = MutableStateFlow(TabGroup.DEFAULT_GROUP_ID)
    val activeGroupId: StateFlow<String> = _activeGroupId.asStateFlow()

    val tabGroups: StateFlow<List<TabGroup>> = database.tabGroups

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
        restoreOrInitTabs()
    }

    private fun restoreOrInitTabs() {
        val validGroupIds = database.loadTabGroupsNow().map { it.id }.toHashSet()
        val restored = database.loadSavedTabs().map { tab ->
            val safeGroup = if (validGroupIds.contains(tab.groupId)) tab.groupId else TabGroup.DEFAULT_GROUP_ID
            tab.copy(
                groupId = safeGroup,
                isDesktopMode = preferences.state.value.desktopModeDefault,
                textZoom = preferences.state.value.textZoom
            )
        }

        if (restored.isNotEmpty()) {
            _tabs.value = restored
            val defaultTab = restored.firstOrNull { it.groupId == TabGroup.DEFAULT_GROUP_ID } ?: restored.first()
            _activeGroupId.value = defaultTab.groupId
            _activeTabId.value = defaultTab.id
        } else {
            createTab(groupId = TabGroup.DEFAULT_GROUP_ID, initialUrl = null, select = true)
        }
    }

    val activeTab: BrowserTab?
        get() = _tabs.value.firstOrNull { it.id == _activeTabId.value }

    fun activeGroup(): TabGroup {
        val gid = _activeGroupId.value
        return tabGroups.value.firstOrNull { it.id == gid } ?: TabGroup.DefaultGroup
    }

    fun tabsForGroup(groupId: String): List<BrowserTab> {
        return _tabs.value
            .filter { it.groupId == groupId }
            .sortedByDescending { it.isPinned }
    }

    // --- Tab Group Management ---

    fun switchToGroup(groupId: String) {
        val targetGroup = tabGroups.value.firstOrNull { it.id == groupId } ?: TabGroup.DefaultGroup
        if (!targetGroup.isPrivate) {
            lastNormalGroupId = targetGroup.id
        }
        _activeGroupId.value = targetGroup.id
        val matching = tabsForGroup(targetGroup.id)
        if (matching.isEmpty()) {
            createTab(groupId = targetGroup.id, initialUrl = null, select = true)
        } else {
            val target = matching.last()
            _activeTabId.value = target.id
            ensureRestoredTabLoaded(target)
        }
        _isBarCollapsed.value = false
        closeFindInPage()
    }

    /**
     * One-tap instant switch between Normal browsing (restoring last normal Tab Group) and Private browsing.
     */
    fun togglePrivateMode() {
        val currentlyPrivate = _activeGroupId.value == TabGroup.PRIVATE_GROUP_ID
        if (currentlyPrivate) {
            val validNormal = tabGroups.value.firstOrNull { it.id == lastNormalGroupId && !it.isPrivate }?.id
                ?: TabGroup.DEFAULT_GROUP_ID
            switchToGroup(validNormal)
        } else {
            lastNormalGroupId = _activeGroupId.value
            switchToGroup(TabGroup.PRIVATE_GROUP_ID)
        }
    }

    /**
     * Merges two tabs (via drag-and-drop in Tab Overview) into a newly created Tab Group,
     * or adds the dragged tab into the target tab's existing custom Tab Group.
     */
    fun mergeTabsIntoGroup(sourceTabId: String, targetTabId: String): TabGroup? {
        if (sourceTabId == targetTabId) return null
        val source = _tabs.value.firstOrNull { it.id == sourceTabId } ?: return null
        val target = _tabs.value.firstOrNull { it.id == targetTabId } ?: return null
        if (source.isPrivate || target.isPrivate) return null

        // If target already belongs to a custom group, move source into it
        if (target.groupId != TabGroup.DEFAULT_GROUP_ID && target.groupId != TabGroup.PRIVATE_GROUP_ID) {
            moveTabToGroup(sourceTabId, target.groupId)
            return tabGroups.value.firstOrNull { it.id == target.groupId }
        }

        val customCount = tabGroups.value.count { !it.isPrivate && !it.isDefault }
        val colorHex = TabGroup.PaletteColors[customCount % TabGroup.PaletteColors.size]
        val defaultName = buildString {
            val host = UrlUtils.extractDomain(target.url)
                .substringBefore('.')
                .replaceFirstChar { it.uppercaseChar() }
            if (host.isNotBlank() && host.length <= 14) {
                append(host)
                append(" Group")
            } else {
                append("Group ${customCount + 1}")
            }
        }
        val created = database.createTabGroup(defaultName, colorHex)
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == sourceTabId || tab.id == targetTabId) {
                    tab.copy(groupId = created.id, isPrivate = false, isPinned = false)
                } else tab
            }
        }
        lastNormalGroupId = created.id
        _activeGroupId.value = created.id
        _activeTabId.value = sourceTabId
        persistTabs()
        return created
    }

    fun cycleGroup(delta: Int) {
        val groups = tabGroups.value
        if (groups.size <= 1) return
        val idx = groups.indexOfFirst { it.id == _activeGroupId.value }.coerceAtLeast(0)
        val next = (idx + delta).coerceIn(0, groups.lastIndex)
        if (next != idx) {
            switchToGroup(groups[next].id)
        }
    }

    fun createTabGroup(
        name: String,
        colorHex: Long = TabGroup.PaletteColors.first(),
        moveCurrentGroupTabs: Boolean = false
    ): TabGroup {
        val created = database.createTabGroup(name, colorHex)
        val sourceGroupId = _activeGroupId.value
        if (moveCurrentGroupTabs && sourceGroupId != TabGroup.PRIVATE_GROUP_ID) {
            val toMove = _tabs.value.filter { it.groupId == sourceGroupId }
            if (toMove.isNotEmpty()) {
                _tabs.update { list ->
                    list.map { tab ->
                        if (tab.groupId == sourceGroupId) {
                            tab.copy(groupId = created.id, isPrivate = false)
                        } else tab
                    }
                }
                _activeGroupId.value = created.id
                _activeTabId.value = toMove.last().id
                persistTabs()
                return created
            }
        }
        switchToGroup(created.id)
        return created
    }

    /**
     * Chrome-style "Open in new tab in group":
     * - If the active tab is already inside a custom Tab Group, opens the link inside THAT same group.
     * - If the active tab is an ungrouped normal tab, creates a new Tab Group containing BOTH the
     *   current active tab AND the newly opened tab so the Bottom Tab Group Strip appears immediately!
     */
    fun openUrlInNewTabGroup(url: String, inBackground: Boolean): TabGroup {
        val current = activeTab
        if (current != null && !current.isPrivate &&
            current.groupId != TabGroup.DEFAULT_GROUP_ID &&
            current.groupId != TabGroup.PRIVATE_GROUP_ID
        ) {
            val existingGroup = tabGroups.value.firstOrNull { it.id == current.groupId }
            if (existingGroup != null) {
                createTab(
                    isPrivate = false,
                    initialUrl = url,
                    select = !inBackground,
                    groupId = existingGroup.id
                )
                return existingGroup
            }
        }

        val customCount = tabGroups.value.count { !it.isPrivate && !it.isDefault }
        val colorHex = TabGroup.PaletteColors[customCount % TabGroup.PaletteColors.size]
        val hostStem = UrlUtils.extractDomain(current?.url?.takeIf { it.isNotBlank() } ?: url)
            .substringBefore('.')
            .replaceFirstChar { it.uppercaseChar() }
        val groupName = if (hostStem.isNotBlank() && hostStem.length <= 16) {
            hostStem
        } else {
            "Group ${customCount + 1}"
        }
        val created = database.createTabGroup(groupName, colorHex)
        // Group the current normal tab into the newly created group alongside the new link tab (exact Chrome UX!)
        if (current != null && !current.isPrivate) {
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == current.id) tab.copy(groupId = created.id, isPrivate = false) else tab
                }
            }
            _activeGroupId.value = created.id
            lastNormalGroupId = created.id
        }
        createTab(
            isPrivate = false,
            initialUrl = url,
            select = !inBackground,
            groupId = created.id
        )
        if (!inBackground) {
            lastNormalGroupId = created.id
        }
        return created
    }

    fun renameTabGroup(groupId: String, newName: String) {
        database.renameTabGroup(groupId, newName)
    }

    fun updateTabGroupColor(groupId: String, colorHex: Long) {
        database.updateTabGroupColor(groupId, colorHex)
    }

    /**
     * Chrome-style Ungroup: moves every tab in the group back to normal ungrouped tabs
     * without closing them, then deletes the empty group container.
     */
    fun ungroupTabGroup(groupId: String) {
        if (groupId == TabGroup.DEFAULT_GROUP_ID || groupId == TabGroup.PRIVATE_GROUP_ID) return
        _tabs.update { list ->
            list.map { tab ->
                if (tab.groupId == groupId) {
                    tab.copy(groupId = TabGroup.DEFAULT_GROUP_ID, isPrivate = false)
                } else tab
            }
        }
        database.deleteTabGroup(groupId)
        if (_activeGroupId.value == groupId) {
            _activeGroupId.value = TabGroup.DEFAULT_GROUP_ID
            lastNormalGroupId = TabGroup.DEFAULT_GROUP_ID
        }
        persistTabs()
    }

    fun isMediaPlayingTab(tabId: String): Boolean {
        return activeMediaPlaying && activeMediaTabId == tabId
    }

    fun isActiveTabWatchingVideo(): Boolean {
        val tab = activeTab ?: return false
        if (tab.isStartPage || tab.url.isBlank()) return false
        return isMediaPlayingTab(tab.id) ||
            com.racikode.browser.video.YouTubeVideoExtractor.isYouTubeWatchUrl(tab.url)
    }

    fun setActiveVideoFullscreen(enter: Boolean) {
        val tab = activeTab ?: return
        if (tab.isStartPage) return
        val js = if (enter) WebScripts.VIDEO_ENTER_FULLSCREEN_JS else WebScripts.VIDEO_EXIT_FULLSCREEN_JS
        mainHandler.post {
            webViews[tab.id]?.evaluateJavascript(js, null)
        }
    }

    fun isWebViewProtectedFromDetach(view: View): Boolean {
        val mediaId = activeMediaTabId ?: nativeHandoffTabId ?: return false
        return (activeMediaPlaying || nativeHandoffInProgress) && webViews[mediaId] === view
    }

    fun deleteTabGroup(groupId: String) {
        if (groupId == TabGroup.DEFAULT_GROUP_ID || groupId == TabGroup.PRIVATE_GROUP_ID) return
        val toClose = _tabs.value.filter { it.groupId == groupId }
        toClose.forEach {
            destroyWebView(it.id)
            adBlockEngine.resetTabCount(it.id)
        }
        _tabs.update { list -> list.filterNot { it.groupId == groupId } }
        database.deleteTabGroup(groupId)
        if (_activeGroupId.value == groupId) {
            switchToGroup(TabGroup.DEFAULT_GROUP_ID)
        }
        persistTabs()
    }

    fun moveTabToGroup(tabId: String, targetGroupId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.groupId == targetGroupId) return
        val targetIsPrivate = targetGroupId == TabGroup.PRIVATE_GROUP_ID
        val oldGroupId = tab.groupId

        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(groupId = targetGroupId, isPrivate = targetIsPrivate, isPinned = false)
                } else it
            }
        }

        if (_activeTabId.value == tabId) {
            val remainingOld = tabsForGroup(oldGroupId)
            if (remainingOld.isNotEmpty()) {
                _activeTabId.value = remainingOld.last().id
            } else {
                switchToGroup(targetGroupId)
            }
        }
        persistTabs()
    }

    fun togglePinTab(tabId: String) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isPinned = !it.isPinned) else it }
        }
        persistTabs()
    }

    fun duplicateTab(tabId: String) {
        val orig = _tabs.value.firstOrNull { it.id == tabId } ?: return
        createTab(
            groupId = orig.groupId,
            initialUrl = orig.url.takeIf { it.isNotBlank() && !orig.isStartPage },
            select = true
        )
    }

    fun closeOtherTabsInGroup(keepTabId: String) {
        val keep = _tabs.value.firstOrNull { it.id == keepTabId } ?: return
        val others = _tabs.value.filter { it.groupId == keep.groupId && it.id != keepTabId && !it.isPinned }
        others.forEach {
            destroyWebView(it.id)
            adBlockEngine.resetTabCount(it.id)
        }
        val otherIds = others.map { it.id }.toHashSet()
        _tabs.update { list -> list.filterNot { otherIds.contains(it.id) } }
        _activeTabId.value = keepTabId
        persistTabs()
    }

    fun closeAllTabsInGroup(groupId: String) {
        val toClose = _tabs.value.filter { it.groupId == groupId }
        toClose.forEach {
            destroyWebView(it.id)
            adBlockEngine.resetTabCount(it.id)
        }
        _tabs.update { list -> list.filterNot { it.groupId == groupId } }
        if (_activeGroupId.value == groupId) {
            createTab(groupId = groupId, initialUrl = null, select = true)
        }
        persistTabs()
    }

    // --- Core Tab Operations ---

    fun createTab(
        isPrivate: Boolean = _activeGroupId.value == TabGroup.PRIVATE_GROUP_ID,
        initialUrl: String? = null,
        select: Boolean = true,
        groupId: String = if (isPrivate) TabGroup.PRIVATE_GROUP_ID else _activeGroupId.value.takeUnless { it == TabGroup.PRIVATE_GROUP_ID } ?: TabGroup.DEFAULT_GROUP_ID
    ): BrowserTab {
        val effectivePrivate = groupId == TabGroup.PRIVATE_GROUP_ID || isPrivate
        val effectiveGroupId = if (effectivePrivate) TabGroup.PRIVATE_GROUP_ID else groupId
        val id = UUID.randomUUID().toString()
        val hasUrl = !initialUrl.isNullOrBlank()
        val tab = BrowserTab(
            id = id,
            groupId = effectiveGroupId,
            title = if (hasUrl) UrlUtils.formatDisplayHost(initialUrl) else if (effectivePrivate) "Private Browsing" else "Start Page",
            url = initialUrl.orEmpty(),
            isPrivate = effectivePrivate,
            isDesktopMode = preferences.state.value.desktopModeDefault,
            textZoom = preferences.state.value.textZoom,
            isStartPage = !hasUrl
        )
        _tabs.update { it + tab }
        if (select) {
            _activeGroupId.value = effectiveGroupId
            _activeTabId.value = id
            _isBarCollapsed.value = false
        }
        if (hasUrl && initialUrl != null) {
            loadInTab(id, initialUrl)
        } else {
            persistTabs()
        }
        return tab
    }

    fun selectTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeGroupId.value = target.groupId
        _activeTabId.value = tabId
        _activeTabProgress.value = if (target.isLoading) 30 else 0
        _isBarCollapsed.value = false
        closeFindInPage()
        ensureRestoredTabLoaded(target)
        // Boost foreground tab CPU/GPU renderer priority & demote idle non-media background tabs safely
        webViews.forEach { (id, wv) ->
            runCatching {
                if (id == tabId || isMediaPlayingTab(id)) {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                    wv.onResume()
                    wv.resumeTimers()
                } else {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                }
            }
        }
    }

    fun restoreClosedTab(closed: BrowserTab) {
        createTab(
            isPrivate = closed.isPrivate,
            initialUrl = closed.url.takeIf { it.isNotBlank() && !closed.isStartPage },
            select = true,
            groupId = closed.groupId
        )
    }

    fun translateActivePage(targetLang: String = "id") {
        val tab = activeTab ?: return
        if (tab.isStartPage || tab.url.isBlank()) return
        if (!tab.url.startsWith("http://", ignoreCase = true) && !tab.url.startsWith("https://", ignoreCase = true)) return
        if (tab.url.contains("translate.goog", ignoreCase = true) || tab.url.contains("translate.google.com/translate", ignoreCase = true)) {
            return
        }
        val encoded = android.net.Uri.encode(tab.url)
        val translateUrl = "https://translate.google.com/translate?sl=auto&tl=$targetLang&u=$encoded"
        loadInTab(tab.id, translateUrl)
    }

    fun switchAdjacentTab(directionDelta: Int) {
        val list = tabsForGroup(_activeGroupId.value)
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

        val groupTabs = remaining.filter { it.groupId == target.groupId }
        if (_activeTabId.value == tabId) {
            if (groupTabs.isNotEmpty()) {
                val nextTab = groupTabs.last()
                _activeTabId.value = nextTab.id
                ensureRestoredTabLoaded(nextTab)
            } else {
                createTab(groupId = target.groupId, initialUrl = null, select = true)
            }
        }
        persistTabs()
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
        val wv = getOrCreateWebView(tabId, autoLoadInitialUrl = false)
        webClients[tabId]?.currentPageUrl = upgradedUrl
        val headers = WebViewFactory.darkWebHeaders(prefs)
        runCatching {
            if (headers.isNotEmpty()) wv.loadUrl(upgradedUrl, headers) else wv.loadUrl(upgradedUrl)
        }
        persistTabs()
    }

    fun showStartPageForActive() {
        val tab = activeTab ?: return
        _isBarCollapsed.value = false
        videoSnifferEngine.clearTab(tab.id)
        updateTab(tab.id) {
            it.copy(
                isStartPage = true,
                title = if (it.isPrivate) "Private Browsing" else "Start Page",
                url = "",
                isLoading = false,
                progress = 0
            )
        }
        persistTabs()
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
            webClients[tab.id]?.currentUserAgent = wv.settings.userAgentString
            if (!tab.isStartPage) wv.reload()
        }
    }

    fun scanActiveTabForVideos() {
        val tab = activeTab ?: return
        if (tab.isStartPage) return
        val wv = webViews[tab.id] ?: return
        val client = webClients[tab.id]
        val liveUrl = wv.url?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: client?.currentPageUrl?.takeIf { it.isNotBlank() }
            ?: tab.url
        if (liveUrl.isBlank()) return
        if (liveUrl != tab.url) {
            client?.currentPageUrl = liveUrl
            updateTab(tab.id) { it.copy(url = liveUrl) }
        }
        videoSnifferEngine.markTabScanning(tab.id, true)
        // Drain lightweight on-demand media URLs buffered during page playback into VideoSnifferEngine
        client?.drainBufferedMediaRequests()?.forEach { req ->
            runCatching {
                videoSnifferEngine.onNetworkRequest(
                    tabId = tab.id,
                    pageUrl = liveUrl,
                    pageTitle = req.pageTitle.ifBlank { tab.title },
                    requestUrl = req.requestUrl,
                    acceptHeader = req.acceptHeader,
                    referer = req.referer,
                    userAgent = req.userAgent
                )
            }
        }
        videoSnifferEngine.triggerYouTubeExtractionIfApplicable(tab.id, liveUrl, forceRefresh = true)
        videoSnifferEngine.probeTabVideos(tab.id)
        mainHandler.post {
            runCatching { wv.evaluateJavascript(WebScripts.VIDEO_DEEP_SCAN_JS, null) }
        }
    }

    fun downloadDetectedVideo(video: DetectedVideo, confirmFirst: Boolean = false) {
        val ua = video.userAgent.ifBlank {
            webClients[video.tabId]?.currentUserAgent ?: WebViewFactory.MOBILE_USER_AGENT
        }
        // Preserve empty referer for InnerTube YouTube streams (non-empty referer triggers HTTP 403!)
        val isInnerTube = video.userAgent.startsWith("com.google.", ignoreCase = true)
        val referer = if (isInnerTube) "" else video.referer.ifBlank { video.pageUrl }
        if (confirmFirst) {
            _pendingDownload.value = PendingDownloadRequest(
                url = video.url,
                suggestedFileName = video.fileName,
                mimeType = video.mimeType,
                contentLength = video.sizeBytes,
                userAgent = ua,
                referer = referer,
                audioUrl = video.audioUrl
            )
        } else {
            downloadEngine.enqueueDownload(
                url = video.url,
                suggestedFileName = video.fileName,
                mimeType = video.mimeType,
                userAgent = ua,
                referer = referer,
                audioUrl = video.audioUrl
            )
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

    fun onMediaStateReported(
        tabId: String,
        isPlaying: Boolean,
        title: String,
        artist: String,
        positionMs: Long,
        durationMs: Long
    ) {
        if (isPlaying) {
            activeMediaTabId = tabId
            activeMediaPlaying = true
            val fallbackTitle = _tabs.value.firstOrNull { it.id == tabId }?.title.orEmpty()
            activeMediaTitle = title.ifBlank { fallbackTitle.ifBlank { "BrowserGuweh Media" } }
            activeMediaArtist = artist.ifBlank { "Playing in background" }
            if (positionMs >= 0L) activeMediaPositionMs = positionMs
            if (durationMs > 0L) activeMediaDurationMs = durationMs
            val safeTitle = activeMediaTitle
            val safeArtist = activeMediaArtist
            val pos = activeMediaPositionMs
            val dur = activeMediaDurationMs
            mainHandler.post {
                if (MediaPlaybackService.isNativeAudioActive()) return@post
                MediaPlaybackService.updatePlayback(
                    context = context,
                    title = safeTitle,
                    artist = safeArtist,
                    isPlaying = true,
                    positionMs = pos,
                    durationMs = dur
                )
            }
        } else if (activeMediaTabId == tabId) {
            // Never let a WebView pause event during Native ExoPlayer handoff clobber activeMediaPlaying!
            if ((nativeHandoffInProgress && nativeHandoffTabId == tabId) || MediaPlaybackService.isNativeAudioActive()) {
                return
            }
            activeMediaPlaying = false
            if (positionMs >= 0L) activeMediaPositionMs = positionMs
            if (durationMs > 0L) activeMediaDurationMs = durationMs
            val safeTitle = activeMediaTitle.ifBlank { "BrowserGuweh Media" }
            val pos = activeMediaPositionMs
            val dur = activeMediaDurationMs
            mainHandler.post {
                if (MediaPlaybackService.isNativeAudioActive()) return@post
                if (preferences.state.value.backgroundMediaPlayback) {
                    MediaPlaybackService.updatePlayback(
                        context = context,
                        title = safeTitle,
                        artist = "Paused",
                        isPlaying = false,
                        positionMs = pos,
                        durationMs = dur
                    )
                } else {
                    MediaPlaybackService.stop(context)
                }
            }
        }
    }

    fun playBackgroundMedia() {
        val targetId = activeMediaTabId ?: _activeTabId.value ?: return
        activeMediaPlaying = true
        mainHandler.post {
            webViews[targetId]?.let { wv ->
                wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                wv.onResume()
                wv.resumeTimers()
                wv.evaluateJavascript(WebScripts.MEDIA_PLAY_JS, null)
            }
        }
    }

    fun pauseBackgroundMedia() {
        val targetId = activeMediaTabId ?: _activeTabId.value ?: return
        activeMediaPlaying = false
        mainHandler.post {
            webViews[targetId]?.evaluateJavascript(WebScripts.MEDIA_PAUSE_ALL_JS, null)
        }
    }

    fun toggleBackgroundMediaPlayPause() {
        val targetId = activeMediaTabId ?: _activeTabId.value ?: return
        mainHandler.post {
            webViews[targetId]?.evaluateJavascript(WebScripts.MEDIA_PLAY_PAUSE_TOGGLE_JS, null)
        }
    }

    fun seekBackgroundMedia(deltaSeconds: Int) {
        val targetId = activeMediaTabId ?: _activeTabId.value ?: return
        mainHandler.post {
            webViews[targetId]?.evaluateJavascript(WebScripts.buildMediaSeekJs(deltaSeconds), null)
        }
    }

    fun seekToBackgroundMedia(positionMs: Long) {
        val targetId = activeMediaTabId ?: _activeTabId.value ?: return
        activeMediaPositionMs = positionMs.coerceAtLeast(0L)
        val seconds = activeMediaPositionMs / 1000.0
        mainHandler.post {
            webViews[targetId]?.evaluateJavascript(WebScripts.buildMediaSeekToJs(seconds), null)
        }
    }

    fun stopBackgroundMedia() {
        val targetId = activeMediaTabId
        activeMediaPlaying = false
        activeMediaTabId = null
        nativeHandoffInProgress = false
        nativeHandoffTabId = null
        cancelSnapshotWatchdog()
        mainHandler.post {
            if (targetId != null) {
                webViews[targetId]?.evaluateJavascript(WebScripts.MEDIA_PAUSE_ALL_JS, null)
            } else {
                webViews.values.forEach { it.evaluateJavascript(WebScripts.MEDIA_PAUSE_ALL_JS, null) }
            }
        }
        MediaPlaybackService.stop(context)
    }

    @Volatile
    private var appInBackground: Boolean = false

    @Volatile
    private var nativeHandoffInProgress: Boolean = false

    @Volatile
    private var nativeHandoffTabId: String? = null

    private var snapshotWatchdogRunnable: Runnable? = null

    private fun cancelSnapshotWatchdog() {
        snapshotWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        snapshotWatchdogRunnable = null
    }

    private fun resolveLiveTabUrl(tab: BrowserTab?): String {
        if (tab == null || tab.isStartPage) return ""
        val wvUrl = runCatching { webViews[tab.id]?.url }.getOrNull()
        if (!wvUrl.isNullOrBlank() && (wvUrl.startsWith("http://", true) || wvUrl.startsWith("https://", true))) {
            return wvUrl
        }
        val clientUrl = webClients[tab.id]?.currentPageUrl
        if (!clientUrl.isNullOrBlank()) return clientUrl
        return tab.url
    }

    /**
     * Called synchronously from MainActivity.onUserLeaveHint() while the Activity is STILL 100% foreground.
     * Ensures MediaPlaybackService is promoted to Foreground Service BEFORE Android puts the app in background,
     * eliminating Android 12-15 ForegroundServiceStartNotAllowedException on YouTube background handoff!
     */
    fun prepareBackgroundMediaBeforeLeave() {
        val prefs = preferences.state.value
        if (!prefs.backgroundMediaPlayback) return
        val curActive = activeTab
        val keepTabId = if (activeMediaPlaying) (activeMediaTabId ?: curActive?.id) else curActive?.id
        val keepTab = keepTabId?.let { id -> _tabs.value.firstOrNull { it.id == id } } ?: curActive
        val keepLiveUrl = resolveLiveTabUrl(keepTab)
        val ytVideoId = com.racikode.browser.video.YouTubeVideoExtractor.extractVideoId(keepLiveUrl)
        if (!activeMediaPlaying && ytVideoId == null) return

        if (activeMediaPlaying && !MediaPlaybackService.isRunningInForeground()) {
            val title = activeMediaTitle.ifBlank { keepTab?.title?.ifBlank { "YouTube" } ?: "BrowserGuweh Media" }
            val artist = activeMediaArtist.ifBlank { UrlUtils.formatDisplayHost(keepLiveUrl) }
            MediaPlaybackService.updatePlayback(
                context = context,
                title = title,
                artist = artist,
                isPlaying = true,
                positionMs = activeMediaPositionMs,
                durationMs = activeMediaDurationMs
            )
        }
    }

    fun onAppBackgrounded() {
        appInBackground = true
        cancelSnapshotWatchdog()
        val prefs = preferences.state.value
        val curActive = activeTab
        val keepTabId = if (activeMediaPlaying) (activeMediaTabId ?: curActive?.id) else curActive?.id
        val keepTab = keepTabId?.let { id -> _tabs.value.firstOrNull { it.id == id } } ?: curActive
        val keepLiveUrl = resolveLiveTabUrl(keepTab)
        val ytVideoId = if (keepTab != null && !keepTab.isStartPage) {
            com.racikode.browser.video.YouTubeVideoExtractor.extractVideoId(keepLiveUrl)
        } else null

        if (!prefs.backgroundMediaPlayback || (!activeMediaPlaying && ytVideoId == null)) {
            // Pause all WebViews cleanly for minimum battery & RAM usage
            nativeHandoffInProgress = false
            nativeHandoffTabId = null
            webViews.values.forEach { wv ->
                runCatching {
                    wv.evaluateJavascript("window.__bgAppInBackground = true;", null)
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                    wv.onPause()
                }
            }
            MediaPlaybackService.stop(context)
            return
        }

        // Pause all OTHER non-media tabs immediately while keeping the media tab alive
        webViews.forEach { (id, wv) ->
            runCatching {
                wv.evaluateJavascript("window.__bgAppInBackground = true;", null)
                if (id == keepTabId) {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                    wv.onResume()
                    wv.resumeTimers()
                } else {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                    wv.onPause()
                }
            }
        }

        // CRITICAL: Synchronously ensure MediaPlaybackService is running in foreground BEFORE onStop() returns!
        // This guarantees Android 12-15 never throws ForegroundServiceStartNotAllowedException during async handoff
        // AND keeps WebView wake locks active immediately if Native ExoPlayer falls back.
        if (activeMediaPlaying) {
            val title = activeMediaTitle.ifBlank { keepTab?.title?.ifBlank { "BrowserGuweh Media" } ?: "BrowserGuweh Media" }
            val artist = activeMediaArtist.ifBlank { UrlUtils.formatDisplayHost(keepLiveUrl) }
            MediaPlaybackService.updatePlayback(
                context = context,
                title = title,
                artist = artist,
                isPlaying = true,
                positionMs = activeMediaPositionMs,
                durationMs = activeMediaDurationMs
            )
        }

        // LEVEL-1 NATIVE YOUTUBE AUDIO HANDOFF (AndroidX Media3 ExoPlayer):
        // Query exact playback timestamp from YouTube <video>; if playing, pre-buffer audio-only ExoPlayer
        // inside MediaPlaybackService WITHOUT stealing AudioFocus until STATE_READY, then pause WebView cleanly!
        if (prefs.nativeYoutubeBgAudio && ytVideoId != null && keepTab != null) {
            val targetWv = webViews[keepTab.id]
            if (targetWv != null) {
                nativeHandoffInProgress = true
                nativeHandoffTabId = keepTab.id
                val dispatched = java.util.concurrent.atomic.AtomicBoolean(false)

                val launchNativeHandoff = { resolvedVidId: String, posMs: Long, durMs: Long, title: String, artist: String ->
                    if (appInBackground && dispatched.compareAndSet(false, true)) {
                        cancelSnapshotWatchdog()
                        activeMediaTabId = keepTab.id
                        activeMediaPlaying = true
                        activeMediaPositionMs = posMs
                        activeMediaDurationMs = durMs
                        activeMediaTitle = title
                        activeMediaArtist = artist

                        MediaPlaybackService.startNativeYouTubeAudio(
                            context = context,
                            tabId = keepTab.id,
                            videoId = resolvedVidId,
                            positionMs = posMs,
                            durationMs = durMs,
                            title = title,
                            artist = artist
                        )
                    }
                }

                // Watchdog: if Chromium JS IPC is delayed on instant screen-lock while audio is already playing,
                // start native handoff directly from cached metadata after 650ms so playback never stalls!
                val watchdog = Runnable {
                    if (appInBackground && activeMediaPlaying && !dispatched.get()) {
                        val title = activeMediaTitle.ifBlank { keepTab.title.ifBlank { "YouTube Audio" } }
                        val artist = activeMediaArtist.ifBlank { "YouTube" }
                        launchNativeHandoff(ytVideoId, activeMediaPositionMs, activeMediaDurationMs, title, artist)
                    }
                }
                snapshotWatchdogRunnable = watchdog
                mainHandler.postDelayed(watchdog, 650L)

                val evalOk = runCatching {
                    targetWv.evaluateJavascript(WebScripts.YOUTUBE_SNAPSHOT_PLAYBACK_JS) { raw ->
                        if (!appInBackground || dispatched.get()) return@evaluateJavascript
                        cancelSnapshotWatchdog()
                        val parsed = parseJsJsonString(raw)
                        val isVideoPlaying = parsed?.optBoolean("playing", false) == true || activeMediaPlaying
                        if (!isVideoPlaying) {
                            // User genuinely had video paused — pause WebView cleanly too (0% background CPU!)
                            nativeHandoffInProgress = false
                            nativeHandoffTabId = null
                            runCatching {
                                targetWv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                                targetWv.onPause()
                            }
                            MediaPlaybackService.stop(context)
                            return@evaluateJavascript
                        }
                        val snapUrl = parsed?.optString("url").orEmpty()
                        val resolvedVidId = com.racikode.browser.video.YouTubeVideoExtractor.extractVideoId(snapUrl)
                            ?: ytVideoId
                        val posMs = parsed?.optLong("posMs", activeMediaPositionMs)?.coerceAtLeast(0L)
                            ?: activeMediaPositionMs
                        val durMs = parsed?.optLong("durMs", activeMediaDurationMs)?.coerceAtLeast(0L)
                            ?: activeMediaDurationMs
                        val title = parsed?.optString("title")?.takeIf { it.isNotBlank() }
                            ?: activeMediaTitle.ifBlank { keepTab.title.ifBlank { "YouTube Audio" } }
                        val artist = parsed?.optString("artist")?.takeIf { it.isNotBlank() }
                            ?: activeMediaArtist.ifBlank { "YouTube" }

                        launchNativeHandoff(resolvedVidId, posMs, durMs, title, artist)
                    }
                    true
                }.getOrDefault(false)

                if (!evalOk && activeMediaPlaying) {
                    val title = activeMediaTitle.ifBlank { keepTab.title.ifBlank { "YouTube Audio" } }
                    val artist = activeMediaArtist.ifBlank { "YouTube" }
                    launchNativeHandoff(ytVideoId, activeMediaPositionMs, activeMediaDurationMs, title, artist)
                }
                return
            }
        }
    }

    /**
     * Called by MediaPlaybackService once Native ExoPlayer YouTube audio either starts playing
     * (we immediately pause WebView so it uses 0% CPU/GPU while screen is off!) or falls back to WebView.
     */
    fun onNativeAudioHandoffResult(tabId: String, started: Boolean) {
        mainHandler.post {
            nativeHandoffInProgress = false
            if (!appInBackground) return@post
            val wv = webViews[tabId] ?: return@post
            if (started) {
                runCatching {
                    wv.evaluateJavascript("window.__bgNativeAudioHandoff = true;${WebScripts.MEDIA_PAUSE_ALL_JS}", null)
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                    wv.onPause()
                }
            } else {
                // Bulletproof fallback: ALWAYS keep/resume WebView audio running with notification controls!
                nativeHandoffTabId = null
                activeMediaTabId = tabId
                activeMediaPlaying = true
                runCatching {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                    wv.onResume()
                    wv.resumeTimers()
                    wv.evaluateJavascript(WebScripts.MEDIA_ENSURE_PLAYING_JS, null)
                }
                val tab = _tabs.value.firstOrNull { it.id == tabId }
                MediaPlaybackService.updatePlayback(
                    context = context,
                    title = activeMediaTitle.ifBlank { tab?.title ?: "YouTube" },
                    artist = activeMediaArtist.ifBlank { "YouTube" },
                    isPlaying = true,
                    positionMs = activeMediaPositionMs,
                    durationMs = activeMediaDurationMs
                )
            }
        }
    }

    private fun parseJsJsonString(raw: String?): org.json.JSONObject? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            val unwrapped = org.json.JSONTokener(raw).nextValue()
            when (unwrapped) {
                is String -> if (unwrapped.isNotBlank()) org.json.JSONObject(unwrapped) else null
                is org.json.JSONObject -> unwrapped
                else -> null
            }
        }.getOrNull()
    }

    fun onAppForegrounded() {
        appInBackground = false
        cancelSnapshotWatchdog()
        nativeHandoffInProgress = false
        nativeHandoffTabId = null
        val nativeSync = MediaPlaybackService.consumeNativeAudioSyncAndStop()
        val activeId = _activeTabId.value
        webViews.forEach { (id, wv) ->
            if (id == activeId || (activeMediaPlaying && id == activeMediaTabId) || (nativeSync != null && id == nativeSync.tabId)) {
                runCatching {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                    wv.onResume()
                    wv.resumeTimers()
                    wv.evaluateJavascript(
                        "window.__bgAppInBackground = false; window.__bgNativeAudioHandoff = false; if (typeof window.__bgResetMediaKey === 'function') window.__bgResetMediaKey();",
                        null
                    )
                }
            }
        }

        if (nativeSync != null) {
            activeMediaTabId = nativeSync.tabId
            activeMediaPlaying = nativeSync.wasPlaying
            activeMediaPositionMs = nativeSync.positionMs
            val targetWv = webViews[nativeSync.tabId]
            if (targetWv != null) {
                if (nativeSync.changedVideo && nativeSync.videoId.length == 11) {
                    val sec = (nativeSync.positionMs / 1000L).coerceAtLeast(0L)
                    val nextUrl = "https://m.youtube.com/watch?v=${nativeSync.videoId}&t=${sec}s"
                    loadInTab(nativeSync.tabId, nextUrl)
                } else {
                    mainHandler.postDelayed({
                        runCatching {
                            targetWv.evaluateJavascript(
                                WebScripts.buildYoutubeSyncResumeJs(nativeSync.positionMs, nativeSync.wasPlaying),
                                null
                            )
                        }
                    }, 180L)
                }
            }
            return
        }

        if (!activeMediaPlaying) {
            MediaPlaybackService.stop(context)
        }
        // If returning to a paused YouTube video whose stream expired or hit a decoder error in background,
        // seamlessly recover playback at the exact saved timestamp.
        val current = activeTab
        if (current != null && !current.isStartPage &&
            (current.url.contains("youtube.com", ignoreCase = true) ||
                current.url.contains("youtu.be", ignoreCase = true))
        ) {
            val targetId = current.id
            mainHandler.postDelayed({
                if (_activeTabId.value == targetId) {
                    runCatching {
                        webViews[targetId]?.evaluateJavascript(WebScripts.YOUTUBE_FOREGROUND_RECOVERY_JS, null)
                    }
                }
            }, 450L)
        }
    }

    fun applyPreferencesToActiveWebViews() {
        val prefs = preferences.state.value
        val preferNativeDark = WebViewFactory.shouldPreferNativeDarkWeb(prefs)
        WebViewFactory.syncYoutubeDarkCookie(preferNativeDark)
        val forceDarkJs = WebScripts.buildForceDarkScript(
            enabled = prefs.forceDarkWeb,
            preferNativeDark = preferNativeDark
        )
        val hijackFlagJs = "window.__bgVideoHijackShield = ${if (prefs.shieldsEnabled && prefs.blockVideoClickHijack) "true" else "false"};"
        _tabs.value.forEach { tab ->
            webViews[tab.id]?.let { wv ->
                WebViewFactory.configureSettings(wv, tab.isDesktopMode, prefs, tab.isPrivate)
                if (!tab.isStartPage) {
                    wv.evaluateJavascript(forceDarkJs, null)
                    wv.evaluateJavascript(hijackFlagJs, null)
                    if (prefs.backgroundMediaPlayback) {
                        wv.evaluateJavascript(WebScripts.BACKGROUND_MEDIA_SCRIPT, null)
                    }
                }
            }
        }
        if (!prefs.backgroundMediaPlayback) {
            MediaPlaybackService.stop(context)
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

    fun getOrCreateWebView(tabId: String, autoLoadInitialUrl: Boolean = true): WebView {
        webViewLastUsedMs[tabId] = System.currentTimeMillis()
        webViews[tabId]?.let { return it }
        evictOldestIdleWebViewsIfNeeded(keepTabId = tabId)
        val tab = _tabs.value.firstOrNull { it.id == tabId }
            ?: BrowserTab(id = tabId, isStartPage = true)

        val client = RacikodeWebViewClient(
            tabId = tabId,
            context = context,
            adBlockEngine = adBlockEngine,
            database = database,
            dnsResolver = dnsResolver,
            videoSnifferEngine = videoSnifferEngine,
            preferencesProvider = { preferences.state.value },
            isPrivate = tab.isPrivate,
            onPageStartedCallback = { url ->
                adBlockEngine.resetTabCount(tabId)
                if (tabId == _activeTabId.value) _activeTabProgress.value = 10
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
                if (tabId == _activeTabId.value) _activeTabProgress.value = 100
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
                persistTabs()
            },
            onUrlChangedCallback = { url, canBack, canFwd ->
                updateTab(tabId) {
                    if (it.url == url && it.canGoBack == canBack && it.canGoForward == canFwd) it
                    else it.copy(url = url, isStartPage = false, canGoBack = canBack, canGoForward = canFwd)
                }
            },
            onRenderProcessGoneCallback = { deadTabId ->
                handleRenderProcessGone(deadTabId)
            },
            onSslErrorDialog = { warning ->
                _activeDialog.value = warning
            },
            onExternalAppDialog = { prompt ->
                _activeDialog.value = prompt
            },
            baseHttpClient = sharedHttpClient
        )
        webClients[tabId] = client

        val chrome = RacikodeWebChromeClient(
            tabId = tabId,
            adBlockEngine = adBlockEngine,
            preferencesProvider = { preferences.state.value },
            currentUrlProvider = { client.currentPageUrl },
            onProgressChangedCallback = { progress ->
                if (tabId == _activeTabId.value) {
                    _activeTabProgress.value = progress
                }
                val loadingNow = progress in 1..99
                val curTab = _tabs.value.firstOrNull { it.id == tabId }
                if (curTab != null && curTab.isLoading != loadingNow) {
                    updateTab(tabId) { it.copy(isLoading = loadingNow, progress = if (loadingNow) progress else 100) }
                }
            },
            onTitleChangedCallback = { title ->
                client.currentPageTitle = title
                updateTab(tabId) { it.copy(title = title) }
            },
            onFaviconChangedCallback = { icon ->
                updateTab(tabId) { it.copy(favicon = icon) }
            },
            onOpenNewTabUrl = { newUrl ->
                createTab(groupId = tab.groupId, isPrivate = tab.isPrivate, initialUrl = newUrl, select = true)
            },
            onExternalAppUrl = { extUrl ->
                client.handleExternalAppUrl(webViews[tabId], extUrl)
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
            tabId = tabId,
            isPrivate = tab.isPrivate,
            desktopMode = tab.isDesktopMode,
            prefs = preferences.state.value,
            preferencesProvider = { preferences.state.value },
            isTabActivelyPlaying = {
                val liveUrl = runCatching { webViews[tabId]?.url }.getOrNull()
                    ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                    ?: client.currentPageUrl
                ((activeMediaPlaying || nativeHandoffInProgress) &&
                    (activeMediaTabId == tabId || nativeHandoffTabId == tabId)) ||
                    (tabId == _activeTabId.value &&
                        com.racikode.browser.video.YouTubeVideoExtractor.isYouTubeWatchUrl(liveUrl))
            },
            downloadEngine = downloadEngine,
            webViewClient = client,
            webChromeClient = chrome,
            onMediaStateChanged = { id, playing, title, artist, posMs, durMs ->
                onMediaStateReported(id, playing, title, artist, posMs, durMs)
            },
            onVideosDiscovered = { id, pageUrl, pageTitle, jsonPayload, ua ->
                val resolvedUrl = pageUrl.ifBlank { client.currentPageUrl }
                if (resolvedUrl.startsWith("http://", true) || resolvedUrl.startsWith("https://", true)) {
                    if (client.currentPageUrl != resolvedUrl) {
                        client.currentPageUrl = resolvedUrl
                        updateTab(id) { if (it.url == resolvedUrl) it else it.copy(url = resolvedUrl) }
                    }
                }
                videoSnifferEngine.onDomVideosDiscovered(
                    tabId = id,
                    pageUrl = resolvedUrl,
                    pageTitle = pageTitle.ifBlank { client.currentPageTitle },
                    jsonPayload = jsonPayload,
                    userAgent = ua
                )
            },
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
            onScrollChanged = { deltaY, scrollY, atBottom ->
                if (tabId == _activeTabId.value) {
                    scheduleBlurRefreshAfterScroll()
                }
                if (!preferences.state.value.autoHideBottomBar) return@createWebView
                val now = System.currentTimeMillis()
                // Debounce rapid flips and ignore bounce deltas at the very bottom of the document
                if (now - lastBarToggleMs < 380L) return@createWebView
                if (scrollY <= 24) {
                    if (_isBarCollapsed.value) {
                        _isBarCollapsed.value = false
                        lastBarToggleMs = now
                    }
                } else if (!atBottom && deltaY < -28) {
                    if (_isBarCollapsed.value) {
                        _isBarCollapsed.value = false
                        lastBarToggleMs = now
                    }
                } else if (!atBottom && deltaY > 28 && scrollY > 140) {
                    if (!_isBarCollapsed.value) {
                        _isBarCollapsed.value = true
                        lastBarToggleMs = now
                    }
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
        val restoredState = savedTabStates.remove(tabId)
        if (autoLoadInitialUrl) {
            val headers = WebViewFactory.darkWebHeaders(preferences.state.value)
            if (restoredState != null) {
                client.currentPageUrl = tab.url
                val restored = runCatching { wv.restoreState(restoredState) != null }.getOrDefault(false)
                if (!restored && !tab.isStartPage && tab.url.isNotBlank()) {
                    runCatching {
                        if (headers.isNotEmpty()) wv.loadUrl(tab.url, headers) else wv.loadUrl(tab.url)
                    }
                }
            } else if (!tab.isStartPage && tab.url.isNotBlank()) {
                client.currentPageUrl = tab.url
                runCatching {
                    if (headers.isNotEmpty()) wv.loadUrl(tab.url, headers) else wv.loadUrl(tab.url)
                }
            }
        }
        return wv
    }

    private fun handleRenderProcessGone(tabId: String) {
        destroyWebView(tabId, clearVideos = false, clearSavedState = true)
        updateTab(tabId) { it.copy(isLoading = false, progress = 0) }
        // Trigger UI re-attachment & clean reload if the dead renderer belonged to the active tab
        if (_activeTabId.value == tabId) {
            _webViewRecoveryVersion.value = _webViewRecoveryVersion.value + 1L
        }
    }

    fun getActiveWebViewIfCreated(): WebView? = webViews[_activeTabId.value]

    fun trimThumbnailsForSpeedMode() {
        _tabs.update { list -> list.map { if (it.thumbnail != null) it.copy(thumbnail = null) else it } }
        val activeId = _activeTabId.value
        hibernateIdleWebViews(keepTabId = activeId, maxKeep = MAX_LIVE_WEBVIEWS_LOW_RAM)
    }

    /**
     * Responds to Android OS memory pressure by immediately freeing thumbnail bitmaps and
     * hibernating idle background WebViews (preserving back/forward history in lightweight Bundles).
     */
    fun onTrimMemory(level: Int) {
        mainHandler.post {
            _tabs.update { list -> list.map { if (it.thumbnail != null) it.copy(thumbnail = null) else it } }
            val activeId = _activeTabId.value
            val maxKeep = if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) 1 else MAX_LIVE_WEBVIEWS_LOW_RAM
            hibernateIdleWebViews(keepTabId = activeId, maxKeep = maxKeep)
            if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
                savedTabStates.clear()
            }
        }
    }

    @Volatile
    private var lastThumbTabId: String? = null

    @Volatile
    private var lastThumbUrl: String? = null

    @Volatile
    private var lastThumbMs: Long = 0L

    private val persistExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "BrowserGuwehTabPersist").apply { isDaemon = true }
    }

    private val persistTabsRunnable = Runnable {
        val snapshot = _tabs.value
        persistExecutor.execute {
            runCatching { database.saveOpenTabsSnapshot(snapshot) }
        }
    }

    fun captureThumbnailForActiveTab() {
        val prefs = preferences.state.value
        if (prefs.selectedTheme == com.racikode.browser.ui.theme.BrowserThemeId.SPEED_MODE ||
            prefs.blurMode == com.racikode.browser.data.BlurMode.NONE
        ) {
            return
        }
        val tab = activeTab ?: return
        if (tab.isStartPage) return
        val now = System.currentTimeMillis()
        // Skip redundant software wv.draw() rasterization if we already captured this exact tab+URL within 8 seconds
        if (tab.thumbnail != null && lastThumbTabId == tab.id && lastThumbUrl == tab.url && (now - lastThumbMs) < 8_000L) {
            return
        }
        val wv = webViews[tab.id] ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        runCatching {
            val scale = 0.15f
            val bmpWidth = (wv.width * scale).toInt().coerceAtLeast(80)
            val bmpHeight = (wv.height * scale).toInt().coerceAtLeast(112)
            val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            wv.draw(canvas)
            lastThumbTabId = tab.id
            lastThumbUrl = tab.url
            lastThumbMs = now
            updateTab(tab.id) { it.copy(thumbnail = bitmap) }
            // Keep at most MAX_CACHED_THUMBNAILS bitmaps in RAM across all tabs
            val tabsWithThumbs = _tabs.value.filter { it.thumbnail != null && it.id != tab.id }
            if (tabsWithThumbs.size >= MAX_CACHED_THUMBNAILS) {
                val dropIds = tabsWithThumbs
                    .sortedBy { webViewLastUsedMs[it.id] ?: 0L }
                    .take(tabsWithThumbs.size - MAX_CACHED_THUMBNAILS + 1)
                    .map { it.id }
                    .toHashSet()
                _tabs.update { list -> list.map { if (it.id in dropIds) it.copy(thumbnail = null) else it } }
            }
        }
    }

    private fun evictOldestIdleWebViewsIfNeeded(keepTabId: String) {
        val prefs = preferences.state.value
        val limit = if (prefs.selectedTheme == com.racikode.browser.ui.theme.BrowserThemeId.SPEED_MODE ||
            prefs.blurMode == com.racikode.browser.data.BlurMode.NONE
        ) MAX_LIVE_WEBVIEWS_LOW_RAM else MAX_LIVE_WEBVIEWS
        hibernateIdleWebViews(keepTabId = keepTabId, maxKeep = limit)
    }

    private fun hibernateIdleWebViews(keepTabId: String?, maxKeep: Int) {
        while (webViews.size >= maxKeep && webViews.size > 1) {
            val victimId = webViews.keys
                .filter { it != keepTabId && it != _activeTabId.value && !isMediaPlayingTab(it) }
                .minByOrNull { webViewLastUsedMs[it] ?: 0L }
                ?: break
            webViews[victimId]?.let { victimWv ->
                runCatching {
                    val bundle = android.os.Bundle()
                    victimWv.saveState(bundle)
                    savedTabStates[victimId] = bundle
                }
            }
            destroyWebView(victimId, clearVideos = false, clearSavedState = false)
        }
    }

    fun clearAllWebViewData(includeCookies: Boolean) {
        if (includeCookies) {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
            android.webkit.CookieManager.getInstance().flush()
        }
        android.webkit.WebStorage.getInstance().deleteAllData()
        webViews.values.forEach { runCatching { it.clearCache(true) } }
    }

    private fun ensureRestoredTabLoaded(tab: BrowserTab) {
        if (!tab.isStartPage && tab.url.isNotBlank() && !webViews.containsKey(tab.id)) {
            getOrCreateWebView(tab.id)
        }
    }

    private fun persistTabs() {
        mainHandler.removeCallbacks(persistTabsRunnable)
        mainHandler.postDelayed(persistTabsRunnable, 350L)
    }

    private fun destroyWebView(tabId: String, clearVideos: Boolean = true, clearSavedState: Boolean = true) {
        if (clearVideos) {
            videoSnifferEngine.clearTab(tabId)
        }
        if (clearSavedState) {
            savedTabStates.remove(tabId)
        }
        if (activeMediaTabId == tabId) {
            activeMediaTabId = null
            activeMediaPlaying = false
            MediaPlaybackService.stop(context)
        }
        webViewLastUsedMs.remove(tabId)
        webClients.remove(tabId)
        webViews.remove(tabId)?.let { wv ->
            runCatching {
                wv.webViewClient = android.webkit.WebViewClient()
                wv.webChromeClient = null
                wv.stopLoading()
                wv.onPause()
                (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                wv.removeJavascriptInterface("RacikodeBlobBridge")
                wv.removeJavascriptInterface("RacikodeMediaBridge")
                wv.removeJavascriptInterface("RacikodeVideoBridge")
                wv.setDownloadListener(null)
                wv.setFindListener(null)
                wv.setOnScrollChangeListener(null)
                wv.setOnLongClickListener(null)
                wv.removeAllViews()
                wv.destroy()
            }
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) transform(it) else it }
        }
    }
}
