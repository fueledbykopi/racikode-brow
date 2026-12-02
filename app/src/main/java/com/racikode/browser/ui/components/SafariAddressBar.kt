package com.racikode.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.ToolbarAction
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.sheets.toolbarActionIcon
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Authentic iOS 26 Safari Liquid Glass Address & Navigation Bar.
 * - COMPACT (Default): Single floating Liquid Glass row with dedicated Tabs orb:
 *   [ ‹ ]  [ ⬚  domain.com  ↻ ]  [ ⧉ N ]  [ ••• ]
 * - BOTTOM: Floating Liquid Glass address pill + classic iOS bottom toolbar
 * - TOP: Floating address pill at top + minimalist floating dock at bottom
 */
@Composable
fun SafariAddressBar(
    layout: SafariBarLayout,
    toolbarActions: List<ToolbarAction>,
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    eyeCareEnabled: Boolean,
    forceDarkWeb: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    detectedVideoCount: Int = 0,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onVideoGrabberTap: () -> Unit = {},
    onShieldsTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onBackTap: () -> Unit,
    onForwardTap: () -> Unit,
    onHomeTap: () -> Unit,
    onTogglePrivateTap: () -> Unit,
    onEyeCareTap: () -> Unit,
    onToggleDarkWebTap: () -> Unit,
    onToggleReaderTap: () -> Unit,
    onSettingsTap: () -> Unit,
    onShareTap: () -> Unit,
    onDownloadsTap: () -> Unit,
    onLibraryTap: () -> Unit,
    onTabsTap: () -> Unit,
    onMoreMenuTap: () -> Unit,
    onNewTabQuick: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val pillTextColor = if (tab.isPrivate) Color.White else theme.onSurface
    val pillMutedColor = if (tab.isPrivate) Color(0xFFB8B4CC) else theme.onSurfaceMuted
    val effectiveActions = toolbarActions.ifEmpty { ToolbarAction.DefaultActions }

    val dispatchAction: (ToolbarAction) -> Unit = { action ->
        when (action) {
            ToolbarAction.BACK -> onBackTap()
            ToolbarAction.FORWARD -> onForwardTap()
            ToolbarAction.HOME -> onHomeTap()
            ToolbarAction.NEW_TAB -> onNewTabQuick()
            ToolbarAction.TABS -> onTabsTap()
            ToolbarAction.PRIVATE_SWITCH -> onTogglePrivateTap()
            ToolbarAction.BOOKMARKS -> onLibraryTap()
            ToolbarAction.DOWNLOADS -> onDownloadsTap()
            ToolbarAction.VIDEO_GRABBER -> onVideoGrabberTap()
            ToolbarAction.SHIELDS -> onShieldsTap()
            ToolbarAction.EYE_CARE -> onEyeCareTap()
            ToolbarAction.DARK_MODE -> onToggleDarkWebTap()
            ToolbarAction.RELOAD -> onReloadOrStopTap()
            ToolbarAction.READER -> onToggleReaderTap()
            ToolbarAction.SETTINGS -> onSettingsTap()
            ToolbarAction.MORE -> onMoreMenuTap()
        }
    }

    if (layout == SafariBarLayout.COMPACT) {
        CompactIos26FloatingBar(
            toolbarActions = effectiveActions,
            tab = tab,
            activeGroup = activeGroup,
            tabCount = tabCount,
            tabBlockedCount = tabBlockedCount,
            shieldsEnabled = shieldsEnabled,
            eyeCareEnabled = eyeCareEnabled,
            forceDarkWeb = forceDarkWeb,
            activeDownloadCount = activeDownloadCount,
            activeDownloadProgress = activeDownloadProgress,
            detectedVideoCount = detectedVideoCount,
            isCollapsed = isCollapsed,
            swipeTabsEnabled = swipeTabsEnabled,
            pillTextColor = pillTextColor,
            pillMutedColor = pillMutedColor,
            onExpandBar = onExpandBar,
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onVideoGrabberTap = onVideoGrabberTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onActionTap = dispatchAction,
            onNewTabQuick = onNewTabQuick,
            onTabsTap = onTabsTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = modifier
        )
    } else if (layout == SafariBarLayout.BOTTOM) {
        BottomClassicSafariBar(
            toolbarActions = effectiveActions,
            tab = tab,
            activeGroup = activeGroup,
            tabCount = tabCount,
            tabBlockedCount = tabBlockedCount,
            shieldsEnabled = shieldsEnabled,
            eyeCareEnabled = eyeCareEnabled,
            forceDarkWeb = forceDarkWeb,
            activeDownloadCount = activeDownloadCount,
            activeDownloadProgress = activeDownloadProgress,
            detectedVideoCount = detectedVideoCount,
            isCollapsed = isCollapsed,
            swipeTabsEnabled = swipeTabsEnabled,
            pillTextColor = pillTextColor,
            pillMutedColor = pillMutedColor,
            onExpandBar = onExpandBar,
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onVideoGrabberTap = onVideoGrabberTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onActionTap = dispatchAction,
            onNewTabQuick = onNewTabQuick,
            onTabsTap = onTabsTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = modifier
        )
    } else {
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = modifier
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                LiquidGlassContainer(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                    isPrivate = tab.isPrivate
                ) {
                    SafariCustomizableIconRow(
                        actions = effectiveActions,
                        tab = tab,
                        activeGroup = activeGroup,
                        tabCount = tabCount,
                        tabBlockedCount = tabBlockedCount,
                        shieldsEnabled = shieldsEnabled,
                        eyeCareEnabled = eyeCareEnabled,
                        forceDarkWeb = forceDarkWeb,
                        activeDownloadCount = activeDownloadCount,
                        activeDownloadProgress = activeDownloadProgress,
                        detectedVideoCount = detectedVideoCount,
                        mutedColor = pillMutedColor,
                        onActionTap = dispatchAction,
                        onNewTabQuick = onNewTabQuick
                    )
                }
            }
        }
    }
}

