package com.racikode.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.roundToInt

/**
 * Latest iOS Safari Liquid Glass floating bottom bar:
 * - Translucent floating capsule address pill with specular rim
 * - Horizontal drag on capsule pill to swipe smoothly between tabs
 * - Auto-collapses to compact floating domain pill on scroll down, expands on tap/scroll up
 * - Integrated Shields badge, Page Menu, Back/Forward, Downloads progress ring, Library & Tabs badge
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SafariAddressBar(
    tab: BrowserTab,
    tabCount: Int,
    tabBlockedCount: Int,
    shieldsEnabled: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float,
    isCollapsed: Boolean,
    swipeTabsEnabled: Boolean,
    onExpandBar: () -> Unit,
    onAddressTap: () -> Unit,
    onShieldsTap: () -> Unit,
    onReloadOrStopTap: () -> Unit,
    onPageMenuTap: () -> Unit,
    onBackTap: () -> Unit,
    onForwardTap: () -> Unit,
    onDownloadsTap: () -> Unit,
    onLibraryTap: () -> Unit,
    onTabsTap: () -> Unit,
    onNewTabQuick: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val haptics = LocalHapticFeedback.current

    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedDragOffset by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "safari_pill_drag"
    )

    val pillColor = if (tab.isPrivate) theme.privatePill else theme.glassPill
    val pillTextColor = if (tab.isPrivate) Color.White else theme.onSurface
    val pillMutedColor = if (tab.isPrivate) Color(0xFFB3ACC8) else theme.onSurfaceMuted

    val displayDomain = if (tab.isStartPage) {
        if (tab.isPrivate) "Private Browsing" else "Search or enter website"
    } else {
        UrlUtils.formatDisplayHost(tab.url)
    }

    val isHttps = tab.url.startsWith("https://", ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = if (isCollapsed) 52.dp else 14.dp,
                vertical = if (isCollapsed) 8.dp else 10.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating Liquid Glass Capsule Address Pill
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedDragOffset.roundToInt(), 0) }
                .shadow(
                    elevation = if (isCollapsed) 10.dp else 16.dp,
                    shape = RoundedCornerShape(theme.pillCornerRadius),
                    ambientColor = theme.primaryAccent.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .then(
                    if (swipeTabsEnabled && !isCollapsed) {
                        Modifier.pointerInput(tab.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetX < -90f) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSwipeTabDelta(1)
                                    } else if (dragOffsetX > 90f) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSwipeTabDelta(-1)
                                    }
                                    dragOffsetX = 0f
                                },
                                onDragCancel = { dragOffsetX = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-160f, 160f)
                                }
                            )
                        }
                    } else Modifier
                ),
            shape = RoundedCornerShape(theme.pillCornerRadius),
            color = pillColor,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (theme.isDark) 0.22f else 0.75f),
                        theme.glassBorder
                    )
                )
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCollapsed) 38.dp else 50.dp)
                        .clickable {
                            if (isCollapsed) onExpandBar() else onAddressTap()
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isCollapsed) {
                        // Left: Brave-style Shields badge
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onShieldsTap() }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Shields",
                                    tint = if (shieldsEnabled) theme.shieldGreen else pillMutedColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (tabBlockedCount > 0) {
                                    Text(
                                        text = if (tabBlockedCount > 99) "99+" else tabBlockedCount.toString(),
                                        color = theme.shieldGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Center: Lock / Private icon + Domain title
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when {
                                tab.isPrivate -> Icons.Rounded.VisibilityOff
                                tab.isStartPage -> Icons.Rounded.Search
                                isHttps -> Icons.Rounded.Lock
                                else -> Icons.Rounded.LockOpen
                            },
                            contentDescription = null,
                            tint = when {
                                tab.isPrivate -> theme.secondaryAccent
                                isHttps -> pillMutedColor
                                !tab.isStartPage -> theme.dangerRed
                                else -> pillMutedColor
                            },
                            modifier = Modifier.size(if (isCollapsed) 13.dp else 15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = displayDomain,
                            color = if (tab.isStartPage) pillMutedColor else pillTextColor,
                            fontSize = if (isCollapsed) 13.sp else 15.sp,
                            fontWeight = if (tab.isStartPage) FontWeight.Normal else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!isCollapsed) {
                        // Right: Reload/Stop + Safari AA/Tune Page Menu
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!tab.isStartPage) {
                                IconButton(
                                    onClick = onReloadOrStopTap,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                        contentDescription = if (tab.isLoading) "Stop" else "Reload",
                                        tint = pillTextColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onPageMenuTap,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Page Menu",
                                    tint = pillTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Hairline Safari loading progress indicator along bottom of capsule
                if (tab.isLoading && tab.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { tab.progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = theme.primaryAccent,
                        trackColor = Color.Transparent
                    )
                }
            }
        }

        // Expandable Safari Bottom Navigation Toolbar
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(22.dp),
                color = pillColor.copy(alpha = 0.92f),
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBackTap,
                        enabled = tab.canGoBack || !tab.isStartPage
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBackIosNew,
                            contentDescription = "Back",
                            tint = if (tab.canGoBack || !tab.isStartPage) pillTextColor else pillMutedColor.copy(alpha = 0.38f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onForwardTap,
                        enabled = tab.canGoForward
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowForwardIos,
                            contentDescription = "Forward",
                            tint = if (tab.canGoForward) pillTextColor else pillMutedColor.copy(alpha = 0.38f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Downloads with animated progress badge
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onDownloadsTap() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (activeDownloadCount > 0) {
                            CircularProgressIndicator(
                                progress = { activeDownloadProgress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.size(28.dp),
                                color = theme.primaryAccent,
                                trackColor = theme.glassBorder,
                                strokeWidth = 2.5.dp
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Downloads",
                            tint = if (activeDownloadCount > 0) theme.primaryAccent else pillTextColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    IconButton(onClick = onLibraryTap) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmarks,
                            contentDescription = "Bookmarks & History",
                            tint = pillTextColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    // Safari Tab Switcher Counter Pill (tap = switcher, long-press = quick new tab)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = onTabsTap,
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onNewTabQuick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(
                                    width = 1.8.dp,
                                    color = pillTextColor,
                                    shape = RoundedCornerShape(6.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tabCount > 99) "99" else tabCount.toString(),
                                color = pillTextColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
