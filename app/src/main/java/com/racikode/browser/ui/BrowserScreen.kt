package com.racikode.browser.ui

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.racikode.browser.RacikodeApp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.components.AddBookmarkDialog
import com.racikode.browser.ui.components.EyeCareOverlay
import com.racikode.browser.ui.components.SafariAddressBar
import com.racikode.browser.ui.components.SafariEllipsisMenu
import com.racikode.browser.ui.components.SafariTopAddressPill
import com.racikode.browser.ui.components.StartPage
import com.racikode.browser.ui.components.TabSwitcherOverlay
import com.racikode.browser.ui.components.UrlSearchOverlay
import com.racikode.browser.ui.components.WebDialogHost
import com.racikode.browser.ui.sheets.ConfirmDownloadSheet
import com.racikode.browser.ui.sheets.DownloadManagerSheet
import com.racikode.browser.ui.sheets.EyeCareSheet
import com.racikode.browser.ui.sheets.LibrarySheet
import com.racikode.browser.ui.sheets.MoveTabToGroupDialog
import com.racikode.browser.ui.sheets.PageMenuSheet
import com.racikode.browser.ui.sheets.SettingsSheet
import com.racikode.browser.ui.sheets.ShieldsSheet
import com.racikode.browser.ui.sheets.TabGroupsSheet
import com.racikode.browser.ui.sheets.ThemePickerSheet
import com.racikode.browser.ui.sheets.ToolbarCustomizationSheet
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.launch

