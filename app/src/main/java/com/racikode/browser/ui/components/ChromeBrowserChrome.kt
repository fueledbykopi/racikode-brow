package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.adblock.AdBlockStats
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Upgraded Chrome Material 3 Top Address Bar:
 * - Left: Back button
 * - Center: Sleek rounded pill with isolated Shields count chip, clean host/URL, Share & Reload/Stop
 * - Right: 3-dot overflow menu
 * - Bottom edge: Isolated 2dp progress bar (progress ticks NEVER recompose BrowserScreen or AndroidView!)
 */
@Composable
fun ChromeUpgradedTopBar(
    tab: BrowserTab,
    shieldsEnabled: Boolean,
    adBlockStatsFlow: StateFlow<AdBlockStats>,
    activeProgressFlow: StateFlow<Int>,
    onBackTap: () -> Unit,
    onAddressTap: () -> Unit,
    onShieldsOrPageMenuTap: () -> Unit,
    onShareTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onMoreMenuTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val isPrivate = tab.isPrivate
    val barBg = if (isPrivate) Color(0xFF15121C) else theme.surface
    val pillBg = if (isPrivate) Color(0xFF251F33) else theme.surfaceElevated
    val fg = if (isPrivate) Color(0xFFF3EBFF) else theme.onSurface
    val fgMuted = if (isPrivate) Color(0xFFA89BC0) else theme.onSurfaceMuted
    val displayHost = remember(tab.url, tab.isStartPage) {
        if (tab.isStartPage || tab.url.isBlank()) "Cari atau ketik URL"
        else UrlUtils.formatDisplayHost(tab.url).ifBlank { tab.url }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onBackTap,
                enabled = !tab.isStartPage,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = if (!tab.isStartPage) fg else fgMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(21.dp)
                )
            }

            // Sleek Rounded Material 3 Address Pill
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(50),
                color = pillBg,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Isolated Shields / Site-Controls Chip (only this tiny chip recomposes on blocked-count updates!)
                    IsolatedShieldsPillChip(
                        tabId = tab.id,
                        isStartPage = tab.isStartPage,
                        isSecure = tab.url.startsWith("https://", ignoreCase = true),
                        shieldsEnabled = shieldsEnabled,
                        adBlockStatsFlow = adBlockStatsFlow,
                        onClick = onShieldsOrPageMenuTap
                    )

                    // Domain / URL text
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onAddressTap() },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = displayHost,
                            color = if (tab.isStartPage) fgMuted else fg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!tab.isStartPage) {
                        IconButton(
                            onClick = onShareTap,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share",
                                tint = fgMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = onReloadOrStopTap,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (tab.isLoading) "Stop" else "Reload",
                                tint = fgMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onMoreMenuTap,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Menu",
                    tint = fg,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Ultra-slim 2dp isolated progress bar (NEVER triggers BrowserScreen/WebView recomposition!)
        ChromeIsolatedProgressBar(
            isStartPage = tab.isStartPage,
            progressFlow = activeProgressFlow,
            accentColor = if (isPrivate) Color(0xFFC084FC) else theme.primaryAccent
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.6.dp)
                .background(theme.glassBorder.copy(alpha = 0.6f))
        )
    }
}