@Composable
fun SafariTopAddressPill(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabBlockedCount: Int,
    detectedVideoCount: Int = 0,
    shieldsEnabled: Boolean,
    swipeTabsEnabled: Boolean,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onVideoGrabberTap: () -> Unit = {},
    onReloadOrStopTap: () -> Unit,
    onTabsTap: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val pillTextColor = if (tab.isPrivate) Color.White else theme.onSurface
    val pillMutedColor = if (tab.isPrivate) Color(0xFFB8B4CC) else theme.onSurfaceMuted

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        InteractiveSafariAddressPill(
            tab = tab,
            activeGroup = activeGroup,
            tabBlockedCount = tabBlockedCount,
            detectedVideoCount = detectedVideoCount,
            shieldsEnabled = shieldsEnabled,
            isCollapsed = false,
            swipeTabsEnabled = swipeTabsEnabled,
            textColor = pillTextColor,
            mutedColor = pillMutedColor,
            onExpandBar = {},
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onVideoGrabberTap = onVideoGrabberTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onSwipeUpTabs = onTabsTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Apple iOS 26 Liquid Glass Compact Floating Dock with customizable orb icons:
 * [ Left Orb ]  [ ⬚  domain.com  ↻ ]  [ Right Orbs (up to 3) ]
 */
@Composable
private fun CompactIos26FloatingBar(
    toolbarActions: List<ToolbarAction>,
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    eyeCareEnabled: Boolean,
    forceDarkWeb: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    detectedVideoCount: Int,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    pillTextColor: Color,
    pillMutedColor: Color,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onVideoGrabberTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onActionTap: (ToolbarAction) -> Unit,
    onNewTabQuick: () -> Unit,
    onTabsTap: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val haptics = LocalHapticFeedback.current
    val horizontalPad by animateDpAsState(
        targetValue = if (isCollapsed) 78.dp else 10.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ios26_compact_pad"
    )
    val leftAction = toolbarActions.firstOrNull() ?: ToolbarAction.BACK
    // Pick up to 3 right orbs (preferring the tail items so TABS / MORE stay visible when user picks 5-6 items)
    val remaining = toolbarActions.drop(1)
    val rightActions = if (remaining.size <= 3) remaining else remaining.takeLast(3)
    val orbSize = if (rightActions.size >= 3) 40.dp else 44.dp
    val orbSpacing = if (rightActions.size >= 3) 6.dp else 8.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        theme.background.copy(alpha = if (isCollapsed) 0.16f else 0.42f),
                        theme.background.copy(alpha = if (isCollapsed) 0.30f else 0.72f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = horizontalPad, vertical = if (isCollapsed) 6.dp else 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(orbSpacing)
        ) {
            // 1. Left Customizable Liquid Glass Orb
            AnimatedVisibility(
                visible = !isCollapsed,
                enter = fadeIn() + scaleIn(initialScale = 0.82f),
                exit = fadeOut() + scaleOut(targetScale = 0.82f)
            ) {
                CompactToolbarOrb(
                    action = leftAction,
                    orbSize = orbSize,
                    tab = tab,
                    activeGroup = activeGroup,
                    tabCount = tabCount,
                    tabBlockedCount = tabBlockedCount,
                    shieldsEnabled = shieldsEnabled,
                    eyeCareEnabled = eyeCareEnabled,
                    forceDarkWeb = forceDarkWeb,
                    activeDownloadCount = activeDownloadCount,
                    activeDownloadProgress = activeDownloadProgress,
                    detectedVideoCount = detectedVideoCount,
                    pillTextColor = pillTextColor,
                    pillMutedColor = pillMutedColor,
                    onClick = { onActionTap(leftAction) },
                    onLongClick = if (leftAction == ToolbarAction.TABS) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onNewTabQuick()
                        }
                    } else null
                )
            }

            // 2. Center Floating Liquid Glass Address Pill
            InteractiveSafariAddressPill(
                tab = tab,
                activeGroup = activeGroup,
                tabBlockedCount = tabBlockedCount,
                detectedVideoCount = detectedVideoCount,
                shieldsEnabled = shieldsEnabled,
                isCollapsed = isCollapsed,
                swipeTabsEnabled = swipeTabsEnabled,
                textColor = pillTextColor,
                mutedColor = pillMutedColor,
                onExpandBar = onExpandBar,
                onAddressTap = onAddressTap,
                onPageMenuTap = onPageMenuTap,
                onVideoGrabberTap = onVideoGrabberTap,
                onReloadOrStopTap = onReloadOrStopTap,
                onSwipeUpTabs = onTabsTap,
                onSwipeTabDelta = onSwipeTabDelta,
                modifier = Modifier.weight(1f)
            )

            // 3. Right Customizable Liquid Glass Orbs
            rightActions.forEach { action ->
                AnimatedVisibility(
                    visible = !isCollapsed,
                    enter = fadeIn() + scaleIn(initialScale = 0.82f),
                    exit = fadeOut() + scaleOut(targetScale = 0.82f)
                ) {
                    CompactToolbarOrb(
                        action = action,
                        orbSize = orbSize,
                        tab = tab,
                        activeGroup = activeGroup,
                        tabCount = tabCount,
                        tabBlockedCount = tabBlockedCount,
                        shieldsEnabled = shieldsEnabled,
                        eyeCareEnabled = eyeCareEnabled,
                        forceDarkWeb = forceDarkWeb,
                        activeDownloadCount = activeDownloadCount,
                        activeDownloadProgress = activeDownloadProgress,
                        detectedVideoCount = detectedVideoCount,
                        pillTextColor = pillTextColor,
                        pillMutedColor = pillMutedColor,
                        onClick = { onActionTap(action) },
                        onLongClick = if (action == ToolbarAction.TABS) {
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNewTabQuick()
                            }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToolbarOrb(
    action: ToolbarAction,
    orbSize: androidx.compose.ui.unit.Dp,
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    eyeCareEnabled: Boolean,
    forceDarkWeb: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    detectedVideoCount: Int = 0,
    pillTextColor: Color,
    pillMutedColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val theme = LocalBrowserTheme.current
    val enabled = isToolbarActionEnabled(action, tab)
    val groupAccent = if (!activeGroup.isDefault && !activeGroup.isPrivate) Color(activeGroup.colorHex) else null

    val iconTint = resolveToolbarActionTint(
        action = action,
        enabled = enabled,
        tab = tab,
        shieldsEnabled = shieldsEnabled,
        eyeCareEnabled = eyeCareEnabled,
        forceDarkWeb = forceDarkWeb,
        defaultTint = pillTextColor,
        mutedTint = pillMutedColor
    )

    LiquidGlassCircleButton(
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        size = orbSize,
        isPrivate = tab.isPrivate,
        accentFill = if (action == ToolbarAction.PRIVATE_SWITCH && tab.isPrivate) Color(0xFF6D28D9) else null
    ) {
        when (action) {
            ToolbarAction.TABS -> {
                SafariTabsGlyph(
                    tabCount = tabCount,
                    color = pillTextColor,
                    groupAccentColor = groupAccent
                )
            }
            ToolbarAction.MORE, ToolbarAction.DOWNLOADS -> {
                Box(contentAlignment = Alignment.Center) {
                    if (activeDownloadCount > 0) {
                        CircularProgressIndicator(
                            progress = { activeDownloadProgress.coerceIn(0.08f, 1f) },
                            modifier = Modifier.size(orbSize - 10.dp),
                            color = theme.primaryAccent,
                            trackColor = theme.glassBorder,
                            strokeWidth = 2.dp
                        )
                    }
                    SafariActionGlyph(action = action, tab = tab, tint = iconTint, size = 20.dp)
                }
            }
            ToolbarAction.VIDEO_GRABBER -> {
                Box(contentAlignment = Alignment.Center) {
                    SafariActionGlyph(action = action, tab = tab, tint = iconTint, size = 20.dp)
                    if (detectedVideoCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(theme.primaryAccent)
                        )
                    }
                }
            }
            ToolbarAction.SHIELDS -> {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = action.label,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                    if (shieldsEnabled && tabBlockedCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(theme.shieldGreen)
                        )
                    }
                }
            }
            else -> {
                SafariActionGlyph(action = action, tab = tab, tint = iconTint, size = 20.dp)
            }
        }
    }
}

@Composable
private fun SafariActionGlyph(
    action: ToolbarAction,
    tab: BrowserTab,
    tint: Color,
    size: androidx.compose.ui.unit.Dp = 22.dp
) {
    when (action) {
        ToolbarAction.BACK -> SafariChevronBackIcon(tint = tint, size = size)
        ToolbarAction.FORWARD -> SafariChevronForwardIcon(tint = tint, size = size)
        ToolbarAction.BOOKMARKS -> SafariOpenBookIcon(tint = tint, size = size)
        ToolbarAction.SETTINGS -> SafariSettingsGearIcon(tint = tint, size = size)
        ToolbarAction.MORE -> SafariEllipsisDotsIcon(tint = tint, size = size)
        ToolbarAction.RELOAD -> {
            if (tab.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Stop",
                    tint = tint,
                    modifier = Modifier.size(size - 2.dp)
                )
            } else {
                SafariReloadArrowIcon(tint = tint, size = size - 2.dp)
            }
        }
        else -> {
            Icon(
                imageVector = toolbarActionIcon(action),
                contentDescription = action.label,
                tint = tint,
                modifier = Modifier.size(size - 1.dp)
            )
        }
    }
}

@Composable
private fun BottomClassicSafariBar(
    toolbarActions: List<ToolbarAction>,
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    eyeCareEnabled: Boolean,
    forceDarkWeb: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    detectedVideoCount: Int,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    pillTextColor: Color,
    pillMutedColor: Color,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onVideoGrabberTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onActionTap: (ToolbarAction) -> Unit,
    onNewTabQuick: () -> Unit,
    onTabsTap: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isCollapsed) Color.Transparent
                else if (tab.isPrivate) theme.privatePill.copy(alpha = 0.94f)
                else theme.glassPill.copy(alpha = 0.94f)
            )
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!isCollapsed) {
            HorizontalDivider(
                color = theme.glassBorder.copy(alpha = if (theme.isDark) 0.45f else 0.55f),
                thickness = 0.5.dp
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isCollapsed) 68.dp else 14.dp,
                    vertical = if (isCollapsed) 6.dp else 8.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            InteractiveSafariAddressPill(
                tab = tab,
                activeGroup = activeGroup,
                tabBlockedCount = tabBlockedCount,
                detectedVideoCount = detectedVideoCount,
                shieldsEnabled = shieldsEnabled,
                isCollapsed = isCollapsed,
                swipeTabsEnabled = swipeTabsEnabled,
                textColor = pillTextColor,
                mutedColor = pillMutedColor,
                onExpandBar = onExpandBar,
                onAddressTap = onAddressTap,
                onPageMenuTap = onPageMenuTap,
                onVideoGrabberTap = onVideoGrabberTap,
                onReloadOrStopTap = onReloadOrStopTap,
                onSwipeUpTabs = onTabsTap,
                onSwipeTabDelta = onSwipeTabDelta,
                modifier = Modifier.fillMaxWidth()
            )

            AnimatedVisibility(visible = !isCollapsed) {
                SafariCustomizableIconRow(
                    actions = toolbarActions,
                    tab = tab,
                    activeGroup = activeGroup,
                    tabCount = tabCount,
                    tabBlockedCount = tabBlockedCount,
                    shieldsEnabled = shieldsEnabled,
                    eyeCareEnabled = eyeCareEnabled,
                    forceDarkWeb = forceDarkWeb,
                    activeDownloadCount = activeDownloadCount,
                    activeDownloadProgress = activeDownloadProgress,
                    detectedVideoCount = detectedVideoCount,
                    mutedColor = pillMutedColor,
                    onActionTap = onActionTap,
                    onNewTabQuick = onNewTabQuick,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SafariCustomizableIconRow(
    actions: List<ToolbarAction>,
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    eyeCareEnabled: Boolean,
    forceDarkWeb: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    detectedVideoCount: Int = 0,
    mutedColor: Color,
    onActionTap: (ToolbarAction) -> Unit,
    onNewTabQuick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val haptics = LocalHapticFeedback.current
    val groupAccent = if (!activeGroup.isDefault && !activeGroup.isPrivate) Color(activeGroup.colorHex) else null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        actions.forEach { action ->
            val enabled = isToolbarActionEnabled(action, tab)
            val tint = resolveToolbarActionTint(
                action = action,
                enabled = enabled,
                tab = tab,
                shieldsEnabled = shieldsEnabled,
                eyeCareEnabled = eyeCareEnabled,
                forceDarkWeb = forceDarkWeb,
                defaultTint = theme.primaryAccent,
                mutedTint = mutedColor
            )
            if (action == ToolbarAction.TABS) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = { onActionTap(action) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNewTabQuick()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeDownloadCount > 0) {
                        CircularProgressIndicator(
                            progress = { activeDownloadProgress.coerceIn(0.08f, 1f) },
                            modifier = Modifier.size(32.dp),
                            color = theme.primaryAccent,
                            trackColor = theme.glassBorder,
                            strokeWidth = 2.dp
                        )
                    }
                    SafariTabsGlyph(
                        tabCount = tabCount,
                        color = theme.primaryAccent,
                        groupAccentColor = groupAccent
                    )
                }
            } else {
                IconButton(
                    onClick = { onActionTap(action) },
                    enabled = enabled,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (action == ToolbarAction.DOWNLOADS && activeDownloadCount > 0) {
                            CircularProgressIndicator(
                                progress = { activeDownloadProgress.coerceIn(0.08f, 1f) },
                                modifier = Modifier.size(30.dp),
                                color = theme.primaryAccent,
                                trackColor = theme.glassBorder,
                                strokeWidth = 2.dp
                            )
                        }
                        SafariActionGlyph(action = action, tab = tab, tint = tint, size = 22.dp)
                        if (action == ToolbarAction.SHIELDS && shieldsEnabled && tabBlockedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(theme.shieldGreen)
                            )
                        }
                        if (action == ToolbarAction.VIDEO_GRABBER && detectedVideoCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(theme.primaryAccent)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isToolbarActionEnabled(action: ToolbarAction, tab: BrowserTab): Boolean = when (action) {
    ToolbarAction.BACK -> tab.canGoBack || !tab.isStartPage
    ToolbarAction.FORWARD -> tab.canGoForward
    ToolbarAction.READER -> !tab.isStartPage
    ToolbarAction.RELOAD -> !tab.isStartPage
    ToolbarAction.VIDEO_GRABBER -> !tab.isStartPage
    else -> true
}

@Composable
private fun resolveToolbarActionTint(
    action: ToolbarAction,
    enabled: Boolean,
    tab: BrowserTab,
    shieldsEnabled: Boolean,
    eyeCareEnabled: Boolean,
    forceDarkWeb: Boolean,
    defaultTint: Color,
    mutedTint: Color
): Color {
    val theme = LocalBrowserTheme.current
    if (!enabled) return mutedTint.copy(alpha = 0.35f)
    return when (action) {
        ToolbarAction.PRIVATE_SWITCH -> if (tab.isPrivate) Color.White else defaultTint
        ToolbarAction.SHIELDS -> if (shieldsEnabled) theme.shieldGreen else mutedTint
        ToolbarAction.EYE_CARE -> if (eyeCareEnabled) Color(0xFFFF9500) else defaultTint
        ToolbarAction.DARK_MODE -> if (forceDarkWeb) theme.primaryAccent else defaultTint
        else -> defaultTint
    }
}

@Composable
private fun InteractiveSafariAddressPill(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabBlockedCount: Int,
    detectedVideoCount: Int = 0,
    shieldsEnabled: Boolean,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    textColor: Color,
    mutedColor: Color,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onVideoGrabberTap: () -> Unit = {},
    onReloadOrStopTap: () -> Unit,
    onSwipeUpTabs: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val haptics = LocalHapticFeedback.current

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_drag_x"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_drag_y"
    )

    val pillHeight by animateDpAsState(
        targetValue = if (isCollapsed) 32.dp else 44.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_height"
    )

    val displayDomain = if (tab.isStartPage) {
        when {
            tab.isPrivate -> "Search or enter website"
            !activeGroup.isDefault -> activeGroup.name
            else -> "Search or enter website"
        }
    } else {
        UrlUtils.formatDisplayHost(tab.url)
    }

    val isHttps = tab.url.startsWith("https://", ignoreCase = true)

    LiquidGlassContainer(
        modifier = modifier
            .offset { IntOffset(animatedOffsetX.roundToInt(), animatedOffsetY.roundToInt()) }
            .then(
                if (!isCollapsed) {
                    Modifier.pointerInput(tab.id, swipeTabsEnabled) {
                        detectDragGestures(
                            onDragEnd = {
                                if (dragY < -54f && abs(dragY) > abs(dragX)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipeUpTabs()
                                } else if (swipeTabsEnabled && dragX < -72f) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwipeTabDelta(1)
                                } else if (swipeTabsEnabled && dragX > 72f) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwipeTabDelta(-1)
                                }
                                dragX = 0f
                                dragY = 0f
                            },
                            onDragCancel = {
                                dragX = 0f
                                dragY = 0f
                            },
                            onDrag = { _, dragAmount ->
                                dragX = (dragX + dragAmount.x).coerceIn(-120f, 120f)
                                dragY = (dragY + dragAmount.y).coerceIn(-86f, 12f)
                            }
                        )
                    }
                } else Modifier
            ),
        shape = RoundedCornerShape(50),
        isPrivate = tab.isPrivate,
        elevation = if (isCollapsed) 10.dp else 16.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pillHeight)
                    .clickable {
                        if (isCollapsed) onExpandBar() else onAddressTap()
                    }
                    .padding(horizontal = if (isCollapsed) 12.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isCollapsed) {
                    // Left: Authentic iOS 18/26 Safari Page Menu glyph
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onPageMenuTap() },
                        contentAlignment = Alignment.Center
                    ) {
                        SafariPageSettingsIcon(
                            tint = mutedColor,
                            size = 16.dp
                        )
                        if (shieldsEnabled && tabBlockedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(theme.shieldGreen)
                            )
                        }
                    }
                }

                // Centered Domain / Search Prompt
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (!tab.isStartPage || tab.isPrivate || !activeGroup.isDefault) {
                        if (!activeGroup.isDefault && !activeGroup.isPrivate && tab.isStartPage) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeGroup.colorHex))
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        } else {
                            Icon(
                                imageVector = when {
                                    tab.isPrivate -> Icons.Rounded.VisibilityOff
                                    isHttps -> Icons.Rounded.Lock
                                    else -> Icons.Rounded.LockOpen
                                },
                                contentDescription = null,
                                tint = when {
                                    tab.isPrivate -> mutedColor
                                    isHttps -> mutedColor
                                    else -> theme.dangerRed
                                },
                                modifier = Modifier.size(if (isCollapsed) 11.dp else 12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = mutedColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    Text(
                        text = displayDomain,
                        color = if (tab.isStartPage && activeGroup.isDefault) mutedColor else textColor,
                        fontSize = if (isCollapsed) 12.sp else 13.5.sp,
                        fontWeight = if (tab.isStartPage && activeGroup.isDefault) FontWeight.Normal else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isCollapsed) {
                    if (!tab.isStartPage) {
                        if (detectedVideoCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = theme.primaryAccent.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onVideoGrabberTap() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OndemandVideo,
                                        contentDescription = "Videos detected",
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$detectedVideoCount",
                                        color = theme.primaryAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onReloadOrStopTap() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (tab.isLoading) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Stop",
                                    tint = mutedColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                SafariReloadArrowIcon(
                                    tint = mutedColor,
                                    size = 16.dp
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(26.dp))
                    }
                }
            }

            if (tab.isLoading && tab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { tab.progress / 100f },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(2.dp)
                        .clip(CircleShape),
                    color = theme.primaryAccent,
                    trackColor = Color.Transparent
                )
            }
        }
    }
}

