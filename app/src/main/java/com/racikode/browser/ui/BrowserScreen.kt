package com.racikode.browser.ui

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.racikode.browser.MainActivity
import com.racikode.browser.RacikodeApp
import com.racikode.browser.browser.BrowserKeepAliveService
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.components.AddBookmarkDialog
import com.racikode.browser.ui.components.BackdropBlurEngine
import com.racikode.browser.ui.components.ChromeBottomNavigationStack
import com.racikode.browser.ui.components.ChromeUpgradedTopBar
import com.racikode.browser.ui.components.EyeCareOverlay
import com.racikode.browser.ui.components.LiveBarBlurHolder
import com.racikode.browser.ui.components.LocalLiveBarBlur
import com.racikode.browser.ui.components.SafariAddressBar
import com.racikode.browser.ui.components.SafariEllipsisMenu
import com.racikode.browser.ui.components.SafariTopAddressPill
import com.racikode.browser.ui.components.SlimMinimalTopBar
import com.racikode.browser.ui.components.SpeedModeClassicBar
import com.racikode.browser.ui.components.StartPage
import com.racikode.browser.ui.components.TabSwitcherOverlay
import com.racikode.browser.ui.components.UrlSearchOverlay
import com.racikode.browser.ui.components.WebDialogHost
import com.racikode.browser.ui.components.WelcomeOnboardingOverlay
import com.racikode.browser.ui.sheets.AppearanceSheet
import com.racikode.browser.ui.sheets.ConfirmDownloadSheet
import com.racikode.browser.ui.sheets.DnsSettingsSheet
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
import com.racikode.browser.ui.sheets.VideoFoundFloatingPrompt
import com.racikode.browser.ui.sheets.VideoGrabberSheet
import com.racikode.browser.ui.theme.AppIconManager
import com.racikode.browser.ui.theme.BrowserThemeId
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BrowserScreen(
    app: RacikodeApp,
    fullscreenVideoView: View?,
    openDownloadsTrigger: Int,
    onExitFullscreenVideo: () -> Unit,
    onRequestAndroidPermissions: (List<String>, () -> Unit) -> Unit,
    onRequestDownloadPermissions: (() -> Unit) -> Unit = { it() },
    onImportHistory: () -> Unit = {},
    onExportHistoryJson: () -> Unit = {},
    onExportHistoryCsv: () -> Unit = {}
) {
    val context = LocalContext.current
    val localView = LocalView.current
    val scope = rememberCoroutineScope()
    val theme = LocalBrowserTheme.current

    val prefs by app.preferencesManager.state.collectAsState()
    val tabs by app.tabManager.tabs.collectAsState()
    val activeTabId by app.tabManager.activeTabId.collectAsState()
    val activeGroupId by app.tabManager.activeGroupId.collectAsState()
    val tabGroups by app.tabManager.tabGroups.collectAsState()
    val findInPage by app.tabManager.findInPage.collectAsState()
    val pendingDownload by app.tabManager.pendingDownload.collectAsState()
    val activeDialog by app.tabManager.activeDialog.collectAsState()

    val downloads by app.downloadEngine.downloads.collectAsState()
    val detectedVideosByTab by app.videoSnifferEngine.detectedVideosByTab.collectAsState()
    val scanningVideoTabs by app.videoSnifferEngine.scanningTabs.collectAsState()

    val activeTab = remember(tabs, activeTabId) {
        tabs.firstOrNull { it.id == activeTabId }
            ?: tabs.firstOrNull()
            ?: BrowserTab(id = "fallback", isStartPage = true)
    }
    val visibleTabCount = remember(tabs, activeTab.isPrivate) {
        if (activeTab.isPrivate) tabs.count { it.isPrivate } else tabs.count { !it.isPrivate }
    }
    val activeTabVideos = remember(detectedVideosByTab, activeTab.id, activeTab.isStartPage) {
        if (activeTab.isStartPage) emptyList() else detectedVideosByTab[activeTab.id].orEmpty()
    }
    val downloadableVideoCount = remember(activeTabVideos) {
        activeTabVideos.count { it.isDownloadable }
    }
    val isActiveTabScanningVideos = scanningVideoTabs.contains(activeTab.id)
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
    var initialOpenGroupIdForSwitcher by remember { mutableStateOf<String?>(null) }
    var showTabGroupsSheet by remember { mutableStateOf(false) }
    var showEllipsisPopover by remember { mutableStateOf(false) }
    var popoverBackdrop by remember { mutableStateOf<ImageBitmap?>(null) }
    val blurHolder = remember { LiveBarBlurHolder() }
    val webViewRecoveryVersion by app.tabManager.webViewRecoveryVersion.collectAsState()
    var lastCrashReport by remember { mutableStateOf<String?>(null) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var showShieldsSheet by remember { mutableStateOf(false) }
    var showPageMenu by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showDownloads by remember(openDownloadsTrigger) { mutableStateOf(openDownloadsTrigger > 0) }
    var showVideoGrabber by remember { mutableStateOf(false) }
    var showOnboardingReplay by remember { mutableStateOf(false) }
    var lastShownVideoToastKey by remember { mutableStateOf<String?>(null) }
    var videoToastVisible by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showDnsSettings by remember { mutableStateOf(false) }
    var showEyeCareSheet by remember { mutableStateOf(false) }
    var showToolbarCustomization by remember { mutableStateOf(false) }
    var showAddFavoriteDialog by remember { mutableStateOf(false) }
    var movingTab by remember { mutableStateOf<BrowserTab?>(null) }
    var pendingRestartTheme by remember { mutableStateOf<BrowserThemeId?>(null) }

    LaunchedEffect(Unit) {
        lastCrashReport = app.consumeLastCrashLog()
    }

    val density = LocalDensity.current
    val activityWindow = remember(context) { (context as? android.app.Activity)?.window }
    val isSpeedMode = theme.isSpeedMode
    val useChromeUi = !isSpeedMode && prefs.safariBarLayout == SafariBarLayout.TOP
    val effectiveBlurMode = if (isSpeedMode) com.racikode.browser.data.BlurMode.NONE else prefs.blurMode
    val liveBarBlurEnabled = effectiveBlurMode == com.racikode.browser.data.BlurMode.REAL &&
        prefs.blurIntensity > 0.02f &&
        !activeTab.isStartPage

    // Keep stable holder flags synced inside SideEffect (never mutate Compose state during composition!)
    androidx.compose.runtime.SideEffect {
        if (blurHolder.blurMode != effectiveBlurMode) blurHolder.blurMode = effectiveBlurMode
        if (blurHolder.enabled != liveBarBlurEnabled) blurHolder.enabled = liveBarBlurEnabled
        if (blurHolder.intensity != prefs.blurIntensity) blurHolder.intensity = prefs.blurIntensity
    }

    // RAM optimization: immediately discard all blur bitmaps when not in REAL blur mode, and trim thumbnails in Speed/NoBlur!
    LaunchedEffect(isSpeedMode, effectiveBlurMode) {
        if (effectiveBlurMode != com.racikode.browser.data.BlurMode.REAL) {
            blurHolder.clearBitmaps()
            popoverBackdrop = null
        }
        if (isSpeedMode) {
            blurHolder.clear()
            popoverBackdrop = null
            app.tabManager.trimThumbnailsForSpeedMode()
        }
    }

    // Isolated Real-Blur sampler: only collects scrollSettledVersion when REAL blur mode is actually enabled!
    if (liveBarBlurEnabled) {
        RealBlurSamplerEffect(
            app = app,
            activeTab = activeTab,
            activityWindow = activityWindow,
            blurHolder = blurHolder,
            blurIntensity = prefs.blurIntensity,
            chromeUiStyle = prefs.chromeUiStyle,
            suppressed = showTabSwitcher || showUrlSearch || showAppearanceSheet || showSettings || showEllipsisPopover
        )
    }

    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    // FIXED WebView bottom clearance (ZERO resize/reflow storms while scrolling!):
    // In Chrome UI & Speed Mode, the bottom bar lives directly in the Column below WebView -> 0.dp extra padding!
    val webViewBottomClearance = if (isImeVisible || isSpeedMode || useChromeUi) {
        0.dp
    } else {
        when (prefs.safariBarLayout) {
            SafariBarLayout.SLIM_TOP -> 0.dp
            SafariBarLayout.TOP -> 0.dp
            SafariBarLayout.COMPACT -> 68.dp
            SafariBarLayout.BOTTOM -> 112.dp
        }
    }

    val openEllipsisMenu = {
        if (!showEllipsisPopover) {
            showEllipsisPopover = true
            if (effectiveBlurMode == com.racikode.browser.data.BlurMode.REAL && prefs.blurIntensity > 0.02f) {
                BackdropBlurEngine.captureBlurredBackdropAsync(activityWindow, prefs.blurIntensity) { bmp ->
                    popoverBackdrop = bmp
                }
            } else {
                popoverBackdrop = null
            }
        } else {
            showEllipsisPopover = false
        }
    }

    val shareCurrentPage = {
        val shareTarget = activeTab.url.ifBlank { "https://vibecodingmom.ai" }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
            putExtra(Intent.EXTRA_TEXT, shareTarget)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Page"))
    }

    val openVideoGrabber = {
        app.tabManager.scanActiveTabForVideos()
        showVideoGrabber = true
    }

    val hasTopChrome = isSpeedMode ||
        prefs.safariBarLayout == SafariBarLayout.SLIM_TOP ||
        (useChromeUi && !activeTab.isStartPage)

    // Back gesture handling
    BackHandler(
        enabled = !prefs.hasSeenOnboarding ||
            showOnboardingReplay ||
            fullscreenVideoView != null ||
            showEllipsisPopover ||
            showUrlSearch ||
            showTabSwitcher ||
            findInPage.isActive ||
            !activeTab.isStartPage
    ) {
        when {
            !prefs.hasSeenOnboarding || showOnboardingReplay -> {
                showOnboardingReplay = false
                if (!prefs.hasSeenOnboarding) app.preferencesManager.setHasSeenOnboarding(true)
            }
            fullscreenVideoView != null -> onExitFullscreenVideo()
            showEllipsisPopover -> showEllipsisPopover = false
            showUrlSearch -> showUrlSearch = false
            showTabSwitcher -> showTabSwitcher = false
            findInPage.isActive -> app.tabManager.closeFindInPage()
            else -> app.tabManager.goBack()
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalLiveBarBlur provides blurHolder
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .onSizeChanged { rootSize = it }
    ) {
        // 1. Main Content Column (Chrome Top Bar + WebView / Start Page + Chrome Bottom Bar & Tab Group Strip)
        Column(modifier = Modifier.fillMaxSize()) {
            if (isSpeedMode) {
                SpeedModeClassicBar(
                    tab = activeTab,
                    tabCount = if (activeTab.isPrivate) tabs.count { it.isPrivate } else tabs.count { !it.isPrivate },
                    onBackTap = { app.tabManager.goBack() },
                    onAddressTap = { showUrlSearch = true },
                    onReloadOrStopTap = { app.tabManager.reloadOrStop() },
                    onTabsTap = {
                        initialOpenGroupIdForSwitcher = null
                        showTabSwitcher = true
                    },
                    onMoreMenuTap = { openEllipsisMenu() }
                )
            } else if (prefs.safariBarLayout == SafariBarLayout.SLIM_TOP) {
                val slimStats by app.adBlockEngine.stats.collectAsState()
                SlimMinimalTopBar(
                    tab = activeTab,
                    activeGroup = activeGroup,
                    tabCount = if (activeTab.isPrivate) tabs.count { it.isPrivate } else tabs.count { !it.isPrivate },
                    tabBlockedCount = slimStats.tabBlockedCounts[activeTab.id] ?: 0,
                    shieldsEnabled = prefs.shieldsEnabled,
                    activeDownloadCount = activeDownloads.size,
                    activeDownloadProgress = aggregateDownloadProgress,
                    swipeTabsEnabled = prefs.swipeTabsEnabled,
                    onAddressTap = { showUrlSearch = true },
                    onPageMenuTap = { showPageMenu = true },
                    onReloadOrStopTap = { app.tabManager.reloadOrStop() },
                    onTabsTap = {
                        app.tabManager.captureThumbnailForActiveTab()
                        initialOpenGroupIdForSwitcher = null
                        showTabSwitcher = true
                    },
                    onNewTabQuick = {
                        app.tabManager.createTab(groupId = activeGroup.id, initialUrl = null, select = true)
                    },
                    onMoreMenuTap = { openEllipsisMenu() },
                    onSwipeTabDelta = { delta -> app.tabManager.switchAdjacentTab(delta) }
                )
            } else if (useChromeUi && !activeTab.isStartPage) {
                ChromeUpgradedTopBar(
                    tab = activeTab,
                    uiStyle = prefs.chromeUiStyle,
                    shieldsEnabled = prefs.shieldsEnabled,
                    adBlockStatsFlow = app.adBlockEngine.stats,
                    activeProgressFlow = app.tabManager.activeTabProgress,
                    onBackTap = { app.tabManager.goBack() },
                    onAddressTap = { showUrlSearch = true },
                    onShieldsOrPageMenuTap = { showPageMenu = true },
                    onShareTap = { shareCurrentPage() },
                    onReloadOrStopTap = { app.tabManager.reloadOrStop() },
                    onMoreMenuTap = { openEllipsisMenu() }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Persistent WebView Host: NEVER removes or detaches background WebViews when switching tabs
                // or opening Start Page, so YouTube / web media keeps playing seamlessly across tab switches!
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (!hasTopChrome) Modifier.statusBarsPadding()
                            else Modifier
                        )
                        .windowInsetsPadding(
                            if (useChromeUi && !isImeVisible) WindowInsets.ime
                            else WindowInsets.navigationBars.union(WindowInsets.ime)
                        )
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
                        // Observe renderer recovery counter so a fresh WebView is attached seamlessly if Chromium's renderer restarts
                        @Suppress("UNUSED_VARIABLE")
                        val recoveryTick = webViewRecoveryVersion
                        runCatching {
                            val activeWv = if (!activeTab.isStartPage) {
                                app.tabManager.getOrCreateWebView(activeTab.id)
                            } else null

                            if (activeWv != null && activeWv.parent !== container) {
                                (activeWv.parent as? ViewGroup)?.removeView(activeWv)
                                container.addView(
                                    activeWv,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }

                            // Guard every mutation so unchanged views NEVER trigger redundant invalidations or flicker!
                            for (i in 0 until container.childCount) {
                                val child = container.getChildAt(i)
                                if (child === activeWv) {
                                    if (child.visibility != View.VISIBLE) child.visibility = View.VISIBLE
                                    if (child.alpha != 1f) child.alpha = 1f
                                    if (child.translationX != 0f) child.translationX = 0f
                                    if (!child.isFocusable) child.isFocusable = true
                                    if (!child.isFocusableInTouchMode) child.isFocusableInTouchMode = true
                                    if (child.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_AUTO) {
                                        child.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                                    }
                                } else {
                                    // Keep offscreen View.VISIBLE ONLY for an active WebView media tab;
                                    // set every other idle tab to View.GONE so it consumes 0 GPU VRAM & 0 layout!
                                    val keepMediaAlive = app.tabManager.isWebViewProtectedFromDetach(child)
                                    if (keepMediaAlive) {
                                        if (child.visibility != View.VISIBLE) child.visibility = View.VISIBLE
                                        if (child.alpha != 0f) child.alpha = 0f
                                        if (child.translationX != 20000f) child.translationX = 20000f
                                    } else {
                                        if (child.visibility != View.GONE) child.visibility = View.GONE
                                        if (child.translationX != 0f) child.translationX = 0f
                                    }
                                    if (child.isFocusable) child.isFocusable = false
                                    if (child.isFocusableInTouchMode) child.isFocusableInTouchMode = false
                                    if (child.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) {
                                        child.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                                    }
                                }
                            }
                            if (activeWv != null && container.childCount > 1 && container.getChildAt(container.childCount - 1) !== activeWv) {
                                activeWv.bringToFront()
                            }

                            // Cap attached idle non-media WebViews tightly to minimize RAM/VRAM usage
                            val maxAttachedWebViews = if (isSpeedMode) 1 else 3
                            if (container.childCount > maxAttachedWebViews) {
                                for (i in 0 until container.childCount) {
                                    val candidate = container.getChildAt(i)
                                    if (candidate !== activeWv && !app.tabManager.isWebViewProtectedFromDetach(candidate)) {
                                        container.removeView(candidate)
                                        break
                                    }
                                }
                            }
                        }
                    }
                )

                // Layer Chrome-style StartPage cleanly above the persistent WebView host when on a Start Page tab
                if (activeTab.isStartPage) {
                    val shortcuts by app.browserDatabase.shortcuts.collectAsState()
                    val startAdStats by app.adBlockEngine.stats.collectAsState()
                    StartPage(
                        isPrivate = activeTab.isPrivate,
                        activeGroup = activeGroup,
                        shortcuts = shortcuts,
                        adBlockStats = startAdStats,
                        activeDownloads = activeDownloads,
                        hasTopAddressBar = hasTopChrome,
                        onOpenUrl = { url -> app.tabManager.loadInTab(activeTab.id, url) },
                        onSearchTap = { showUrlSearch = true },
                        onOpenBookmarks = { showLibrary = true },
                        onTogglePrivate = { app.tabManager.togglePrivateMode() },
                        onOpenMoreMenu = { openEllipsisMenu() },
                        onAddShortcut = { title, url -> app.browserDatabase.addWebsiteShortcut(title, url) },
                        onUpdateShortcut = { id, title, url -> app.browserDatabase.updateWebsiteShortcut(id, title, url) },
                        onDeleteShortcut = { id -> app.browserDatabase.deleteWebsiteShortcut(id) },
                        onOpenTabGroups = {
                            initialOpenGroupIdForSwitcher = activeGroup.id.takeIf { !activeGroup.isDefault && !activeGroup.isPrivate }
                            showTabSwitcher = true
                        },
                        onOpenShields = { showShieldsSheet = true },
                        onOpenDownloads = { showDownloads = true }
                    )
                }
            }

            // Chrome/iOS Bottom Bar + Bottom Tab Group Strip (sits cleanly below WebView -> 0 overlap & 0 scroll reflow!)
            if (useChromeUi && !isImeVisible) {
                ChromeBottomNavigationStack(
                    activeTab = activeTab,
                    activeGroup = activeGroup,
                    tabsInCustomGroup = tabsInCurrentGroup,
                    totalVisibleTabCount = visibleTabCount,
                    swipeTabsEnabled = prefs.swipeTabsEnabled,
                    uiStyle = prefs.chromeUiStyle,
                    onOpenGroupSheet = { gid ->
                        app.tabManager.captureThumbnailForActiveTab()
                        initialOpenGroupIdForSwitcher = gid
                        showTabSwitcher = true
                    },
                    onSelectGroupTab = { tid -> app.tabManager.selectTab(tid) },
                    onCloseGroupTab = { tid -> app.tabManager.closeTab(tid) },
                    onAddTabInGroup = { gid ->
                        app.tabManager.createTab(groupId = gid, initialUrl = null, select = true)
                    },
                    onHomeTap = { app.tabManager.showStartPageForActive() },
                    onNewTabTap = {
                        app.tabManager.createTab(
                            groupId = if (activeTab.isPrivate) TabGroup.PRIVATE_GROUP_ID else TabGroup.DEFAULT_GROUP_ID,
                            isPrivate = activeTab.isPrivate,
                            initialUrl = null,
                            select = true
                        )
                    },
                    onTabsTap = {
                        app.tabManager.captureThumbnailForActiveTab()
                        initialOpenGroupIdForSwitcher = null
                        showTabSwitcher = true
                    },
                    onSwipeTabDelta = { delta -> app.tabManager.switchAdjacentTab(delta) }
                )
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

        // 2.5 Subtle non-intrusive 3-second notice directing user to the Video Grabber menu
        val currentVideoPromptKey = "${activeTab.id}|${activeTab.url.substringBefore('#')}"
        LaunchedEffect(currentVideoPromptKey, downloadableVideoCount, activeTab.isStartPage) {
            if (!activeTab.isStartPage && downloadableVideoCount > 0 && lastShownVideoToastKey != currentVideoPromptKey) {
                lastShownVideoToastKey = currentVideoPromptKey
                videoToastVisible = true
                delay(3000L)
                videoToastVisible = false
            } else if (activeTab.isStartPage || downloadableVideoCount == 0) {
                videoToastVisible = false
            }
        }

        val showVideoPromptBanner = videoToastVisible &&
            !activeTab.isStartPage &&
            !isImeVisible &&
            fullscreenVideoView == null &&
            !showTabSwitcher &&
            !showUrlSearch &&
            !showVideoGrabber &&
            downloadableVideoCount > 0

        val videoPromptBottomOffset = when {
            useChromeUi -> if (!activeGroup.isDefault && !activeGroup.isPrivate && tabsInCurrentGroup.isNotEmpty()) 112.dp else 64.dp
            prefs.safariBarLayout == SafariBarLayout.SLIM_TOP -> 16.dp
            prefs.safariBarLayout == SafariBarLayout.BOTTOM -> 118.dp
            prefs.safariBarLayout == SafariBarLayout.COMPACT -> 74.dp
            else -> 72.dp
        }

        AnimatedVisibility(
            visible = showVideoPromptBanner,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = videoPromptBottomOffset)
        ) {
            VideoFoundFloatingPrompt(
                videos = activeTabVideos,
                isPrivate = activeTab.isPrivate,
                onOpenGrabber = {
                    videoToastVisible = false
                    openVideoGrabber()
                },
                onDismiss = { videoToastVisible = false }
            )
        }

        // 3. Legacy iOS Safari Floating Bottom Bar (only shown when user manually chooses BOTTOM or COMPACT layout)
        if (!isImeVisible && !isSpeedMode && !useChromeUi) {
            val isBarCollapsed by app.tabManager.isBarCollapsed.collectAsState()
            val barStats by app.adBlockEngine.stats.collectAsState()
            SafariAddressBar(
                layout = prefs.safariBarLayout,
                toolbarActions = prefs.toolbarActions,
                tab = activeTab,
                activeGroup = activeGroup,
                tabCount = if (activeTab.isPrivate) tabs.count { it.isPrivate } else tabs.count { !it.isPrivate },
                tabBlockedCount = barStats.tabBlockedCounts[activeTab.id] ?: 0,
                shieldsEnabled = prefs.shieldsEnabled,
                eyeCareEnabled = prefs.eyeCareEnabled,
                forceDarkWeb = prefs.forceDarkWeb,
                activeDownloadCount = activeDownloads.size,
                activeDownloadProgress = aggregateDownloadProgress,
                detectedVideoCount = downloadableVideoCount,
                isCollapsed = isBarCollapsed,
                swipeTabsEnabled = prefs.swipeTabsEnabled,
                onExpandBar = { app.tabManager.setBarCollapsed(false) },
                onAddressTap = { showUrlSearch = true },
                onPageMenuTap = { showPageMenu = true },
                onVideoGrabberTap = { openVideoGrabber() },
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
                    initialOpenGroupIdForSwitcher = null
                    showTabSwitcher = true
                },
                onMoreMenuTap = { openEllipsisMenu() },
                onNewTabQuick = {
                    app.tabManager.createTab(groupId = activeGroup.id, initialUrl = null, select = true)
                },
                onSwipeTabDelta = { delta -> app.tabManager.switchAdjacentTab(delta) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // 4. Overflow Popover Menu
        AnimatedVisibility(
            visible = showEllipsisPopover,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            val anchorTopMenu = useChromeUi || isSpeedMode || prefs.safariBarLayout == SafariBarLayout.SLIM_TOP
            val menuStats by app.adBlockEngine.stats.collectAsState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showEllipsisPopover = false }
                    ),
                contentAlignment = if (anchorTopMenu) Alignment.TopEnd else Alignment.BottomEnd
            ) {
                SafariEllipsisMenu(
                    tab = activeTab,
                    activeGroup = activeGroup,
                    tabCount = tabsInCurrentGroup.size,
                    tabBlockedCount = menuStats.tabBlockedCounts[activeTab.id] ?: 0,
                    activeDownloadCount = activeDownloads.size,
                    detectedVideoCount = downloadableVideoCount,
                    isBookmarked = activeTab.url.isNotBlank() && app.browserDatabase.isBookmarked(activeTab.url),
                    eyeCareEnabled = prefs.eyeCareEnabled,
                    themeName = prefs.selectedTheme.displayName,
                    anchorTop = anchorTopMenu,
                    backdropBitmap = popoverBackdrop,
                    rootSize = rootSize,
                    onForward = { app.tabManager.goForward() },
                    onShare = { shareCurrentPage() },
                    onBookmark = {
                        if (activeTab.url.isNotBlank()) showAddFavoriteDialog = true
                    },
                    onShields = { showShieldsSheet = true },
                    onAllTabs = {
                        app.tabManager.captureThumbnailForActiveTab()
                        initialOpenGroupIdForSwitcher = null
                        showTabSwitcher = true
                    },
                    onTabGroups = { showTabGroupsSheet = true },
                    onNewTab = {
                        app.tabManager.createTab(groupId = activeGroup.id, initialUrl = null, select = true)
                    },
                    onTogglePrivateMode = { app.tabManager.togglePrivateMode() },
                    onAppearance = { showAppearanceSheet = true },
                    onLibrary = { showLibrary = true },
                    onDownloads = { showDownloads = true },
                    onVideoGrabber = { openVideoGrabber() },
                    onTranslatePage = { app.tabManager.translateActivePage("id") },
                    onEnterPip = {
                        val activity = context as? MainActivity
                        if (activity == null || !activity.enterVideoPipMode()) {
                            Toast.makeText(context, "PiP tidak tersedia pada perangkat ini", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onToggleReader = { app.tabManager.toggleReaderMode() },
                    onToggleDesktop = { app.tabManager.toggleDesktopMode() },
                    onFindInPage = { app.tabManager.openFindInPage() },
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

        // 6. Fullscreen Overlays (URL Search & Latest Chrome Tab Switcher)
        AnimatedVisibility(
            visible = showUrlSearch,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val bookmarks by app.browserDatabase.bookmarks.collectAsState()
            val history by app.browserDatabase.history.collectAsState()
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
                tabGroups = tabGroups,
                activeTabId = activeTab.id,
                activeGroup = activeGroup,
                initialOpenGroupId = initialOpenGroupIdForSwitcher,
                isMediaPlayingTab = { tabId -> app.tabManager.isMediaPlayingTab(tabId) },
                onSelectTab = { app.tabManager.selectTab(it) },
                onCloseTab = { app.tabManager.closeTab(it) },
                onCreateTab = { gid, priv ->
                    app.tabManager.createTab(groupId = gid, isPrivate = priv, initialUrl = null, select = true)
                },
                onCreateTabGroup = { name, colorHex ->
                    app.tabManager.createTabGroup(name, colorHex, moveCurrentGroupTabs = false)
                },
                onSwitchGroup = { gid -> app.tabManager.switchToGroup(gid) },
                onMergeTabsIntoGroup = { srcId, dstId ->
                    app.tabManager.mergeTabsIntoGroup(srcId, dstId)
                },
                onMoveTabToGroup = { tabId, grpId ->
                    app.tabManager.moveTabToGroup(tabId, grpId)
                },
                onRenameTabGroup = { gid, newName ->
                    app.tabManager.renameTabGroup(gid, newName)
                },
                onUpdateTabGroupColor = { gid, colorHex ->
                    app.tabManager.updateTabGroupColor(gid, colorHex)
                },
                onUngroupTabGroup = { gid ->
                    app.tabManager.ungroupTabGroup(gid)
                },
                onDeleteTabGroup = { gid ->
                    app.tabManager.deleteTabGroup(gid)
                },
                onTogglePinTab = { app.tabManager.togglePinTab(it) },
                onRequestMoveTab = { tab -> movingTab = tab },
                onDuplicateTab = { app.tabManager.duplicateTab(it) },
                onCloseOtherTabs = { app.tabManager.closeOtherTabsInGroup(it) },
                onCloseAllInGroup = { gid -> app.tabManager.closeAllTabsInGroup(gid) },
                onRestoreClosedTab = { closed -> app.tabManager.restoreClosedTab(closed) },
                onDone = {
                    initialOpenGroupIdForSwitcher = null
                    showTabSwitcher = false
                }
            )
        }

        // 7. Non-intercepting Eye Care (Blue-Light Filter) & Screen Dimmer Overlay
        EyeCareOverlay(
            enabled = prefs.eyeCareEnabled,
            warmth = prefs.eyeCareWarmth,
            dimmerLevel = prefs.screenDimmerLevel
        )

        // 8. First-Launch Flagship Features Showcase (and replayable from Settings)
        AnimatedVisibility(
            visible = !prefs.hasSeenOnboarding || showOnboardingReplay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            WelcomeOnboardingOverlay(
                onFinish = {
                    showOnboardingReplay = false
                    if (!prefs.hasSeenOnboarding) {
                        app.preferencesManager.setHasSeenOnboarding(true)
                    }
                }
            )
        }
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
        val adBlockStats by app.adBlockEngine.stats.collectAsState()
        val filterSubs by app.filterListUpdater.subscriptions.collectAsState()
        val isUpdatingLists by app.filterListUpdater.isUpdatingAll.collectAsState()

        ShieldsSheet(
            domain = domain,
            tabBlockedCount = adBlockStats.tabBlockedCounts[activeTab.id] ?: 0,
            stats = adBlockStats,
            siteSettings = currentSiteSettings,
            blockVideoClickHijack = prefs.blockVideoClickHijack,
            onToggleVideoClickHijack = { enabled ->
                app.preferencesManager.setBlockVideoClickHijack(enabled)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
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
            detectedVideoCount = downloadableVideoCount,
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
            onOpenVideoGrabber = { openVideoGrabber() },
            onOpenAppearance = { showAppearanceSheet = true },
            onOpenDownloads = { showDownloads = true },
            onOpenSettings = { showSettings = true },
            onDismiss = { showPageMenu = false }
        )
    }

    if (showAppearanceSheet) {
        AppearanceSheet(
            prefs = prefs,
            onSelectTheme = { chosen ->
                if (chosen != prefs.selectedTheme) {
                    app.preferencesManager.setTheme(chosen)
                    // When choosing Minimalist Clean, keep the experience ultra-clean & snappy without forced restart!
                    if (prefs.syncAppIconWithTheme) {
                        showAppearanceSheet = false
                        pendingRestartTheme = chosen
                    }
                }
            },
            onOpenFullThemePicker = { showThemePicker = true },
            onToggleSyncAppIcon = { enabled ->
                app.preferencesManager.setSyncAppIconWithTheme(enabled)
                if (enabled) {
                    showAppearanceSheet = false
                    pendingRestartTheme = prefs.selectedTheme
                }
            },
            onSelectBlurMode = { app.preferencesManager.setBlurMode(it) },
            onBlurIntensityChange = { app.preferencesManager.setBlurIntensity(it) },
            onSelectBarLayout = { layout -> app.preferencesManager.setSafariBarLayout(layout) },
            onSelectChromeUiStyle = { style -> app.preferencesManager.setChromeUiStyle(style) },
            onOpenToolbarCustomization = { showToolbarCustomization = true },
            onOpenEyeCare = { showEyeCareSheet = true },
            onToggleNativeWebDark = {
                app.preferencesManager.setPreferNativeWebsiteDarkMode(it)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
            onToggleForceDarkWeb = {
                app.preferencesManager.setForceDarkWeb(it)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
            onToggleAutoHideBar = { app.preferencesManager.setAutoHideBottomBar(it) },
            onToggleSwipeTabs = { app.preferencesManager.setSwipeTabsEnabled(it) },
            onDismiss = { showAppearanceSheet = false }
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
            syncAppIconWithTheme = prefs.syncAppIconWithTheme,
            onSelectTheme = { chosen ->
                if (chosen != prefs.selectedTheme) {
                    app.preferencesManager.setTheme(chosen)
                    if (prefs.syncAppIconWithTheme) {
                        showThemePicker = false
                        pendingRestartTheme = chosen
                    }
                }
            },
            onToggleForceDarkWeb = {
                app.preferencesManager.setForceDarkWeb(it)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
            onToggleSyncAppIcon = { enabled ->
                app.preferencesManager.setSyncAppIconWithTheme(enabled)
                if (enabled) {
                    showThemePicker = false
                    pendingRestartTheme = prefs.selectedTheme
                }
            },
            onDismiss = { showThemePicker = false }
        )
    }

    pendingRestartTheme?.let { chosenTheme ->
        AlertDialog(
            onDismissRequest = {
                if (prefs.syncAppIconWithTheme) {
                    app.preferencesManager.setPendingIconTheme(chosenTheme)
                }
                pendingRestartTheme = null
            },
            containerColor = theme.surface,
            titleContentColor = theme.onSurface,
            textContentColor = theme.onSurface,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = theme.primaryAccent
                )
            },
            title = {
                Text(
                    text = "Tema Diubah ke ${chosenTheme.displayName}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = if (prefs.syncAppIconWithTheme) {
                        "Tema langsung aktif. Pilih 'Mulai Ulang Browser' untuk langsung mengganti ikon di home screen sekarang, atau 'Tetap di Browser' (ikon otomatis diperbarui saat kamu keluar dari browser nanti)."
                    } else {
                        "Tema baru telah diterapkan. Ingin mulai ulang browser sekarang atau tetap di browser?"
                    },
                    color = theme.onSurfaceMuted,
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestartTheme = null
                        app.preferencesManager.setPendingIconTheme(null)
                        if (prefs.syncAppIconWithTheme) {
                            AppIconManager.applyThemeIcon(context, chosenTheme)
                        }
                        AppIconManager.restartApp(context)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.primaryAccent,
                        contentColor = theme.onPrimaryAccent
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Mulai Ulang Browser")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestartTheme = null
                        if (prefs.syncAppIconWithTheme) {
                            app.preferencesManager.setPendingIconTheme(chosenTheme)
                        }
                    }
                ) {
                    Text("Tetap di Browser", color = theme.onSurface)
                }
            }
        )
    }

    if (showVideoGrabber) {
        val extractorState by app.videoExtractorConfigUpdater.state.collectAsState()
        VideoGrabberSheet(
            pageUrl = activeTab.url,
            videos = activeTabVideos,
            downloads = downloads,
            isScanning = isActiveTabScanningVideos,
            extractorVersion = extractorState.version,
            isUpdatingExtractorRules = extractorState.isUpdating,
            onUpdateExtractorRules = {
                scope.launch {
                    val ok = app.videoExtractorConfigUpdater.updateNow()
                    Toast.makeText(
                        context,
                        if (ok) "Extractor rules diperbarui (${app.videoExtractorConfigUpdater.state.value.version})"
                        else "Gagal update rules: ${app.videoExtractorConfigUpdater.state.value.lastError ?: "periksa koneksi"}",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (ok) app.tabManager.scanActiveTabForVideos()
                }
            },
            onScanAgain = { app.tabManager.scanActiveTabForVideos() },
            onDownloadVideo = { video ->
                onRequestDownloadPermissions {
                    app.tabManager.downloadDetectedVideo(video, confirmFirst = false)
                }
            },
            onCustomizeDownload = { video ->
                showVideoGrabber = false
                app.tabManager.downloadDetectedVideo(video, confirmFirst = true)
            },
            onDownloadAll = { list ->
                onRequestDownloadPermissions {
                    list.forEach { video ->
                        app.tabManager.downloadDetectedVideo(video, confirmFirst = false)
                    }
                }
            },
            onOpenDownloadedItem = { item -> app.downloadEngine.openDownload(item) },
            onRetryDownload = { dlId -> app.downloadEngine.retryDownload(dlId) },
            onOpenDownloads = { showDownloads = true },
            onDismiss = { showVideoGrabber = false }
        )
    }

    if (showDownloads) {
        DownloadManagerSheet(
            downloads = downloads,
            defaultThreads = prefs.downloadThreads,
            onAddUrlDownload = { url, customName, threads ->
                onRequestDownloadPermissions {
                    app.downloadEngine.enqueueDownload(
                        url = url,
                        suggestedFileName = customName,
                        threadCount = threads
                    )
                }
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
        val bookmarks by app.browserDatabase.bookmarks.collectAsState()
        val history by app.browserDatabase.history.collectAsState()
        val currentBookmarked = !activeTab.isStartPage &&
            activeTab.url.isNotBlank() &&
            bookmarks.any { it.url == activeTab.url }
        LibrarySheet(
            bookmarks = bookmarks,
            history = history,
            currentPageTitle = if (activeTab.isStartPage) "" else activeTab.title,
            currentPageUrl = if (activeTab.isStartPage) "" else activeTab.url,
            isCurrentPageBookmarked = currentBookmarked,
            onBookmarkCurrentPage = {
                if (!activeTab.isStartPage && activeTab.url.isNotBlank()) {
                    if (currentBookmarked) {
                        bookmarks.firstOrNull { it.url == activeTab.url }?.let {
                            app.browserDatabase.deleteBookmark(it.id)
                        }
                        Toast.makeText(context, "Bookmark dihapus", Toast.LENGTH_SHORT).show()
                    } else {
                        app.browserDatabase.addOrUpdateBookmark(
                            title = activeTab.title.ifBlank { UrlUtils.formatDisplayHost(activeTab.url) },
                            url = activeTab.url,
                            isFavorite = false
                        )
                        Toast.makeText(context, "Halaman disimpan ke Bookmarks", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenUrl = { url -> app.tabManager.loadInTab(activeTab.id, url) },
            onDeleteBookmark = { app.browserDatabase.deleteBookmark(it) },
            onDeleteHistoryItem = { app.browserDatabase.deleteHistoryItem(it) },
            onClearHistory = { app.browserDatabase.clearHistory() },
            onImportHistory = onImportHistory,
            onExportHistoryJson = onExportHistoryJson,
            onExportHistoryCsv = onExportHistoryCsv,
            onDismiss = { showLibrary = false }
        )
    }

    if (showSettings) {
        val extractorState by app.videoExtractorConfigUpdater.state.collectAsState()
        SettingsSheet(
            prefs = prefs,
            preferencesManager = app.preferencesManager,
            extractorVersion = extractorState.version,
            isUpdatingExtractorRules = extractorState.isUpdating,
            onUpdateExtractorRules = {
                scope.launch {
                    val ok = app.videoExtractorConfigUpdater.updateNow()
                    Toast.makeText(
                        context,
                        if (ok) "Extractor rules diperbarui (${app.videoExtractorConfigUpdater.state.value.version})"
                        else "Gagal update rules: ${app.videoExtractorConfigUpdater.state.value.lastError ?: "periksa koneksi"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onToggleKeepAlive = { enabled ->
                BrowserKeepAliveService.sync(context.applicationContext, enabled)
            },
            onRequestBatteryOptimizationExemption = {
                (context as? MainActivity)?.requestIgnoreBatteryOptimizations()
            },
            onOpenAppearance = { showAppearanceSheet = true },
            onOpenDnsSettings = { showDnsSettings = true },
            onOpenShields = { showShieldsSheet = true },
            onOpenOnboarding = { showOnboardingReplay = true },
            onImportHistory = onImportHistory,
            onExportHistoryJson = onExportHistoryJson,
            onExportHistoryCsv = onExportHistoryCsv,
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

    if (showDnsSettings) {
        DnsSettingsSheet(
            prefs = prefs,
            dnsResolver = app.dnsResolver,
            onSelectDnsProvider = { provider ->
                app.preferencesManager.setDnsProvider(provider)
                app.dnsResolver.clearCache()
            },
            onSaveCustomDns = { custom ->
                app.preferencesManager.setCustomDnsAddress(custom)
                app.dnsResolver.clearCache()
            },
            onToggleDohWebView = { app.preferencesManager.setDohWebViewFallback(it) },
            onToggleDnsPrefetch = { app.preferencesManager.setDnsPrefetchEnabled(it) },
            onTogglePreRaster = {
                app.preferencesManager.setOffscreenPreRaster(it)
                app.tabManager.applyPreferencesToActiveWebViews()
            },
            onDismiss = { showDnsSettings = false }
        )
    }

    pendingDownload?.let { req ->
        ConfirmDownloadSheet(
            request = req,
            defaultThreads = prefs.downloadThreads,
            onConfirm = { name, threads ->
                onRequestDownloadPermissions {
                    app.downloadEngine.enqueueDownload(
                        url = req.url,
                        suggestedFileName = name,
                        mimeType = req.mimeType,
                        userAgent = req.userAgent,
                        referer = req.referer,
                        threadCount = threads,
                        audioUrl = req.audioUrl
                    )
                    app.tabManager.dismissPendingDownload()
                    showDownloads = true
                }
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
                // Open silently in background without switching away or showing a Toast
                app.tabManager.createTab(
                    groupId = if (priv) TabGroup.PRIVATE_GROUP_ID else activeGroup.id,
                    isPrivate = priv,
                    initialUrl = url,
                    select = false
                )
            },
            onOpenInNewTabGroup = { url, _ ->
                // Open silently in a new Tab Group in background with zero popups/toasts
                app.tabManager.openUrlInNewTabGroup(url, inBackground = true)
            },
            onBookmarkUrl = { title, url ->
                app.browserDatabase.addOrUpdateBookmark(title, url, false)
                Toast.makeText(context, "Disimpan ke Bookmarks", Toast.LENGTH_SHORT).show()
            },
            onDownloadUrl = { url ->
                onRequestDownloadPermissions {
                    app.downloadEngine.enqueueDownload(url = url)
                    showDownloads = true
                }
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

    lastCrashReport?.let { crashText ->
        AlertDialog(
            onDismissRequest = { lastCrashReport = null },
            containerColor = theme.surface,
            titleContentColor = theme.onSurface,
            textContentColor = theme.onSurfaceMuted,
            title = {
                Text(
                    text = "Laporan Crash Terakhir",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "BrowserGuweh sempat tertutup tidak terduga. Salin log di bawah ini untuk perbaikan cepat:",
                        fontSize = 12.sp,
                        color = theme.onSurfaceMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.background,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Text(
                            text = crashText.take(1200),
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            color = theme.onSurface,
                            maxLines = 14,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        runCatching {
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("BrowserGuweh Crash Log", crashText))
                            Toast.makeText(context, "Log crash disalin ke clipboard", Toast.LENGTH_SHORT).show()
                        }
                        lastCrashReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent)
                ) {
                    Text("Salin Log")
                }
            },
            dismissButton = {
                TextButton(onClick = { lastCrashReport = null }) {
                    Text("Tutup", color = theme.onSurfaceMuted)
                }
            }
        )
    }
    }
}

@Composable
private fun RealBlurSamplerEffect(
    app: RacikodeApp,
    activeTab: BrowserTab,
    activityWindow: android.view.Window?,
    blurHolder: LiveBarBlurHolder,
    blurIntensity: Float,
    chromeUiStyle: com.racikode.browser.browser.ChromeUiStyle,
    suppressed: Boolean
) {
    val density = LocalDensity.current
    val scrollSettledVersion by app.tabManager.webScrollSettledVersion.collectAsState()

    LaunchedEffect(
        activeTab.id,
        activeTab.url,
        activeTab.isStartPage,
        activeTab.isLoading,
        activeTab.title,
        scrollSettledVersion,
        blurIntensity,
        chromeUiStyle,
        suppressed
    ) {
        if (suppressed) return@LaunchedEffect
        val stripPx = with(density) { 88.dp.roundToPx() }
        val sampleOnce = {
            val wv = app.tabManager.getActiveWebViewIfCreated()
            if (wv != null && wv.isAttachedToWindow && wv.width > 0 && wv.height > 0) {
                BackdropBlurEngine.captureEdgeBlurStripAsync(
                    window = activityWindow,
                    sourceView = wv,
                    isTop = true,
                    stripHeightPx = stripPx,
                    intensity = blurIntensity
                ) { img ->
                    if (blurHolder.enabled) blurHolder.topBarBlur = img
                }
                BackdropBlurEngine.captureEdgeBlurStripAsync(
                    window = activityWindow,
                    sourceView = wv,
                    isTop = false,
                    stripHeightPx = stripPx,
                    intensity = blurIntensity
                ) { img ->
                    if (blurHolder.enabled) blurHolder.bottomBarBlur = img
                }
            }
        }
        // Small settle delay ensures dismissed sheets/scrims are gone before capturing real web pixels
        delay(80L)
        sampleOnce()
        if (!activeTab.isLoading) {
            delay(480L)
            sampleOnce()
        }
    }
}