@Composable
private fun IsolatedShieldsPillChip(
    tabId: String,
    isStartPage: Boolean,
    isSecure: Boolean,
    shieldsEnabled: Boolean,
    adBlockStatsFlow: StateFlow<AdBlockStats>,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val stats by adBlockStatsFlow.collectAsState()
    val blockedCount = stats.tabBlockedCounts[tabId] ?: 0

    if (isStartPage) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Site Controls",
                tint = theme.onSurfaceMuted,
                modifier = Modifier.size(16.dp)
            )
        }
        return
    }

    val chipBg = if (shieldsEnabled && blockedCount > 0) {
        theme.shieldGreen.copy(alpha = if (theme.isDark) 0.18f else 0.14f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(chipBg)
            .clickable { onClick() }
            .padding(horizontal = if (blockedCount > 0) 7.dp else 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = if (shieldsEnabled) Icons.Rounded.Shield else if (isSecure) Icons.Rounded.Lock else Icons.Rounded.Tune,
            contentDescription = "Shields",
            tint = if (shieldsEnabled) theme.shieldGreen else theme.onSurfaceMuted,
            modifier = Modifier.size(14.dp)
        )
        if (shieldsEnabled && blockedCount > 0) {
            Text(
                text = if (blockedCount > 99) "99+" else blockedCount.toString(),
                color = theme.shieldGreen,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ChromeIsolatedProgressBar(
    isStartPage: Boolean,
    progressFlow: StateFlow<Int>,
    accentColor: Color
) {
    val progress by progressFlow.collectAsState()
    val show = !isStartPage && progress in 1..99
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        if (show) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (progress / 100f).coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .background(accentColor)
            )
        }
    }
}

/**
 * Chrome Android Bottom Bar + Bottom Tab Group Strip (exact match to Chrome latest screenshots):
 * 1. When active tab is in a custom Tab Group, renders the iconic Chrome Bottom Tab Group Strip:
 *    [^ Expand Group]   [ (favicon ring + x) (favicon) (favicon) ... ]   [ + Add to Group ]
 * 2. Directly underneath, renders the ultra-clean 3-button Chrome Bottom Bar:
 *    [ Home ]          [ + New Tab Pill ]          [ Tab Counter (swipeable!) ]
 */
@Composable
fun ChromeBottomNavigationStack(
    activeTab: BrowserTab,
    activeGroup: TabGroup,
    tabsInCustomGroup: List<BrowserTab>,
    totalVisibleTabCount: Int,
    swipeTabsEnabled: Boolean,
    onOpenGroupSheet: (String) -> Unit,
    onSelectGroupTab: (String) -> Unit,
    onCloseGroupTab: (String) -> Unit,
    onAddTabInGroup: (String) -> Unit,
    onHomeTap: () -> Unit,
    onNewTabTap: () -> Unit,
    onTabsTap: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val isPrivate = activeTab.isPrivate
    val showGroupStrip = !activeGroup.isDefault && !activeGroup.isPrivate && tabsInCustomGroup.isNotEmpty()
    val barBg = if (isPrivate) Color(0xFF15121C) else theme.surface
    val stripBg = if (isPrivate) Color(0xFF1B1626) else theme.background
    val fg = if (isPrivate) Color(0xFFF3EBFF) else theme.onSurface
    val newTabPillBg = if (isPrivate) Color(0xFF2E2540) else theme.surfaceElevated

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.6.dp)
                .background(theme.glassBorder.copy(alpha = 0.65f))
        )

        // 1. Chrome Bottom Tab Group Strip
        if (showGroupStrip) {
            val groupColor = Color(activeGroup.colorHex)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(stripBg)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Expand Group Sheet chevron (^)
                IconButton(
                    onClick = { onOpenGroupSheet(activeGroup.id) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand Tab Group",
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Circular favicon strip
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabsInCustomGroup.forEach { gTab ->
                        val isActive = gTab.id == activeTab.id
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable {
                                    if (!isActive) onSelectGroupTab(gTab.id)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) theme.surfaceElevated else theme.surface)
                                    .then(
                                        if (isActive) Modifier.border(2.2.dp, groupColor, CircleShape)
                                        else Modifier.border(0.8.dp, theme.glassBorder, CircleShape)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                val iconBmp = gTab.favicon
                                if (iconBmp != null && !iconBmp.isRecycled) {
                                    Image(
                                        bitmap = iconBmp.asImageBitmap(),
                                        contentDescription = gTab.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    val letter = if (gTab.isStartPage) "⌂" else {
                                        UrlUtils.formatDisplayHost(gTab.url)
                                            .firstOrNull()?.uppercaseChar()?.toString()
                                            ?: gTab.title.firstOrNull()?.uppercaseChar()?.toString()
                                            ?: "W"
                                    }
                                    Text(
                                        text = letter,
                                        color = if (isActive) fg else theme.onSurfaceMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Chrome's iconic colored close badge (×) on the active tab in the strip
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-1).dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(groupColor)
                                        .clickable { onCloseGroupTab(gTab.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close Tab",
                                        tint = Color(0xFF06160A),
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Add tab directly inside this group (+)
                IconButton(
                    onClick = { onAddTabInGroup(activeGroup.id) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Tab to Group",
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(theme.glassBorder.copy(alpha = 0.5f))
            )
        }

        // 2. Chrome 3-Button Bottom Navigation Bar (Home | + New Tab Pill | [N] Swipeable Tab Counter)
        var dragAccum by remember { mutableFloatStateOf(0f) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Home
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onHomeTap() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Home",
                    tint = fg,
                    modifier = Modifier.size(23.dp)
                )
            }

            // Center prominent rounded-square New Tab (+) button
            Surface(
                modifier = Modifier
                    .size(width = 50.dp, height = 38.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onNewTabTap() },
                shape = RoundedCornerShape(14.dp),
                color = newTabPillBg,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New Tab",
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Right Chrome Rounded-Square Tab Counter (tap to open Tab View, swipe left/right to switch tabs!)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(swipeTabsEnabled) {
                        if (!swipeTabsEnabled) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccum = (dragAccum + dragAmount).coerceIn(-90f, 90f)
                            },
                            onDragEnd = {
                                if (dragAccum <= -38f) onSwipeTabDelta(1)
                                else if (dragAccum >= 38f) onSwipeTabDelta(-1)
                                dragAccum = 0f
                            },
                            onDragCancel = { dragAccum = 0f }
                        )
                    }
                    .clickable { onTabsTap() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((dragAccum * 0.25f).roundToInt(), 0) }
                        .size(23.dp)
                        .border(2.dp, fg, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (totalVisibleTabCount > 99) ":D" else totalVisibleTabCount.coerceAtLeast(1).toString(),
                        color = fg,
                        fontSize = if (totalVisibleTabCount > 9) 10.sp else 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
