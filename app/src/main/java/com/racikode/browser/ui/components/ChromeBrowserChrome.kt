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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.adblock.AdBlockStats
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.ChromeUiStyle
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Multi-style Top Address Bar supporting all 4 iOS Glass styles (#2, #3, #4, #5) + Classic Chrome,
 * backed by live FrostedWebBarBackdrop & IosGlassPillSurface so Real Blur, Fake Blur, and Tanpa Blur
 * all render cleanly without recomposing BrowserScreen or WebView on progress/shield updates.
 */
@Composable
fun ChromeUpgradedTopBar(
    tab: BrowserTab,
    uiStyle: ChromeUiStyle = ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE,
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
    val fg = if (isPrivate) Color(0xFFF3EBFF) else theme.onSurface
    val fgMuted = if (isPrivate) Color(0xFFA89BC0) else theme.onSurfaceMuted
    val displayHost = remember(tab.url, tab.isStartPage) {
        if (tab.isStartPage || tab.url.isBlank()) "Cari atau ketik URL"
        else UrlUtils.formatDisplayHost(tab.url).ifBlank { tab.url }
    }

    FrostedWebBarBackdrop(
        isTop = true,
        isPrivate = isPrivate,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            when (uiStyle) {
                ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE -> {
                    // #2 Safari Dynamic Capsule: single unified floating glass capsule with <, shield, URL, reload, share, ...
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(50),
                            elevated = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !tab.isStartPage) { onBackTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariChevronBackIcon(
                                        tint = if (!tab.isStartPage) fg else fgMuted.copy(alpha = 0.35f),
                                        size = 18.dp
                                    )
                                }

                                IsolatedShieldsPillChip(
                                    tabId = tab.id,
                                    isStartPage = tab.isStartPage,
                                    isSecure = tab.url.startsWith("https://", ignoreCase = true),
                                    shieldsEnabled = shieldsEnabled,
                                    adBlockStatsFlow = adBlockStatsFlow,
                                    onClick = onShieldsOrPageMenuTap
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { onAddressTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = displayHost,
                                        color = if (tab.isStartPage) fgMuted else fg,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!tab.isStartPage) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { onReloadOrStopTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (tab.isLoading) {
                                            Icon(Icons.Rounded.Close, "Stop", tint = fgMuted, modifier = Modifier.size(16.dp))
                                        } else {
                                            SafariReloadArrowIcon(tint = fgMuted, size = 16.dp)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { onShareTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariShareBoxIcon(tint = fgMuted, size = 16.dp)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { onMoreMenuTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariEllipsisDotsIcon(tint = fg, size = 18.dp)
                                }
                            }
                        }
                    }
                }

                ChromeUiStyle.SMOKED_GLASS_DOCK -> {
                    // #3 Smoked Glass Dock: edge-to-edge smoked frosted header + recessed glass URL pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !tab.isStartPage) { onBackTap() },
                            contentAlignment = Alignment.Center
                        ) {
                            SafariChevronBackIcon(
                                tint = if (!tab.isStartPage) fg else fgMuted.copy(alpha = 0.35f),
                                size = 19.dp
                            )
                        }

                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(16.dp),
                            elevated = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IsolatedShieldsPillChip(
                                    tabId = tab.id,
                                    isStartPage = tab.isStartPage,
                                    isSecure = tab.url.startsWith("https://", ignoreCase = true),
                                    shieldsEnabled = shieldsEnabled,
                                    adBlockStatsFlow = adBlockStatsFlow,
                                    onClick = onShieldsOrPageMenuTap
                                )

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
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!tab.isStartPage) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { onShareTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariShareBoxIcon(tint = fgMuted, size = 16.dp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { onReloadOrStopTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (tab.isLoading) {
                                            Icon(Icons.Rounded.Close, "Stop", tint = fgMuted, modifier = Modifier.size(16.dp))
                                        } else {
                                            SafariReloadArrowIcon(tint = fgMuted, size = 16.dp)
                                        }
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onMoreMenuTap() },
                            contentAlignment = Alignment.Center
                        ) {
                            SafariEllipsisDotsIcon(tint = fg, size = 19.dp)
                        }
                    }
                }

                ChromeUiStyle.IOS26_SPLIT_GLASS -> {
                    // #4 iOS 26 Split Glass Islands: detached circular glass '<' & '...' orbs flanking floating glass URL pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = CircleShape,
                            elevated = true,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !tab.isStartPage) { onBackTap() }
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                SafariChevronBackIcon(
                                    tint = if (!tab.isStartPage) fg else fgMuted.copy(alpha = 0.35f),
                                    size = 18.dp
                                )
                            }
                        }

                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(50),
                            elevated = true,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 6.dp, end = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IsolatedShieldsPillChip(
                                    tabId = tab.id,
                                    isStartPage = tab.isStartPage,
                                    isSecure = tab.url.startsWith("https://", ignoreCase = true),
                                    shieldsEnabled = shieldsEnabled,
                                    adBlockStatsFlow = adBlockStatsFlow,
                                    onClick = onShieldsOrPageMenuTap
                                )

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
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!tab.isStartPage) {
                                    Box(
                                        modifier = Modifier
                                            .size(29.dp)
                                            .clip(CircleShape)
                                            .clickable { onShareTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariShareBoxIcon(tint = fgMuted, size = 15.5.dp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(29.dp)
                                            .clip(CircleShape)
                                            .clickable { onReloadOrStopTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (tab.isLoading) {
                                            Icon(Icons.Rounded.Close, "Stop", tint = fgMuted, modifier = Modifier.size(16.dp))
                                        } else {
                                            SafariReloadArrowIcon(tint = fgMuted, size = 15.5.dp)
                                        }
                                    }
                                }
                            }
                        }

                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = CircleShape,
                            elevated = true,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onMoreMenuTap() }
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                SafariEllipsisDotsIcon(tint = fg, size = 18.dp)
                            }
                        }
                    }
                }

                ChromeUiStyle.SAFARI_SEGMENTED_PILL -> {
                    // #5 Safari Segmented Pill: ultra-slim stealth frosted header maximizing vertical web/video space
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(14.dp),
                            elevated = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !tab.isStartPage) { onBackTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariChevronBackIcon(
                                        tint = if (!tab.isStartPage) fg else fgMuted.copy(alpha = 0.35f),
                                        size = 16.dp
                                    )
                                }

                                IsolatedShieldsPillChip(
                                    tabId = tab.id,
                                    isStartPage = tab.isStartPage,
                                    isSecure = tab.url.startsWith("https://", ignoreCase = true),
                                    shieldsEnabled = shieldsEnabled,
                                    adBlockStatsFlow = adBlockStatsFlow,
                                    onClick = onShieldsOrPageMenuTap
                                )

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
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!tab.isStartPage) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { onReloadOrStopTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (tab.isLoading) {
                                            Icon(Icons.Rounded.Close, "Stop", tint = fgMuted, modifier = Modifier.size(15.dp))
                                        } else {
                                            SafariReloadArrowIcon(tint = fgMuted, size = 15.dp)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { onShareTap() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariShareBoxIcon(tint = fgMuted, size = 15.dp)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { onMoreMenuTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariEllipsisDotsIcon(tint = fg, size = 16.dp)
                                }
                            }
                        }
                    }
                }

                ChromeUiStyle.CHROME_CLASSIC -> {
                    // Classic Chrome Material 3 Top Bar (now with working Real/Fake/None Blur support!)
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

                        IosGlassPillSurface(
                            isTop = true,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(50),
                            elevated = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IsolatedShieldsPillChip(
                                    tabId = tab.id,
                                    isStartPage = tab.isStartPage,
                                    isSecure = tab.url.startsWith("https://", ignoreCase = true),
                                    shieldsEnabled = shieldsEnabled,
                                    adBlockStatsFlow = adBlockStatsFlow,
                                    onClick = onShieldsOrPageMenuTap
                                )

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
                }
            }

            // Ultra-slim 2dp isolated progress bar (NEVER triggers BrowserScreen/WebView recomposition!)
            ChromeIsolatedProgressBar(
                isStartPage = tab.isStartPage,
                progressFlow = activeProgressFlow,
                accentColor = if (isPrivate) Color(0xFFC084FC) else theme.primaryAccent
            )
        }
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
                .size(26.dp)
                .clip(CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Site Controls",
                tint = theme.onSurfaceMuted,
                modifier = Modifier.size(15.dp)
            )
        }
        return
    }

    val chipBg = if (shieldsEnabled && blockedCount > 0) {
        theme.shieldGreen.copy(alpha = if (theme.isDark) 0.20f else 0.14f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(chipBg)
            .clickable { onClick() }
            .padding(horizontal = if (blockedCount > 0) 6.5.dp else 5.5.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = if (shieldsEnabled) Icons.Rounded.Shield else if (isSecure) Icons.Rounded.Lock else Icons.Rounded.Tune,
            contentDescription = "Shields",
            tint = if (shieldsEnabled) theme.shieldGreen else theme.onSurfaceMuted,
            modifier = Modifier.size(13.5.dp)
        )
        if (shieldsEnabled && blockedCount > 0) {
            Text(
                text = if (blockedCount > 99) "99+" else blockedCount.toString(),
                color = theme.shieldGreen,
                fontSize = 10.sp,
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
 * Multi-style Bottom Bar + Bottom Tab Group Strip supporting all 4 iOS Glass styles (#2, #3, #4, #5)
 * + Classic Chrome, with full Real Blur, Fake Blur, and Tanpa Blur support.
 */
@Composable
fun ChromeBottomNavigationStack(
    activeTab: BrowserTab,
    activeGroup: TabGroup,
    tabsInCustomGroup: List<BrowserTab>,
    totalVisibleTabCount: Int,
    swipeTabsEnabled: Boolean,
    uiStyle: ChromeUiStyle = ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE,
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
    val fg = if (isPrivate) Color(0xFFF3EBFF) else theme.onSurface
    val fgMuted = if (isPrivate) Color(0xFFA89BC0) else theme.onSurfaceMuted
    val groupColor = Color(activeGroup.colorHex)

    FrostedWebBarBackdrop(
        isTop = false,
        isPrivate = isPrivate,
        showEdgeHairline = uiStyle != ChromeUiStyle.SMOKED_GLASS_DOCK,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (uiStyle == ChromeUiStyle.SMOKED_GLASS_DOCK) {
                    Modifier.clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                } else Modifier
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Subtle top luminous rim for #3 Smoked Glass Dock
            if (uiStyle == ChromeUiStyle.SMOKED_GLASS_DOCK) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.85.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (theme.isDark) 0.10f else 0.35f),
                                    Color.White.copy(alpha = if (theme.isDark) 0.30f else 0.85f),
                                    Color.White.copy(alpha = if (theme.isDark) 0.10f else 0.35f)
                                )
                            )
                        )
                )
            }

            // 1. Style-specific Bottom Tab Group Strip
            if (showGroupStrip) {
                when (uiStyle) {
                    ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE -> {
                        SafariDynamicCapsuleGroupStrip(
                            activeTab = activeTab,
                            tabsInGroup = tabsInCustomGroup,
                            isPrivate = isPrivate,
                            fg = fg,
                            fgMuted = fgMuted,
                            onExpand = { onOpenGroupSheet(activeGroup.id) },
                            onSelectTab = onSelectGroupTab,
                            onCloseTab = onCloseGroupTab,
                            onAddTab = { onAddTabInGroup(activeGroup.id) }
                        )
                    }

                    ChromeUiStyle.SMOKED_GLASS_DOCK -> {
                        SmokedGlassDockGroupStrip(
                            activeTab = activeTab,
                            tabsInGroup = tabsInCustomGroup,
                            groupColor = groupColor,
                            isPrivate = isPrivate,
                            fg = fg,
                            fgMuted = fgMuted,
                            onExpand = { onOpenGroupSheet(activeGroup.id) },
                            onSelectTab = onSelectGroupTab,
                            onCloseTab = onCloseGroupTab,
                            onAddTab = { onAddTabInGroup(activeGroup.id) }
                        )
                    }

                    ChromeUiStyle.IOS26_SPLIT_GLASS -> {
                        Ios26GlassOrbGroupStrip(
                            activeTab = activeTab,
                            tabsInGroup = tabsInCustomGroup,
                            groupColor = groupColor,
                            isPrivate = isPrivate,
                            fg = fg,
                            fgMuted = fgMuted,
                            onExpand = { onOpenGroupSheet(activeGroup.id) },
                            onSelectTab = onSelectGroupTab,
                            onCloseTab = onCloseGroupTab,
                            onAddTab = { onAddTabInGroup(activeGroup.id) }
                        )
                    }

                    ChromeUiStyle.SAFARI_SEGMENTED_PILL -> {
                        SafariSegmentedPillGroupStrip(
                            activeTab = activeTab,
                            tabsInGroup = tabsInCustomGroup,
                            isPrivate = isPrivate,
                            fg = fg,
                            fgMuted = fgMuted,
                            onExpand = { onOpenGroupSheet(activeGroup.id) },
                            onSelectTab = onSelectGroupTab,
                            onCloseTab = onCloseGroupTab,
                            onAddTab = { onAddTabInGroup(activeGroup.id) }
                        )
                    }

                    ChromeUiStyle.CHROME_CLASSIC -> {
                        ClassicChromeGroupStrip(
                            activeTab = activeTab,
                            tabsInGroup = tabsInCustomGroup,
                            groupColor = groupColor,
                            fg = fg,
                            onExpand = { onOpenGroupSheet(activeGroup.id) },
                            onSelectTab = onSelectGroupTab,
                            onCloseTab = onCloseGroupTab,
                            onAddTab = { onAddTabInGroup(activeGroup.id) }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(
                            if (theme.isDark || isPrivate) Color.White.copy(alpha = 0.10f)
                            else Color.Black.copy(alpha = 0.08f)
                        )
                )
            }

            // 2. Style-specific 3-Button Bottom Navigation Bar
            var dragAccum by remember { mutableFloatStateOf(0f) }

            when (uiStyle) {
                ChromeUiStyle.IOS26_SPLIT_GLASS -> {
                    // #4 Signature iOS 26 Split Glass Islands: [ Home  (+) ]   ( [4] )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IosGlassPillSurface(
                            isTop = false,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(50),
                            elevated = true,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable { onHomeTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = "Home",
                                        tint = fg,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                IosGlassPillSurface(
                                    isTop = false,
                                    isPrivate = isPrivate,
                                    shape = RoundedCornerShape(50),
                                    elevated = true,
                                    modifier = Modifier
                                        .size(width = 62.dp, height = 34.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onNewTabTap() }
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "New Tab",
                                            tint = fg,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(38.dp))
                            }
                        }

                        // Detached circular Tab Counter Glass Orb (swipeable!)
                        IosGlassPillSurface(
                            isTop = false,
                            isPrivate = isPrivate,
                            shape = CircleShape,
                            elevated = true,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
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
                                .clickable { onTabsTap() }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .offset { IntOffset((dragAccum * 0.25f).roundToInt(), 0) },
                                contentAlignment = Alignment.Center
                            ) {
                                SafariOverlappingTabsIcon(
                                    tabCount = totalVisibleTabCount,
                                    tint = fg,
                                    size = 22.dp
                                )
                            }
                        }
                    }
                }

                ChromeUiStyle.SAFARI_SEGMENTED_PILL -> {
                    // #5 Safari Segmented Pill bottom bar: Home | luminous iOS-blue circular '+' | Safari overlapping tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { onHomeTap() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Home",
                                tint = fg,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IosGlassPillSurface(
                            isTop = false,
                            isPrivate = isPrivate,
                            shape = CircleShape,
                            elevated = true,
                            accentGlow = if (isPrivate) Color(0xFF8B5CF6) else Color(0xFF0A84FF),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onNewTabTap() }
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New Tab",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        SwipeableTabCounterSlot(
                            count = totalVisibleTabCount,
                            fg = fg,
                            useSafariOverlappingGlyph = true,
                            swipeTabsEnabled = swipeTabsEnabled,
                            dragAccum = dragAccum,
                            onDragAccumChange = { dragAccum = it },
                            onSwipeDelta = onSwipeTabDelta,
                            onTap = onTabsTap
                        )
                    }
                }

                ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE,
                ChromeUiStyle.SMOKED_GLASS_DOCK -> {
                    // #2 Safari Dynamic & #3 Smoked Dock: crisp frosted 3-button bar with luminous glass '+' pill
                    val isSafariDynamic = uiStyle == ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { onHomeTap() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Home",
                                tint = fg,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IosGlassPillSurface(
                            isTop = false,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(50),
                            elevated = true,
                            modifier = Modifier
                                .size(width = 56.dp, height = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onNewTabTap() }
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New Tab",
                                    tint = fg,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        SwipeableTabCounterSlot(
                            count = totalVisibleTabCount,
                            fg = fg,
                            useSafariOverlappingGlyph = isSafariDynamic,
                            swipeTabsEnabled = swipeTabsEnabled,
                            dragAccum = dragAccum,
                            onDragAccumChange = { dragAccum = it },
                            onSwipeDelta = onSwipeTabDelta,
                            onTap = onTabsTap
                        )
                    }
                }

                ChromeUiStyle.CHROME_CLASSIC -> {
                    // Classic Chrome 3-button bottom bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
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

                        IosGlassPillSurface(
                            isTop = false,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(14.dp),
                            elevated = false,
                            modifier = Modifier
                                .size(width = 50.dp, height = 38.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNewTabTap() }
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New Tab",
                                    tint = fg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        SwipeableTabCounterSlot(
                            count = totalVisibleTabCount,
                            fg = fg,
                            useSafariOverlappingGlyph = false,
                            swipeTabsEnabled = swipeTabsEnabled,
                            dragAccum = dragAccum,
                            onDragAccumChange = { dragAccum = it },
                            onSwipeDelta = onSwipeTabDelta,
                            onTap = onTabsTap
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeableTabCounterSlot(
    count: Int,
    fg: Color,
    useSafariOverlappingGlyph: Boolean,
    swipeTabsEnabled: Boolean,
    dragAccum: Float,
    onDragAccumChange: (Float) -> Unit,
    onSwipeDelta: (Int) -> Unit,
    onTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(swipeTabsEnabled) {
                if (!swipeTabsEnabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { onDragAccumChange(0f) },
                    onHorizontalDrag = { _, dragAmount ->
                        onDragAccumChange((dragAccum + dragAmount).coerceIn(-90f, 90f))
                    },
                    onDragEnd = {
                        if (dragAccum <= -38f) onSwipeDelta(1)
                        else if (dragAccum >= 38f) onSwipeDelta(-1)
                        onDragAccumChange(0f)
                    },
                    onDragCancel = { onDragAccumChange(0f) }
                )
            }
            .clickable { onTap() },
        contentAlignment = Alignment.Center
    ) {
        if (useSafariOverlappingGlyph) {
            SafariOverlappingTabsIcon(
                tabCount = count,
                tint = fg,
                size = 23.dp,
                modifier = Modifier.offset { IntOffset((dragAccum * 0.25f).roundToInt(), 0) }
            )
        } else {
            Box(
                modifier = Modifier
                    .offset { IntOffset((dragAccum * 0.25f).roundToInt(), 0) }
                    .size(23.dp)
                    .border(2.dp, fg, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (count > 99) ":D" else count.coerceAtLeast(1).toString(),
                    color = fg,
                    fontSize = if (count > 9) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// =================================================================================================
// TAB GROUP STRIP VARIANTS (#2, #3, #4, #5 + Classic)
// =================================================================================================

/**
 * #2 Safari Dynamic Capsule Tab Group Strip:
 * Inactive tabs = compact circular glass discs; Active tab = dynamically expanded glossy capsule
 * showing favicon + site label + inline '×' close button.
 */
@Composable
private fun SafariDynamicCapsuleGroupStrip(
    activeTab: BrowserTab,
    tabsInGroup: List<BrowserTab>,
    isPrivate: Boolean,
    fg: Color,
    fgMuted: Color,
    onExpand: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTab: () -> Unit
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IosGlassPillSurface(
            isTop = false,
            isPrivate = isPrivate,
            shape = CircleShape,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onExpand() }
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Expand Tab Group", tint = fg, modifier = Modifier.size(19.dp))
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabsInGroup.forEach { gTab ->
                val isActive = gTab.id == activeTab.id
                if (isActive) {
                    val label = shortTabLabel(gTab)
                    IosGlassPillSurface(
                        isTop = false,
                        isPrivate = isPrivate,
                        shape = RoundedCornerShape(50),
                        elevated = true,
                        modifier = Modifier
                            .height(34.dp)
                            .widthIn(min = 96.dp, max = 148.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(start = 7.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TabFaviconGlyph(tab = gTab, size = 18.dp, fg = fg, fgMuted = fgMuted)
                            Text(
                                text = label,
                                color = fg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .clickable { onCloseTab(gTab.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Close Tab", tint = fgMuted, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                } else {
                    IosGlassPillSurface(
                        isTop = false,
                        isPrivate = isPrivate,
                        shape = CircleShape,
                        elevated = false,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onSelectTab(gTab.id) }
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            TabFaviconGlyph(tab = gTab, size = 18.dp, fg = fg, fgMuted = fgMuted)
                        }
                    }
                }
            }
        }

        IosGlassPillSurface(
            isTop = false,
            isPrivate = isPrivate,
            shape = CircleShape,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onAddTab() }
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, "Add Tab to Group", tint = fg, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * #3 Smoked Glass Dock Tab Group Strip:
 * iOS Squircle (10dp rounded-square) favicon tiles with silver frosted rim, corner '×' badge,
 * and glowing iOS blue dot indicator centered beneath the active tile.
 */
@Composable
private fun SmokedGlassDockGroupStrip(
    activeTab: BrowserTab,
    tabsInGroup: List<BrowserTab>,
    groupColor: Color,
    isPrivate: Boolean,
    fg: Color,
    fgMuted: Color,
    onExpand: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTab: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IosGlassPillSurface(
            isTop = false,
            isPrivate = isPrivate,
            shape = CircleShape,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onExpand() }
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Expand Tab Group", tint = fg, modifier = Modifier.size(19.dp))
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabsInGroup.forEach { gTab ->
                val isActive = gTab.id == activeTab.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 38.dp)
                            .clickable { if (!isActive) onSelectTab(gTab.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        IosGlassPillSurface(
                            isTop = false,
                            isPrivate = isPrivate,
                            shape = RoundedCornerShape(10.dp),
                            elevated = isActive,
                            modifier = Modifier
                                .size(34.dp)
                                .then(
                                    if (isActive) {
                                        Modifier.border(
                                            1.5.dp,
                                            if (theme.isDark) Color.White.copy(alpha = 0.85f) else groupColor,
                                            RoundedCornerShape(10.dp)
                                        )
                                    } else Modifier
                                )
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                TabFaviconGlyph(tab = gTab, size = 20.dp, fg = fg, fgMuted = fgMuted, roundedCorner = 5.dp)
                            }
                        }

                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(if (theme.isDark) Color(0xCC2C2E36) else Color(0xFFE2E8F0))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                    .clickable { onCloseTab(gTab.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Close Tab", tint = fg, modifier = Modifier.size(10.dp))
                            }
                        }
                    }

                    // Active iOS Dock indicator dot underneath the active squircle
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(if (isActive) groupColor else Color.Transparent)
                    )
                }
            }
        }

        IosGlassPillSurface(
            isTop = false,
            isPrivate = isPrivate,
            shape = CircleShape,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onAddTab() }
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, "Add Tab to Group", tint = fg, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * #4 iOS 26 Split Glass Islands Tab Group Strip:
 * Circular crystal-glass favicon orbs with luminous specular halo ring + frosted '×' close badge.
 */
@Composable
private fun Ios26GlassOrbGroupStrip(
    activeTab: BrowserTab,
    tabsInGroup: List<BrowserTab>,
    groupColor: Color,
    isPrivate: Boolean,
    fg: Color,
    fgMuted: Color,
    onExpand: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTab: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { onExpand() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, "Expand Tab Group", tint = fg, modifier = Modifier.size(20.dp))
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabsInGroup.forEach { gTab ->
                val isActive = gTab.id == activeTab.id
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clickable { if (!isActive) onSelectTab(gTab.id) },
                    contentAlignment = Alignment.Center
                ) {
                    IosGlassPillSurface(
                        isTop = false,
                        isPrivate = isPrivate,
                        shape = CircleShape,
                        elevated = isActive,
                        modifier = Modifier
                            .size(34.dp)
                            .then(
                                if (isActive) {
                                    Modifier.border(
                                        1.8.dp,
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.90f),
                                                groupColor.copy(alpha = 0.90f)
                                            )
                                        ),
                                        CircleShape
                                    )
                                } else Modifier
                            )
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            TabFaviconGlyph(tab = gTab, size = 19.dp, fg = fg, fgMuted = fgMuted)
                        }
                    }

                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-1).dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (theme.isDark) Color(0xE0E5E7EB) else Color(0xFF1F2937))
                                .clickable { onCloseTab(gTab.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Tab",
                                tint = if (theme.isDark) Color(0xFF111827) else Color.White,
                                modifier = Modifier.size(10.5.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { onAddTab() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Add, "Add Tab to Group", tint = fg, modifier = Modifier.size(21.dp))
        }
    }
}

/**
 * #5 Safari Segmented Pill Tab Group Strip:
 * Horizontal iOS segmented-control frosted pills showing favicon + short title on every tab,
 * with the active pill lit in bright frosted silver-tinted glass + inline '×' close button.
 */
@Composable
private fun SafariSegmentedPillGroupStrip(
    activeTab: BrowserTab,
    tabsInGroup: List<BrowserTab>,
    isPrivate: Boolean,
    fg: Color,
    fgMuted: Color,
    onExpand: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTab: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onExpand() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, "Expand Tab Group", tint = fg, modifier = Modifier.size(19.dp))
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabsInGroup.forEach { gTab ->
                val isActive = gTab.id == activeTab.id
                val label = shortTabLabel(gTab)
                val pillBg = when {
                    isActive && (theme.isDark || isPrivate) -> Color.White.copy(alpha = 0.24f)
                    isActive -> Color.White.copy(alpha = 0.88f)
                    theme.isDark || isPrivate -> Color.White.copy(alpha = 0.08f)
                    else -> Color.Black.copy(alpha = 0.06f)
                }
                val pillBorder = when {
                    isActive && (theme.isDark || isPrivate) -> Color.White.copy(alpha = 0.45f)
                    isActive -> theme.primaryAccent.copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = if (theme.isDark) 0.12f else 0.30f)
                }

                Surface(
                    modifier = Modifier
                        .height(30.dp)
                        .widthIn(min = 76.dp, max = 128.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { if (!isActive) onSelectTab(gTab.id) },
                    shape = RoundedCornerShape(9.dp),
                    color = pillBg,
                    border = BorderStroke(if (isActive) 1.dp else 0.6.dp, pillBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        TabFaviconGlyph(tab = gTab, size = 14.dp, fg = fg, fgMuted = fgMuted)
                        Text(
                            text = label,
                            color = if (isActive) fg else fgMuted,
                            fontSize = 11.5.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .clickable { onCloseTab(gTab.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Close Tab", tint = fg, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onAddTab() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Add, "Add Tab to Group", tint = fg, modifier = Modifier.size(19.dp))
        }
    }
}

/**
 * Classic Chrome Material 3 Bottom Tab Group Strip.
 */
@Composable
private fun ClassicChromeGroupStrip(
    activeTab: BrowserTab,
    tabsInGroup: List<BrowserTab>,
    groupColor: Color,
    fg: Color,
    onExpand: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTab: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onExpand, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.KeyboardArrowUp, "Expand Tab Group", tint = fg, modifier = Modifier.size(22.dp))
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabsInGroup.forEach { gTab ->
                val isActive = gTab.id == activeTab.id
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clickable { if (!isActive) onSelectTab(gTab.id) },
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
                        TabFaviconGlyph(tab = gTab, size = 20.dp, fg = fg, fgMuted = theme.onSurfaceMuted)
                    }

                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-1).dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(groupColor)
                                .clickable { onCloseTab(gTab.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, "Close Tab", tint = Color(0xFF06160A), modifier = Modifier.size(11.dp))
                        }
                    }
                }
            }
        }

        IconButton(onClick = onAddTab, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Add, "Add Tab to Group", tint = fg, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun TabFaviconGlyph(
    tab: BrowserTab,
    size: Dp,
    fg: Color,
    fgMuted: Color,
    roundedCorner: Dp? = null
) {
    val iconBmp = tab.favicon
    val clipShape = if (roundedCorner != null) RoundedCornerShape(roundedCorner) else CircleShape
    if (iconBmp != null && !iconBmp.isRecycled) {
        Image(
            bitmap = iconBmp.asImageBitmap(),
            contentDescription = tab.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(clipShape)
        )
    } else {
        val letter = if (tab.isStartPage) "⌂" else {
            UrlUtils.formatDisplayHost(tab.url)
                .firstOrNull()?.uppercaseChar()?.toString()
                ?: tab.title.firstOrNull()?.uppercaseChar()?.toString()
                ?: "W"
        }
        Text(
            text = letter,
            color = fg,
            fontSize = (size.value * 0.62f).coerceIn(9f, 13f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun shortTabLabel(tab: BrowserTab): String {
    if (tab.isStartPage) return "Home"
    val cleanTitle = tab.title.trim()
        .removeSuffix(" - YouTube")
        .removeSuffix(" - Google Search")
        .trim()
    if (cleanTitle.isNotBlank() && !cleanTitle.startsWith("http", ignoreCase = true)) {
        return cleanTitle
    }
    return UrlUtils.formatDisplayHost(tab.url)
        .removePrefix("m.")
        .removePrefix("www.")
        .substringBefore('.')
        .replaceFirstChar { it.uppercaseChar() }
        .ifBlank { "Tab" }
}
