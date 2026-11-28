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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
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
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Authentic iOS 26 Safari Liquid Glass Address & Navigation Bar.
 * Supports all 3 official iOS Safari layouts:
 * - COMPACT (Default iOS 26): Floating [ ‹ ]  [ ⬚  domain.com  ↻ ]  [ ••• ] single row
 * - BOTTOM (iOS 18/26 Bottom): Floating Liquid Glass pill + single-row iOS controls
 * - TOP: Floating address pill at top + minimalist floating controls at bottom
 */
@Composable
fun SafariAddressBar(
    layout: SafariBarLayout,
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onShieldsTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onBackTap: () -> Unit,
    onForwardTap: () -> Unit,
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
    val pillMutedColor = if (tab.isPrivate) Color(0xFFB3ACC8) else theme.onSurfaceMuted

    if (layout == SafariBarLayout.COMPACT) {
        CompactIos26FloatingBar(
            tab = tab,
            activeGroup = activeGroup,
            tabBlockedCount = tabBlockedCount,
            shieldsEnabled = shieldsEnabled,
            activeDownloadCount = activeDownloadCount,
            activeDownloadProgress = activeDownloadProgress,
            isCollapsed = isCollapsed,
            swipeTabsEnabled = swipeTabsEnabled,
            pillTextColor = pillTextColor,
            pillMutedColor = pillMutedColor,
            onExpandBar = onExpandBar,
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onBackTap = onBackTap,
            onTabsTap = onTabsTap,
            onMoreMenuTap = onMoreMenuTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = modifier
        )
    } else if (layout == SafariBarLayout.BOTTOM) {
        BottomClassicSafariBar(
            tab = tab,
            activeGroup = activeGroup,
            tabCount = tabCount,
            tabBlockedCount = tabBlockedCount,
            shieldsEnabled = shieldsEnabled,
            activeDownloadCount = activeDownloadCount,
            activeDownloadProgress = activeDownloadProgress,
            isCollapsed = isCollapsed,
            swipeTabsEnabled = swipeTabsEnabled,
            pillTextColor = pillTextColor,
            pillMutedColor = pillMutedColor,
            onExpandBar = onExpandBar,
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onBackTap = onBackTap,
            onForwardTap = onForwardTap,
            onShareTap = onShareTap,
            onLibraryTap = onLibraryTap,
            onTabsTap = onTabsTap,
            onNewTabQuick = onNewTabQuick,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = modifier
        )
    } else {
        // TOP layout: bottom floating navigation dock (top pill rendered separately in BrowserScreen)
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
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                LiquidGlassContainer(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                    isPrivate = tab.isPrivate
                ) {
                    SafariClassicIconRow(
                        tab = tab,
                        tabCount = tabCount,
                        activeDownloadCount = activeDownloadCount,
                        activeDownloadProgress = activeDownloadProgress,
                        textColor = pillTextColor,
                        mutedColor = pillMutedColor,
                        onBackTap = onBackTap,
                        onForwardTap = onForwardTap,
                        onShareTap = onShareTap,
                        onLibraryTap = onLibraryTap,
                        onTabsTap = onTabsTap,
                        onNewTabQuick = onNewTabQuick
                    )
                }
            }
        }
    }
}

/**
 * Top Address Pill used when user chooses Safari "Top" layout.
 */
