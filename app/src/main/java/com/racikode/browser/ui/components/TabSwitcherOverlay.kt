package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme

/**
 * Authentic iOS 26 Safari Tab Overview & Tab Groups switcher:
 * - Horizontal Pinned Tabs glass strip at top when any tab is pinned
 * - 2-column Safari Tab Preview Cards with long-press context menu (Pin, Move to Tab Group, Duplicate, Copy, Close Others)
 * - Floating iOS 26 Liquid Glass bottom control row:
 *   [ + ]    [  3 Tabs ⌄  /  ● Work ⌄  /  Private ⌄  ]    [ ✓ ]
 * - Swipe left/right on the bottom group pill to switch seamlessly between Private, All Tabs, and custom Tab Groups!
 */
@Composable
fun TabSwitcherOverlay(
    tabsInGroup: List<BrowserTab>,
    activeTabId: String?,
    activeGroup: TabGroup,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: () -> Unit,
    onOpenTabGroupsSheet: () -> Unit,
    onCycleGroup: (Int) -> Unit,
    onTogglePinTab: (String) -> Unit,
    onRequestMoveTab: (BrowserTab) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onCloseOtherTabs: (String) -> Unit,
    onCloseAllInGroup: () -> Unit,
    onDone: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    var contextTab by remember { mutableStateOf<BrowserTab?>(null) }
    var groupSwipeDrag by remember { mutableFloatStateOf(0f) }

    val pinnedTabs = remember(tabsInGroup) { tabsInGroup.filter { it.isPinned } }
    val regularTabs = remember(tabsInGroup) { tabsInGroup.filterNot { it.isPinned } }

    val groupLabel = when {
        activeGroup.isPrivate -> "Private"
        activeGroup.isDefault -> if (tabsInGroup.size == 1) "1 Tab" else "${tabsInGroup.size} Tabs"
        else -> activeGroup.name
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (activeGroup.isPrivate) {
            Color(0xF5111116)
        } else {
            theme.background.copy(alpha = 0.96f)
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Pinned Tabs Strip (Safari iOS Pinned Tabs)
                if (pinnedTabs.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pinnedTabs, key = { "pin_${it.id}" }) { pTab ->
                            val isSel = pTab.id == activeTabId
                            LiquidGlassContainer(
                                modifier = Modifier.clickable {
                                    onSelectTab(pTab.id)
                                    onDone()
                                },
                                shape = RoundedCornerShape(14.dp),
                                isPrivate = activeGroup.isPrivate,
                                elevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = pTab.title,
                                        color = if (isSel) theme.primaryAccent else theme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(86.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2-Column Safari Tab Card Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(regularTabs.ifEmpty { pinnedTabs }, key = { it.id }) { tab ->
                        SafariOverviewTabCard(
                            tab = tab,
                            isSelected = tab.id == activeTabId,
                            onSelect = {
                                onSelectTab(tab.id)
                                onDone()
                            },
                            onClose = { onCloseTab(tab.id) },
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                contextTab = tab
                            }
                        )
                    }
                }
            }

            // Authentic iOS 26 Floating Liquid Glass Bottom Control Row
            // [ + ]     [  3 Tabs ⌄  ]     [ ✓ ]
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Detached Liquid Glass '+' New Tab Circle
                LiquidGlassCircleButton(
                    onClick = {
                        onCreateTab()
                        onDone()
                    },
                    size = 48.dp,
                    isPrivate = activeGroup.isPrivate
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New Tab",
                        tint = if (activeGroup.isPrivate) Color.White else theme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Center: Floating Liquid Glass Tab Group Selector Pill (Tap = Tab Groups Sheet, Swipe = Next/Prev Group!)
                LiquidGlassContainer(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp)
                        .pointerInput(activeGroup.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (groupSwipeDrag < -70f) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCycleGroup(1)
                                    } else if (groupSwipeDrag > 70f) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCycleGroup(-1)
                                    }
                                    groupSwipeDrag = 0f
                                },
                                onDragCancel = { groupSwipeDrag = 0f },
                                onHorizontalDrag = { _, delta -> groupSwipeDrag += delta }
                            )
                        },
                    shape = RoundedCornerShape(50),
                    isPrivate = activeGroup.isPrivate,
                    elevation = 14.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clickable { onOpenTabGroupsSheet() }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (activeGroup.isPrivate) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        } else if (!activeGroup.isDefault) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeGroup.colorHex))
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                        }

                        Text(
                            text = groupLabel,
                            color = if (activeGroup.isPrivate) Color.White else theme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch Tab Group",
                            tint = if (activeGroup.isPrivate) Color(0xFFB4B4BE) else theme.onSurfaceMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Right: Detached Liquid Glass '✓' Done Accent Circle (Iconic iOS 26 Safari!)
                LiquidGlassCircleButton(
                    onClick = onDone,
                    onLongClick = onCloseAllInGroup,
                    size = 48.dp,
                    accentFill = theme.primaryAccent
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done",
                        tint = Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }

    // Long-Press Safari Tab Context Menu
    contextTab?.let { target ->
        AlertDialog(
            onDismissRequest = { contextTab = null },
            containerColor = theme.surface,
            titleContentColor = theme.onSurface,
            textContentColor = theme.onSurface,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = target.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TabContextAction(
                        icon = Icons.Rounded.Layers,
                        label = "Move to Tab Group..."
                    ) {
                        contextTab = null
                        onRequestMoveTab(target)
                    }
                    TabContextAction(
                        icon = Icons.Rounded.Star,
                        label = if (target.isPinned) "Unpin Tab" else "Pin Tab"
                    ) {
                        onTogglePinTab(target.id)
                        contextTab = null
                    }
                    TabContextAction(
                        icon = Icons.Rounded.Add,
                        label = "Duplicate Tab"
                    ) {
                        onDuplicateTab(target.id)
                        contextTab = null
                    }
                    if (target.url.isNotBlank()) {
                        TabContextAction(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy Link"
                        ) {
                            clipboard.setText(AnnotatedString(target.url))
                            contextTab = null
                        }
                    }
                    TabContextAction(
                        icon = Icons.Rounded.Close,
                        label = "Close Other Tabs"
                    ) {
                        onCloseOtherTabs(target.id)
                        contextTab = null
                    }
                    TabContextAction(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Close All in Group",
                        isDanger = true
                    ) {
                        onCloseAllInGroup()
                        contextTab = null
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contextTab = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TabContextAction(
    icon: ImageVector,
    label: String,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDanger) theme.dangerRed else theme.primaryAccent,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = if (isDanger) theme.dangerRed else theme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SafariOverviewTabCard(
    tab: BrowserTab,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onLongPress: () -> Unit
) {
    val theme = LocalBrowserTheme.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = onSelect,
                    onLongClick = onLongPress
                ),
            shape = RoundedCornerShape(20.dp),
            color = if (tab.isPrivate) Color(0xFF1D1D24) else theme.surface,
            border = BorderStroke(
                width = if (isSelected) 2.5.dp else 0.75.dp,
                color = if (isSelected) theme.primaryAccent else theme.glassBorder
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Full-bleed Preview Thumbnail
                val thumb = tab.thumbnail
                if (thumb != null && !tab.isStartPage) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    if (tab.isPrivate) listOf(Color(0xFF23232C), Color(0xFF131318))
                                    else listOf(theme.gradientTop, theme.gradientBottom)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.primaryAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = UrlUtils.monogramForTitle(tab.title, tab.url),
                                color = theme.primaryAccent,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Subtle iOS Translucent Close '×' Pill at Top-Right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close tab",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Authentic Safari Caption Below Each Tab Card (Favicon + Crisp Domain/Title)
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val fav = tab.favicon
            if (fav != null) {
                Image(
                    bitmap = fav.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(13.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            } else {
                Icon(
                    imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = theme.onSurfaceMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = tab.title,
                color = if (tab.isPrivate) Color(0xFFE5E5EA) else theme.onBackground,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