@Composable
fun SafariEllipsisMenu(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    activeDownloadCount: Int,
    detectedVideoCount: Int = 0,
    isBookmarked: Boolean,
    eyeCareEnabled: Boolean,
    themeName: String,
    onForward: () -> Unit,
    onShare: () -> Unit,
    onBookmark: () -> Unit,
    onShields: () -> Unit,
    onAllTabs: () -> Unit,
    onTabGroups: () -> Unit,
    onNewTab: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onEyeCare: () -> Unit,
    onCustomizeToolbar: () -> Unit,
    onLibrary: () -> Unit,
    onDownloads: () -> Unit,
    onVideoGrabber: () -> Unit = {},
    onToggleReader: () -> Unit,
    onToggleDesktop: () -> Unit,
    onFindInPage: () -> Unit,
    onThemes: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val textColor = theme.onSurface
    val mutedColor = theme.onSurfaceMuted

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(end = 14.dp, bottom = 68.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        LiquidGlassContainer(
            modifier = Modifier
                .width(268.dp)
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            isPrivate = tab.isPrivate,
            tintOverride = if (theme.isDark) theme.surfaceElevated.copy(alpha = 0.94f) else Color(0xF2FFFFFF),
            elevation = 22.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PopoverQuickCircle(
                        icon = Icons.Rounded.ArrowForwardIos,
                        label = "Forward",
                        enabled = tab.canGoForward,
                        tint = if (tab.canGoForward) textColor else mutedColor.copy(alpha = 0.35f),
                        onClick = { onForward(); onDismiss() }
                    )
                    PopoverQuickCircle(
                        icon = Icons.Rounded.IosShare,
                        label = "Share",
                        tint = textColor,
                        onClick = { onShare(); onDismiss() }
                    )
                    PopoverQuickCircle(
                        icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        label = "Save",
                        tint = if (isBookmarked) theme.primaryAccent else textColor,
                        onClick = { onBookmark(); onDismiss() }
                    )
                    PopoverQuickCircle(
                        icon = Icons.Rounded.VerifiedUser,
                        label = if (tabBlockedCount > 0) "$tabBlockedCount" else "Shields",
                        tint = theme.shieldGreen,
                        onClick = { onDismiss(); onShields() }
                    )
                }

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.55f), thickness = 0.5.dp)

                PopoverMenuRow(
                    icon = Icons.Rounded.Layers,
                    title = "All Tabs",
                    trailing = "$tabCount",
                    accentTrailing = true,
                    onClick = { onDismiss(); onAllTabs() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.GridView,
                    title = "Tab Groups",
                    trailing = activeGroup.name,
                    onClick = { onDismiss(); onTabGroups() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.Add,
                    title = "New Tab",
                    onClick = { onNewTab(); onDismiss() }
                )
                PopoverMenuRow(
                    icon = if (tab.isPrivate) Icons.Rounded.Public else Icons.Rounded.VisibilityOff,
                    title = if (tab.isPrivate) "Switch to Normal Tabs" else "Switch to Private Mode",
                    trailing = if (tab.isPrivate) "Normal" else "Private",
                    accentTrailing = true,
                    onClick = { onTogglePrivateMode(); onDismiss() }
                )

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.55f), thickness = 0.5.dp)

                PopoverMenuRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Eye Care & Dimmer",
                    trailing = if (eyeCareEnabled) "ON" else null,
                    accentTrailing = eyeCareEnabled,
                    onClick = { onDismiss(); onEyeCare() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.Tune,
                    title = "Customize Toolbar",
                    onClick = { onDismiss(); onCustomizeToolbar() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.Bookmarks,
                    title = "Bookmarks & History",
                    onClick = { onDismiss(); onLibrary() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.DownloadForOffline,
                    title = "Downloads",
                    trailing = if (activeDownloadCount > 0) "$activeDownloadCount active" else null,
                    accentTrailing = activeDownloadCount > 0,
                    onClick = { onDismiss(); onDownloads() }
                )

                if (!tab.isStartPage) {
                    HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.55f), thickness = 0.5.dp)
                    PopoverMenuRow(
                        icon = Icons.Rounded.OndemandVideo,
                        title = "Video Grabber",
                        trailing = if (detectedVideoCount > 0) "$detectedVideoCount video" else "Scan",
                        accentTrailing = detectedVideoCount > 0,
                        onClick = { onDismiss(); onVideoGrabber() }
                    )
                    PopoverMenuRow(
                        icon = Icons.Rounded.MenuBook,
                        title = if (tab.isReaderMode) "Exit Reader" else "Show Reader",
                        onClick = { onToggleReader(); onDismiss() }
                    )
                    PopoverMenuRow(
                        icon = if (tab.isDesktopMode) Icons.Rounded.PhoneAndroid else Icons.Rounded.DesktopWindows,
                        title = if (tab.isDesktopMode) "Mobile Website" else "Desktop Website",
                        onClick = { onToggleDesktop(); onDismiss() }
                    )
                    PopoverMenuRow(
                        icon = Icons.Rounded.FindInPage,
                        title = "Find on Page",
                        onClick = { onFindInPage(); onDismiss() }
                    )
                }

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.55f), thickness = 0.5.dp)

                PopoverMenuRow(
                    icon = Icons.Rounded.Palette,
                    title = "Themes",
                    trailing = themeName,
                    onClick = { onDismiss(); onThemes() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.Settings,
                    title = "Settings",
                    onClick = { onDismiss(); onSettings() }
                )
            }
        }
    }
}

@Composable
private fun PopoverQuickCircle(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = theme.onSurfaceMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PopoverMenuRow(
    icon: ImageVector,
    title: String,
    trailing: String? = null,
    accentTrailing: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = theme.onSurface,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            color = theme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!trailing.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (accentTrailing) theme.primaryAccent.copy(alpha = 0.16f) else Color.Transparent
            ) {
                Text(
                    text = trailing,
                    color = if (accentTrailing) theme.primaryAccent else theme.onSurfaceMuted,
                    fontSize = 12.sp,
                    fontWeight = if (accentTrailing) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = if (accentTrailing) 7.dp else 0.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }
    }
}