@Composable
fun SafariTopAddressPill(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    swipeTabsEnabled: Boolean,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onTabsTap: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val pillTextColor = if (tab.isPrivate) Color.White else theme.onSurface
    val pillMutedColor = if (tab.isPrivate) Color(0xFFB3ACC8) else theme.onSurfaceMuted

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
            shieldsEnabled = shieldsEnabled,
            isCollapsed = false,
            swipeTabsEnabled = swipeTabsEnabled,
            textColor = pillTextColor,
            mutedColor = pillMutedColor,
            onExpandBar = {},
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onSwipeUpTabs = onTabsTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * TRUE iOS 26 Safari Compact Liquid Glass Floating Row:
 * [ ‹ ]   [ ⬚  domain.com  ↻ ]   [ ••• ]
 */
@Composable
private fun CompactIos26FloatingBar(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    pillTextColor: Color,
    pillMutedColor: Color,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onBackTap: () -> Unit,
    onTabsTap: () -> Unit,
    onMoreMenuTap: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val horizontalPad by animateDpAsState(
        targetValue = if (isCollapsed) 76.dp else 14.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ios26_compact_pad"
    )
    val canBack = tab.canGoBack || !tab.isStartPage

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = horizontalPad, vertical = if (isCollapsed) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Detached Left Liquid Glass Circle: Back ‹
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f)
        ) {
            LiquidGlassCircleButton(
                onClick = onBackTap,
                enabled = canBack,
                size = 46.dp,
                isPrivate = tab.isPrivate
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBackIosNew,
                    contentDescription = "Back",
                    tint = if (canBack) pillTextColor else pillMutedColor.copy(alpha = 0.38f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Center Floating Liquid Glass Address Pill
        InteractiveSafariAddressPill(
            tab = tab,
            activeGroup = activeGroup,
            tabBlockedCount = tabBlockedCount,
            shieldsEnabled = shieldsEnabled,
            isCollapsed = isCollapsed,
            swipeTabsEnabled = swipeTabsEnabled,
            textColor = pillTextColor,
            mutedColor = pillMutedColor,
            onExpandBar = onExpandBar,
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onSwipeUpTabs = onTabsTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = Modifier.weight(1f)
        )

        // Detached Right Liquid Glass Circle: ••• More Menu (Long-press = instant Tabs!)
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f)
        ) {
            LiquidGlassCircleButton(
                onClick = onMoreMenuTap,
                onLongClick = onTabsTap,
                size = 46.dp,
                isPrivate = tab.isPrivate
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (activeDownloadCount > 0) {
                        CircularProgressIndicator(
                            progress = { activeDownloadProgress.coerceIn(0.08f, 1f) },
                            modifier = Modifier.size(34.dp),
                            color = theme.primaryAccent,
                            trackColor = theme.glassBorder,
                            strokeWidth = 2.dp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More",
                        tint = pillTextColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Safari "Bottom" Layout: Floating Liquid Glass pill + single classic iOS bottom row.
 */
@Composable
private fun BottomClassicSafariBar(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    pillTextColor: Color,
    pillMutedColor: Color,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onBackTap: () -> Unit,
    onForwardTap: () -> Unit,
    onShareTap: () -> Unit,
    onLibraryTap: () -> Unit,
    onTabsTap: () -> Unit,
    onNewTabQuick: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isCollapsed) Color.Transparent
                else if (tab.isPrivate) theme.privatePill.copy(alpha = 0.82f)
                else theme.glassPill.copy(alpha = 0.84f)
            )
            .navigationBarsPadding()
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
            shieldsEnabled = shieldsEnabled,
            isCollapsed = isCollapsed,
            swipeTabsEnabled = swipeTabsEnabled,
            textColor = pillTextColor,
            mutedColor = pillMutedColor,
            onExpandBar = onExpandBar,
            onAddressTap = onAddressTap,
            onPageMenuTap = onPageMenuTap,
            onReloadOrStopTap = onReloadOrStopTap,
            onSwipeUpTabs = onTabsTap,
            onSwipeTabDelta = onSwipeTabDelta,
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedVisibility(visible = !isCollapsed) {
            SafariClassicIconRow(
                tab = tab,
                tabCount = tabCount,
                activeDownloadCount = activeDownloadCount,
                activeDownloadProgress = activeDownloadProgress,
                textColor = pillTextColor,
                mutedColor = pillMutedColor,
                onBackTap = onBackTap,
                onForwardTap = onForwardTap,
                onShareTap = onShareTap,
                onLibraryTap = onLibraryTap,
                onTabsTap = onTabsTap,
                onNewTabQuick = onNewTabQuick,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SafariClassicIconRow(
    tab: BrowserTab,
    tabCount: Int,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    textColor: Color,
    mutedColor: Color,
    onBackTap: () -> Unit,
    onForwardTap: () -> Unit,
    onShareTap: () -> Unit,
    onLibraryTap: () -> Unit,
    onTabsTap: () -> Unit,
    onNewTabQuick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val haptics = LocalHapticFeedback.current
    val canBack = tab.canGoBack || !tab.isStartPage

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBackTap, enabled = canBack) {
            Icon(
                imageVector = Icons.Rounded.ArrowBackIosNew,
                contentDescription = "Back",
                tint = if (canBack) theme.primaryAccent else mutedColor.copy(alpha = 0.35f),
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onForwardTap, enabled = tab.canGoForward) {
            Icon(
                imageVector = Icons.Rounded.ArrowForwardIos,
                contentDescription = "Forward",
                tint = if (tab.canGoForward) theme.primaryAccent else mutedColor.copy(alpha = 0.35f),
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onShareTap) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Share",
                tint = theme.primaryAccent,
                modifier = Modifier.size(21.dp)
            )
        }
        IconButton(onClick = onLibraryTap) {
            Icon(
                imageVector = Icons.Rounded.Bookmarks,
                contentDescription = "Bookmarks",
                tint = theme.primaryAccent,
                modifier = Modifier.size(21.dp)
            )
        }
        // Safari Overlapping-Squares Tabs Icon
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    onClick = onTabsTap,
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
                    modifier = Modifier.size(30.dp),
                    color = theme.primaryAccent,
                    trackColor = theme.glassBorder,
                    strokeWidth = 2.dp
                )
            }
            Box(
                modifier = Modifier
                    .size(21.dp)
                    .border(1.8.dp, theme.primaryAccent, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (tabCount > 99) "99" else tabCount.toString(),
                    color = theme.primaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun InteractiveSafariAddressPill(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    textColor: Color,
    mutedColor: Color,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onPageMenuTap: () -> Unit,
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
        targetValue = if (isCollapsed) 32.dp else 46.dp,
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
                                if (dragY < -58f && abs(dragY) > abs(dragX)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipeUpTabs()
                                } else if (swipeTabsEnabled && dragX < -78f) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwipeTabDelta(1)
                                } else if (swipeTabsEnabled && dragX > 78f) {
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
                                dragX = (dragX + dragAmount.x).coerceIn(-130f, 130f)
                                dragY = (dragY + dragAmount.y).coerceIn(-90f, 12f)
                            }
                        )
                    }
                } else Modifier
            ),
        shape = RoundedCornerShape(50),
        isPrivate = tab.isPrivate,
        elevation = if (isCollapsed) 8.dp else 14.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pillHeight)
                    .clickable {
                        if (isCollapsed) onExpandBar() else onAddressTap()
                    }
                    .padding(horizontal = if (isCollapsed) 12.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isCollapsed) {
                    // Left: Iconic Safari Page Menu / Shields Button
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onPageMenuTap() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Page Settings",
                            tint = mutedColor,
                            modifier = Modifier.size(17.dp)
                        )
                        if (shieldsEnabled && tabBlockedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(theme.shieldGreen)
                            )
                        }
                    }
                }

                // Centered Domain / Search Prompt (Authentic iOS Safari alignment)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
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
                            Spacer(modifier = Modifier.width(6.dp))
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
                                modifier = Modifier.size(if (isCollapsed) 11.dp else 13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = mutedColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }

                    Text(
                        text = displayDomain,
                        color = if (tab.isStartPage && activeGroup.isDefault) mutedColor else textColor,
                        fontSize = if (isCollapsed) 12.sp else 14.sp,
                        fontWeight = if (tab.isStartPage && activeGroup.isDefault) FontWeight.Normal else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isCollapsed) {
                    // Right: Subtle Reload/Stop or spacer to keep text perfectly centered
                    if (!tab.isStartPage) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onReloadOrStopTap() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (tab.isLoading) "Stop" else "Reload",
                                tint = mutedColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(32.dp))
                    }
                }
            }

            // Hairline loading progress bar tucked neatly at bottom of capsule
            if (tab.isLoading && tab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { tab.progress / 100f },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(2.dp)
                        .clip(CircleShape),
                    color = theme.primaryAccent,
                    trackColor = Color.Transparent
                )
            }
        }
    }
}