@Composable
fun BrowserScreen(
    app: RacikodeApp,
    fullscreenVideoView: View?,
    openDownloadsTrigger: Int,
    onExitFullscreenVideo: () -> Unit,
    onRequestAndroidPermissions: (List<String>, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalBrowserTheme.current

    val prefs by app.preferencesManager.state.collectAsState()
    val tabs by app.tabManager.tabs.collectAsState()
    val activeTabId by app.tabManager.activeTabId.collectAsState()
    val activeGroupId by app.tabManager.activeGroupId.collectAsState()
    val tabGroups by app.tabManager.tabGroups.collectAsState()
    val isBarCollapsed by app.tabManager.isBarCollapsed.collectAsState()
    val findInPage by app.tabManager.findInPage.collectAsState()
    val pendingDownload by app.tabManager.pendingDownload.collectAsState()
    val activeDialog by app.tabManager.activeDialog.collectAsState()

    val adBlockStats by app.adBlockEngine.stats.collectAsState()
    val filterSubs by app.filterListUpdater.subscriptions.collectAsState()
    val isUpdatingLists by app.filterListUpdater.isUpdatingAll.collectAsState()
    val downloads by app.downloadEngine.downloads.collectAsState()
    val bookmarks by app.browserDatabase.bookmarks.collectAsState()
    val history by app.browserDatabase.history.collectAsState()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val activeGroup = remember(tabGroups, activeGroupId) {
        tabGroups.firstOrNull { it.id == activeGroupId } ?: TabGroup.DefaultGroup
    }
    val tabsInCurrentGroup = remember(tabs, activeGroupId) {
        tabs.filter { it.groupId == activeGroupId }.sortedByDescending { it.isPinned }
    }

    val activeDownloads = remember(downloads) { downloads.filter { it.isActive } }
    val aggregateDownloadProgress = remember(activeDownloads) {
        if (activeDownloads.isEmpty()) 0f
        else activeDownloads.map { it.progressFraction }.average().toFloat()
    }

    var showUrlSearch by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showTabGroupsSheet by remember { mutableStateOf(false) }
    var showEllipsisPopover by remember { mutableStateOf(false) }
    var showShieldsSheet by remember { mutableStateOf(false) }
    var showPageMenu by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showDownloads by remember(openDownloadsTrigger) { mutableStateOf(openDownloadsTrigger > 0) }
    var showLibrary by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showEyeCareSheet by remember { mutableStateOf(false) }
    var showToolbarCustomization by remember { mutableStateOf(false) }
    var showAddFavoriteDialog by remember { mutableStateOf(false) }
    var movingTab by remember { mutableStateOf<BrowserTab?>(null) }

    val webViewBottomClearance by animateDpAsState(
        targetValue = when (prefs.safariBarLayout) {
            SafariBarLayout.COMPACT -> if (isBarCollapsed) 44.dp else 68.dp
            SafariBarLayout.BOTTOM -> if (isBarCollapsed) 44.dp else 108.dp
            SafariBarLayout.TOP -> if (isBarCollapsed) 0.dp else 64.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "webview_bottom_clearance"
    )

    val shareCurrentPage = {
        val shareTarget = activeTab.url.ifBlank { "https://vibecodingmom.ai" }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
            putExtra(Intent.EXTRA_TEXT, shareTarget)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Page"))
    }

    // Back gesture handling
    BackHandler(
        enabled = fullscreenVideoView != null ||
            showEllipsisPopover ||
            showUrlSearch ||
            showTabSwitcher ||
            findInPage.isActive ||
            !activeTab.isStartPage
    ) {
        when {
            fullscreenVideoView != null -> onExitFullscreenVideo()
            showEllipsisPopover -> showEllipsisPopover = false
            showUrlSearch -> showUrlSearch = false
            showTabSwitcher -> showTabSwitcher = false
            findInPage.isActive -> app.tabManager.closeFindInPage()
            else -> app.tabManager.goBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // 1. Main Content Column (Top Address Bar if TOP layout + WebView / Start Page)
        Column(modifier = Modifier.fillMaxSize()) {
            if (prefs.safariBarLayout == SafariBarLayout.TOP) {
                SafariTopAddressPill(
                    tab = activeTab,
                    activeGroup = activeGroup,
                    tabBlockedCount = adBlockStats.tabBlockedCounts[activeTab.id] ?: 0,
                    shieldsEnabled = prefs.shieldsEnabled,
                    swipeTabsEnabled = prefs.swipeTabsEnabled,
                    onAddressTap = { showUrlSearch = true },
                    onPageMenuTap = { showPageMenu = true },
                    onReloadOrStopTap = { app.tabManager.reloadOrStop() },
                    onTabsTap = {
                        app.tabManager.captureThumbnailForActiveTab()
                        showTabSwitcher = true
                    },
                    onSwipeTabDelta = { delta -> app.tabManager.switchAdjacentTab(delta) }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (activeTab.isStartPage) {
                    StartPage(
                        isPrivate = activeTab.isPrivate,
                        activeGroup = activeGroup,
                        tabGroups = tabGroups,
                        favorites = bookmarks.filter { it.isFavorite },
                        history = history,
                        adBlockStats = adBlockStats,
                        activeDownloads = activeDownloads,
                        onOpenUrl = { url -> app.tabManager.loadInTab(activeTab.id, url) },
                        onAddFavoriteTap = { showAddFavoriteDialog = true },
                        onSelectGroup = { gid -> app.tabManager.switchToGroup(gid) },
                        onOpenTabGroups = { showTabGroupsSheet = true },
                        onOpenThemePicker = { showThemePicker = true },
                        onOpenShields = { showShieldsSheet = true },
                        onOpenDownloads = { showDownloads = true }
                    )
                } else {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (prefs.safariBarLayout != SafariBarLayout.TOP) Modifier.statusBarsPadding()
                                else Modifier
                            )
                            .navigationBarsPadding()
                            .padding(bottom = webViewBottomClearance),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { container ->
                            val wv = app.tabManager.getOrCreateWebView(activeTab.id)
                            if (container.childCount != 1 || container.getChildAt(0) !== wv) {
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                container.removeAllViews()
                                container.addView(
                                    wv,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }

        // 2. Find-In-Page Floating Bar
        AnimatedVisibility(
            visible = findInPage.isActive,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = theme.glassPill,
                border = BorderStroke(1.dp, theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BasicTextField(
                        value = findInPage.query,
                        onValueChange = { app.tabManager.updateFindQuery(it) },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.onSurface, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.primaryAccent),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (findInPage.query.isEmpty()) {
                                Text("Find on page...", color = theme.onSurfaceMuted, fontSize = 14.sp)
                            }
                            inner()
                        }
                    )
                    if (findInPage.totalMatches > 0) {
                        Text(
                            text = "${findInPage.currentMatch}/${findInPage.totalMatches}",
                            color = theme.primaryAccent,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { app.tabManager.findNext(false) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Prev", tint = theme.onSurface)
                    }
                    IconButton(onClick = { app.tabManager.findNext(true) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next", tint = theme.onSurface)
                    }
                    IconButton(onClick = { app.tabManager.closeFindInPage() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = theme.onSurface)
                    }
                }
            }
        }

        // 3. Authentic iOS 26 Safari Liquid Glass Floating Bottom Bar (with customizable icons)
        SafariAddressBar(
            layout = prefs.safariBarLayout,
            toolbarActions = prefs.toolbarActions,
            tab = activeTab,
            activeGroup = activeGroup,
            tabCount = tabsInCurrentGroup.size,
            tabBlockedCount = adBlockStats.tabBlockedCounts[activeTab.id] ?: 0,
            shieldsEnabled = prefs.shieldsEnabled,
            eyeCareEnabled = prefs.eyeCareEnabled,
            forceDarkWeb = prefs.forceDarkWeb,
            activeDownloadCount = activeDownloads.size,
            activeDownloadProgress = aggregateDownloadProgress,
            isCollapsed = isBarCollapsed,
            swipeTabsEnabled = prefs.swipeTabsEnabled,
            onExpandBar = { app.tabManager.setBarCollapsed(false) },
            onAddressTap = { showUrlSearch = true },
            onPageMenuTap = { showPageMenu = true },
            onShieldsTap = { showShieldsSheet = true },
            onReloadOrStopTap = { app.tabManager.reloadOrStop() },
            onBackTap = { app.tabManager.goBack() },
            onForwardTap = { app.tabManager.goForward() },
            onHomeTap = { app.tabManager.showStartPageForActive() },
            onTogglePrivateTap = { app.tabManager.togglePrivateMode() },
            onEyeCareTap = { showEyeCareSheet = true },
            onToggleDarkWebTap = {
                app.preferencesManager.setForceDarkWeb(!prefs.forceDarkWeb)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
            onToggleReaderTap = { app.tabManager.toggleReaderMode() },
            onSettingsTap = { showSettings = true },
            onShareTap = { shareCurrentPage() },
            onDownloadsTap = { showDownloads = true },
            onLibraryTap = { showLibrary = true },
            onTabsTap = {
                app.tabManager.captureThumbnailForActiveTab()
                showTabSwitcher = true
            },
            onMoreMenuTap = { showEllipsisPopover = !showEllipsisPopover },
            onNewTabQuick = {
                app.tabManager.createTab(groupId = activeGroup.id, initialUrl = null, select = true)
            },
            onSwipeTabDelta = { delta -> app.tabManager.switchAdjacentTab(delta) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // 4. iOS 26 Floating Liquid Glass Ellipsis Popover Menu (`•••`)
        AnimatedVisibility(
            visible = showEllipsisPopover,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showEllipsisPopover = false }
                    ),
                contentAlignment = Alignment.BottomEnd
            ) {
                SafariEllipsisMenu(
                    tab = activeTab,
                    activeGroup = activeGroup,
                    tabCount = tabsInCurrentGroup.size,
                    tabBlockedCount = adBlockStats.tabBlockedCounts[activeTab.id] ?: 0,
                    activeDownloadCount = activeDownloads.size,
                    isBookmarked = activeTab.url.isNotBlank() && app.browserDatabase.isBookmarked(activeTab.url),
                    eyeCareEnabled = prefs.eyeCareEnabled,
                    themeName = prefs.selectedTheme.displayName,
                    onForward = { app.tabManager.goForward() },
                    onShare = { shareCurrentPage() },
                    onBookmark = {
                        if (activeTab.url.isNotBlank()) showAddFavoriteDialog = true
                    },
                    onShields = { showShieldsSheet = true },
                    onAllTabs = {
                        app.tabManager.captureThumbnailForActiveTab()
                        showTabSwitcher = true
                    },
                    onTabGroups = { showTabGroupsSheet = true },
                    onNewTab = {
                        app.tabManager.createTab(groupId = activeGroup.id, initialUrl = null, select = true)
                    },
                    onTogglePrivateMode = { app.tabManager.togglePrivateMode() },
                    onEyeCare = { showEyeCareSheet = true },
                    onCustomizeToolbar = { showToolbarCustomization = true },
                    onLibrary = { showLibrary = true },
                    onDownloads = { showDownloads = true },
                    onToggleReader = { app.tabManager.toggleReaderMode() },
                    onToggleDesktop = { app.tabManager.toggleDesktopMode() },
                    onFindInPage = { app.tabManager.openFindInPage() },
                    onThemes = { showThemePicker = true },
                    onSettings = { showSettings = true },
                    onDismiss = { showEllipsisPopover = false }
                )
            }
        }

        // 5. Fullscreen Video Overlay
        if (fullscreenVideoView != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { container ->
                    if (container.childCount != 1 || container.getChildAt(0) !== fullscreenVideoView) {
                        (fullscreenVideoView.parent as? ViewGroup)?.removeView(fullscreenVideoView)
                        container.removeAllViews()
                        container.addView(
                            fullscreenVideoView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }

        // 6. Fullscreen Overlays (URL Search & Safari Tab Overview)
        AnimatedVisibility(
            visible = showUrlSearch,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            UrlSearchOverlay(
                currentUrl = activeTab.url,
                activeSearchEngine = prefs.searchEngine,
                bookmarks = bookmarks,
                history = history,
                onSubmit = { input -> app.tabManager.navigateActive(input) },
                onSelectSearchEngine = { app.preferencesManager.setSearchEngine(it) },
                onDismiss = { showUrlSearch = false }
            )
        }

        AnimatedVisibility(
            visible = showTabSwitcher,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            TabSwitcherOverlay(
                allTabs = tabs,
                tabsInGroup = tabsInCurrentGroup,
                tabGroups = tabGroups,
                activeTabId = activeTab.id,
                activeGroup = activeGroup,
                onSelectTab = { app.tabManager.selectTab(it) },
                onCloseTab = { app.tabManager.closeTab(it) },
                onCreateTab = {
                    app.tabManager.createTab(groupId = activeGroup.id, initialUrl = null, select = true)
                },
                onSwitchGroup = { gid -> app.tabManager.switchToGroup(gid) },
                onTogglePrivateMode = { app.tabManager.togglePrivateMode() },
                onMergeTabsIntoGroup = { srcId, dstId ->
                    app.tabManager.mergeTabsIntoGroup(srcId, dstId)
                },
                onMoveTabToGroup = { tabId, grpId ->
                    app.tabManager.moveTabToGroup(tabId, grpId)
                },
                onRenameTabGroup = { gid, newName ->
                    app.tabManager.renameTabGroup(gid, newName)
                },
                onOpenTabGroupsSheet = { showTabGroupsSheet = true },
                onCycleGroup = { delta -> app.tabManager.cycleGroup(delta) },
                onTogglePinTab = { app.tabManager.togglePinTab(it) },
                onRequestMoveTab = { tab -> movingTab = tab },
                onDuplicateTab = { app.tabManager.duplicateTab(it) },
                onCloseOtherTabs = { app.tabManager.closeOtherTabsInGroup(it) },
                onCloseAllInGroup = { app.tabManager.closeAllTabsInGroup(activeGroup.id) },
                onDone = { showTabSwitcher = false }
            )
        }

        // 7. Non-intercepting Eye Care (Blue-Light Filter) & Screen Dimmer Overlay
        EyeCareOverlay(
            enabled = prefs.eyeCareEnabled,
            warmth = prefs.eyeCareWarmth,
            dimmerLevel = prefs.screenDimmerLevel
        )
    }

    // 7. Safari Tab Groups Sheet
    if (showTabGroupsSheet) {
        TabGroupsSheet(
            tabGroups = tabGroups,
            activeGroupId = activeGroupId,
            allTabs = tabs,
            onSelectGroup = { gid -> app.tabManager.switchToGroup(gid) },
            onCreateGroup = { name, colorHex, moveCurrent ->
                app.tabManager.createTabGroup(name, colorHex, moveCurrent)
            },
            onRenameGroup = { gid, newName -> app.tabManager.renameTabGroup(gid, newName) },
            onDeleteGroup = { gid -> app.tabManager.deleteTabGroup(gid) },
            onDismiss = { showTabGroupsSheet = false }
        )
    }

    movingTab?.let { target ->
        MoveTabToGroupDialog(
            tab = target,
            tabGroups = tabGroups,
            onMoveToGroup = { targetGroupId ->
                app.tabManager.moveTabToGroup(target.id, targetGroupId)
            },
            onDismiss = { movingTab = null }
        )
    }

    // 8. Shields, Page Menu, Themes, Downloads, Library & Settings Sheets
    if (showShieldsSheet) {
        val domain = UrlUtils.extractDomain(activeTab.url)
        val initialSiteSettings = remember(domain, prefs) {
            app.browserDatabase.getSiteShields(domain, prefs)
        }
        var currentSiteSettings by remember(domain) { mutableStateOf(initialSiteSettings) }

        ShieldsSheet(
            domain = domain,
            tabBlockedCount = adBlockStats.tabBlockedCounts[activeTab.id] ?: 0,
            stats = adBlockStats,
            siteSettings = currentSiteSettings,
            subscriptions = filterSubs,
            isUpdatingLists = isUpdatingLists,
            onUpdateSiteSettings = { updated ->
                currentSiteSettings = updated
                if (domain.isNotEmpty()) {
                    app.browserDatabase.saveSiteShields(updated)
                } else {
                    app.preferencesManager.setShieldsEnabled(updated.shieldsEnabled)
                    app.preferencesManager.setBlockTrackers(updated.blockTrackers)
                    app.preferencesManager.setCosmeticFiltering(updated.cosmeticFiltering)
                    app.preferencesManager.setAntiFingerprinting(updated.antiFingerprinting)
                    app.preferencesManager.setHttpsUpgrade(updated.httpsUpgrade)
                    app.preferencesManager.setBlockThirdPartyCookies(updated.blockThirdPartyCookies)
                }
                app.tabManager.applyPreferencesToActiveWebViews()
                if (!activeTab.isStartPage) {
                    app.tabManager.reloadOrStop()
                }
            },
            onToggleSubscription = { id, enabled ->
                app.filterListUpdater.toggleSubscription(id, enabled)
            },
            onUpdateAllLists = {
                scope.launch { app.filterListUpdater.updateAllEnabled() }
            },
            onDismiss = { showShieldsSheet = false }
        )
    }

    if (showPageMenu) {
        val isSaved = activeTab.url.isNotBlank() && app.browserDatabase.isBookmarked(activeTab.url)
        PageMenuSheet(
            tab = activeTab,
            isBookmarked = isSaved,
            eyeCareEnabled = prefs.eyeCareEnabled,
            onNewTab = { app.tabManager.createTab(groupId = activeGroup.id) },
            onTogglePrivateMode = { app.tabManager.togglePrivateMode() },
            onStartPage = { app.tabManager.showStartPageForActive() },
            onToggleReaderMode = { app.tabManager.toggleReaderMode() },
            onToggleDesktopMode = { app.tabManager.toggleDesktopMode() },
            onFindInPage = { app.tabManager.openFindInPage() },
            onAdjustZoom = { delta -> app.tabManager.adjustTextZoom(delta) },
            onToggleBookmark = {
                if (activeTab.url.isNotBlank()) showAddFavoriteDialog = true
            },
            onSharePage = { shareCurrentPage() },
            onOpenEyeCare = { showEyeCareSheet = true },
            onOpenToolbarCustomization = { showToolbarCustomization = true },
            onOpenThemes = { showThemePicker = true },
            onOpenDownloads = { showDownloads = true },
            onOpenSettings = { showSettings = true },
            onDismiss = { showPageMenu = false }
        )
    }

    if (showEyeCareSheet) {
        EyeCareSheet(
            enabled = prefs.eyeCareEnabled,
            warmth = prefs.eyeCareWarmth,
            dimmerLevel = prefs.screenDimmerLevel,
            onToggleEnabled = { app.preferencesManager.setEyeCareEnabled(it) },
            onWarmthChange = { app.preferencesManager.setEyeCareWarmth(it) },
            onDimmerChange = { app.preferencesManager.setScreenDimmerLevel(it) },
            onApplyPreset = { preset ->
                app.preferencesManager.setEyeCareEnabled(true)
                app.preferencesManager.setEyeCareWarmth(preset.warmth)
                app.preferencesManager.setScreenDimmerLevel(preset.dimmer)
            },
            onDismiss = { showEyeCareSheet = false }
        )
    }

    if (showToolbarCustomization) {
        ToolbarCustomizationSheet(
            activeActions = prefs.toolbarActions,
            onUpdateActions = { app.preferencesManager.setToolbarActions(it) },
            onDismiss = { showToolbarCustomization = false }
        )
    }

    if (showThemePicker) {
        ThemePickerSheet(
            selectedThemeId = prefs.selectedTheme,
            forceDarkWeb = prefs.forceDarkWeb,
            onSelectTheme = { app.preferencesManager.setTheme(it) },
            onToggleForceDarkWeb = {
                app.preferencesManager.setForceDarkWeb(it)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
            onDismiss = { showThemePicker = false }
        )
    }

    if (showDownloads) {
        DownloadManagerSheet(
            downloads = downloads,
            defaultThreads = prefs.downloadThreads,
            onAddUrlDownload = { url, customName, threads ->
                app.downloadEngine.enqueueDownload(
                    url = url,
                    suggestedFileName = customName,
                    threadCount = threads
                )
            },
            onPause = { app.downloadEngine.pauseDownload(it) },
            onResume = { app.downloadEngine.resumeDownload(it) },
            onRetry = { app.downloadEngine.retryDownload(it) },
            onCancel = { app.downloadEngine.cancelDownload(it) },
            onDelete = { app.downloadEngine.deleteDownload(it, deleteDiskFile = true) },
            onOpen = { app.downloadEngine.openDownload(it) },
            onShare = { app.downloadEngine.shareDownload(it) },
            onClearCompleted = { app.downloadEngine.clearCompleted() },
            onDismiss = { showDownloads = false }
        )
    }

    if (showLibrary) {
        LibrarySheet(
            bookmarks = bookmarks,
            history = history,
            onOpenUrl = { url -> app.tabManager.loadInTab(activeTab.id, url) },
            onDeleteBookmark = { app.browserDatabase.deleteBookmark(it) },
            onDeleteHistoryItem = { app.browserDatabase.deleteHistoryItem(it) },
            onClearHistory = { app.browserDatabase.clearHistory() },
            onDismiss = { showLibrary = false }
        )
    }

    if (showSettings) {
        SettingsSheet(
            prefs = prefs,
            preferencesManager = app.preferencesManager,
            onOpenThemePicker = { showThemePicker = true },
            onOpenToolbarCustomization = { showToolbarCustomization = true },
            onOpenEyeCare = { showEyeCareSheet = true },
            onOpenShields = { showShieldsSheet = true },
            onOpenUrl = { url -> app.tabManager.loadInTab(activeTab.id, url) },
            onClearBrowsingData = {
                app.browserDatabase.clearHistory()
                app.tabManager.clearAllWebViewData(includeCookies = true)
                app.adBlockEngine.clearSessionLog()
            },
            onApplyWebPreferences = { app.tabManager.applyPreferencesToActiveWebViews() },
            onDismiss = { showSettings = false }
        )
    }

    pendingDownload?.let { req ->
        ConfirmDownloadSheet(
            request = req,
            defaultThreads = prefs.downloadThreads,
            onConfirm = { name, threads ->
                app.downloadEngine.enqueueDownload(
                    url = req.url,
                    suggestedFileName = name,
                    mimeType = req.mimeType,
                    userAgent = req.userAgent,
                    referer = req.referer,
                    threadCount = threads
                )
                app.tabManager.dismissPendingDownload()
                showDownloads = true
            },
            onDismiss = { app.tabManager.dismissPendingDownload() }
        )
    }

    if (showAddFavoriteDialog) {
        AddBookmarkDialog(
            initialTitle = if (activeTab.isStartPage) "" else activeTab.title,
            initialUrl = activeTab.url,
            initialFavorite = true,
            onSave = { title, url, isFav ->
                app.browserDatabase.addOrUpdateBookmark(title, url, isFav)
            },
            onDismiss = { showAddFavoriteDialog = false }
        )
    }

    activeDialog?.let { dialogReq ->
        WebDialogHost(
            request = dialogReq,
            onOpenNewTab = { url, priv ->
                app.tabManager.createTab(
                    groupId = if (priv) TabGroup.PRIVATE_GROUP_ID else activeGroup.id,
                    isPrivate = priv,
                    initialUrl = url,
                    select = true
                )
            },
            onDownloadUrl = { url ->
                app.downloadEngine.enqueueDownload(url = url)
                showDownloads = true
            },
            onShareUrl = { url ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, url)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Link"))
            },
            onRequestAndroidPermissions = onRequestAndroidPermissions,
            onDismiss = { app.tabManager.dismissDialog() }
        )
    }
}