/**
 * Authentic iOS 26 Safari Liquid Glass Floating Popover Menu triggered by the right `•••` button.
 */
@Composable
fun SafariEllipsisMenu(
    tab: BrowserTab,
    activeGroup: TabGroup,
    tabCount: Int,
    tabBlockedCount: Int,
    activeDownloadCount: Int,
    isBookmarked: Boolean,
    themeName: String,
    onForward: () -> Unit,
    onShare: () -> Unit,
    onBookmark: () -> Unit,
    onShields: () -> Unit,
    onAllTabs: () -> Unit,
    onTabGroups: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onLibrary: () -> Unit,
    onDownloads: () -> Unit,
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
            modifier = Modifier.width(268.dp),
            shape = RoundedCornerShape(24.dp),
            isPrivate = tab.isPrivate,
            tintOverride = if (theme.isDark) theme.surfaceElevated.copy(alpha = 0.94f) else Color(0xF2FFFFFF),
            elevation = 22.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top iOS 26 Compact Quick-Action Strip (Forward, Share, Bookmark, Shields)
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
                        icon = Icons.Rounded.Share,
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
                        icon = Icons.Rounded.Shield,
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
                    icon = Icons.Rounded.Layers,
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
                    icon = Icons.Rounded.VisibilityOff,
                    title = "New Private Tab",
                    onClick = { onNewPrivateTab(); onDismiss() }
                )

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.55f), thickness = 0.5.dp)

                PopoverMenuRow(
                    icon = Icons.Rounded.Bookmarks,
                    title = "Bookmarks & History",
                    onClick = { onDismiss(); onLibrary() }
                )
                PopoverMenuRow(
                    icon = Icons.Rounded.Download,
                    title = "Downloads",
                    trailing = if (activeDownloadCount > 0) "$activeDownloadCount active" else null,
                    accentTrailing = activeDownloadCount > 0,
                    onClick = { onDismiss(); onDownloads() }
                )

                if (!tab.isStartPage) {
                    HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.55f), thickness = 0.5.dp)
                    PopoverMenuRow(
                        icon = Icons.Rounded.AutoStories,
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
