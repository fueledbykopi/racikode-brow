package com.racikode.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Clean, high-clarity iOS 26 Safari Tab Overview & Tab Groups Switcher:
 * - Instant 1-tap Normal ↔ Private segmented switcher at top
 * - Horizontal Tab Groups pills strip (tap to switch OR drag any tab onto a group pill!)
 * - Drag-and-drop any tab onto another tab to automatically create a new Tab Group!
 * - High-contrast Tab Cards with crisp in-card header (favicon, title, domain, menu, close) + preview
 */
@Composable
fun TabSwitcherOverlay(
    allTabs: List<BrowserTab>,
    tabsInGroup: List<BrowserTab>,
    tabGroups: List<TabGroup>,
    activeTabId: String?,
    activeGroup: TabGroup,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: () -> Unit,
    onSwitchGroup: (String) -> Unit,
    onTogglePrivateMode: () -> Unit,
    onMergeTabsIntoGroup: (sourceTabId: String, targetTabId: String) -> TabGroup?,
    onMoveTabToGroup: (tabId: String, targetGroupId: String) -> Unit,
    onRenameTabGroup: (groupId: String, newName: String) -> Unit,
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

    // Drag-to-Group state
    var draggingTab by remember { mutableStateOf<BrowserTab?>(null) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var dragTotalDistance by remember { mutableFloatStateOf(0f) }
    var hoverTargetTabId by remember { mutableStateOf<String?>(null) }
    var hoverTargetGroupId by remember { mutableStateOf<String?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }

    // Newly created group quick rename prompt
    var newlyMergedGroup by remember { mutableStateOf<TabGroup?>(null) }

    val cardBounds = remember { mutableStateMapOf<String, Rect>() }
    val groupChipBounds = remember { mutableStateMapOf<String, Rect>() }

    val pinnedTabs = remember(tabsInGroup) { tabsInGroup.filter { it.isPinned } }
    val regularTabs = remember(tabsInGroup) { tabsInGroup.filterNot { it.isPinned } }
    val normalTabCount = remember(allTabs) { allTabs.count { !it.isPrivate } }
    val privateTabCount = remember(allTabs) { allTabs.count { it.isPrivate } }
    val normalGroups = remember(tabGroups) { tabGroups.filter { !it.isPrivate } }

    val groupLabel = when {
        activeGroup.isPrivate -> "Private"
        activeGroup.isDefault -> if (tabsInGroup.size == 1) "1 Tab" else "${tabsInGroup.size} Tabs"
        else -> activeGroup.name
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOrigin = coords.boundsInRoot().topLeft
            },
        color = if (activeGroup.isPrivate) {
            Color(0xF8101016)
        } else {
            theme.background.copy(alpha = 0.98f)
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Top Header: Instant 1-Tap Normal ↔ Private Segmented Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp),
                        color = if (activeGroup.isPrivate) Color(0xFF1D1D28) else theme.surfaceElevated,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ModeSegmentButton(
                                label = "Normal",
                                count = normalTabCount,
                                icon = Icons.Rounded.Public,
                                selected = !activeGroup.isPrivate,
                                isPrivateStyle = false,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (activeGroup.isPrivate) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePrivateMode()
                                    }
                                }
                            )
                            ModeSegmentButton(
                                label = "Private",
                                count = privateTabCount,
                                icon = Icons.Rounded.VisibilityOff,
                                selected = activeGroup.isPrivate,
                                isPrivateStyle = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (!activeGroup.isPrivate) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePrivateMode()
                                    }
                                }
                            )
                        }
                    }

                    // Close All in current group button
                    Surface(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onCloseAllInGroup() },
                        shape = RoundedCornerShape(14.dp),
                        color = if (activeGroup.isPrivate) Color(0xFF1D1D28) else theme.surfaceElevated,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Close all tabs",
                                tint = theme.dangerRed,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // 2. Horizontal Tab Groups Strip (in Normal mode — tap to switch OR drop dragged tab onto any group!)
                if (!activeGroup.isPrivate) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(normalGroups, key = { "grp_${it.id}" }) { grp ->
                            val isCurrent = grp.id == activeGroup.id
                            val isDropHover = hoverTargetGroupId == grp.id && draggingTab != null
                            val grpCount = allTabs.count { it.groupId == grp.id }
                            val grpColor = if (grp.isDefault) theme.primaryAccent else Color(grp.colorHex)

                            Surface(
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        groupChipBounds[grp.id] = coords.boundsInRoot()
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSwitchGroup(grp.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isDropHover -> grpColor.copy(alpha = 0.28f)
                                    isCurrent -> grpColor.copy(alpha = 0.18f)
                                    else -> theme.surfaceElevated
                                },
                                border = BorderStroke(
                                    width = if (isDropHover) 2.dp else if (isCurrent) 1.4.dp else 0.75.dp,
                                    color = if (isDropHover || isCurrent) grpColor else theme.glassBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(grpColor)
                                    )
                                    Text(
                                        text = if (grp.isDefault) "All Tabs" else grp.name,
                                        color = if (isCurrent || isDropHover) grpColor else theme.onSurface,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isCurrent || isDropHover) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = grpColor.copy(alpha = if (isCurrent) 0.22f else 0.12f)
                                    ) {
                                        Text(
                                            text = grpCount.toString(),
                                            color = if (isCurrent) grpColor else theme.onSurfaceMuted,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // "+ Group" quick button
                        item(key = "add_group_chip") {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenTabGroupsSheet() },
                                shape = RoundedCornerShape(14.dp),
                                color = theme.surfaceElevated,
                                border = BorderStroke(0.75.dp, theme.glassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Manage Tab Groups",
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Group",
                                        color = theme.primaryAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Drag-to-Group live status banner (or subtle hint when ≥ 2 normal tabs)
                if (!activeGroup.isPrivate && (draggingTab != null || tabsInGroup.size >= 2)) {
                    val bannerText = when {
                        draggingTab != null && hoverTargetTabId != null ->
                            "Lepaskan untuk gabung menjadi Tab Group!"
                        draggingTab != null && hoverTargetGroupId != null -> {
                            val targetGrpName = normalGroups.firstOrNull { it.id == hoverTargetGroupId }?.name ?: "Group"
                            "Lepaskan untuk pindah ke \"$targetGrpName\""
                        }
                        draggingTab != null ->
                            "Seret ke tab lain untuk buat Tab Group, atau ke chip grup di atas"
                        else ->
                            "Tahan & seret tab ke tab lain untuk membuat Tab Group"
                    }
                    val isActiveDrag = draggingTab != null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActiveDrag) theme.primaryAccent.copy(alpha = 0.18f) else theme.surfaceElevated.copy(alpha = 0.72f),
                        border = BorderStroke(
                            width = if (isActiveDrag) 1.2.dp else 0.5.dp,
                            color = if (isActiveDrag) theme.primaryAccent else theme.glassBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = null,
                                tint = if (isActiveDrag) theme.primaryAccent else theme.onSurfaceMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = bannerText,
                                color = if (isActiveDrag) theme.primaryAccent else theme.onSurfaceMuted,
                                fontSize = 11.5.sp,
                                fontWeight = if (isActiveDrag) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 4. Pinned Tabs Strip
                if (pinnedTabs.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pinnedTabs, key = { "pin_${it.id}" }) { pTab ->
                            val isSel = pTab.id == activeTabId
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectTab(pTab.id)
                                        onDone()
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) theme.primaryAccent.copy(alpha = 0.18f) else theme.surfaceElevated,
                                border = BorderStroke(
                                    width = if (isSel) 1.3.dp else 0.75.dp,
                                    color = if (isSel) theme.primaryAccent else theme.glassBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                                        modifier = Modifier.width(88.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Clean 2-Column High-Clarity Tab Card Grid with Drag-to-Group Support
                val displayTabs = regularTabs.ifEmpty { pinnedTabs }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(displayTabs, key = { it.id }) { tab ->
                        val isBeingDragged = draggingTab?.id == tab.id
                        val isDropTarget = hoverTargetTabId == tab.id && draggingTab != null && draggingTab?.id != tab.id

                        CleanTabCard(
                            tab = tab,
                            isSelected = tab.id == activeTabId,
                            isBeingDragged = isBeingDragged,
                            isDropTarget = isDropTarget,
                            onBoundsChanged = { rect -> cardBounds[tab.id] = rect },
                            onSelect = {
                                onSelectTab(tab.id)
                                onDone()
                            },
                            onClose = { onCloseTab(tab.id) },
                            onOpenMenu = { contextTab = tab },
                            onDragStart = { localOffset ->
                                if (!activeGroup.isPrivate) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingTab = tab
                                    dragTotalDistance = 0f
                                    val rect = cardBounds[tab.id]
                                    dragPointerRoot = (rect?.topLeft ?: Offset.Zero) + localOffset
                                } else {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    contextTab = tab
                                }
                            },
                            onDragMove = { dragAmount ->
                                if (draggingTab != null) {
                                    dragTotalDistance += hypot(dragAmount.x, dragAmount.y)
                                    dragPointerRoot += dragAmount
                                    val pt = dragPointerRoot
                                    val hitTab = cardBounds.entries.firstOrNull { (id, rect) ->
                                        id != tab.id && rect.contains(pt)
                                    }?.key
                                    val hitGroup = if (hitTab == null) {
                                        groupChipBounds.entries.firstOrNull { (gid, rect) ->
                                            gid != tab.groupId && rect.contains(pt)
                                        }?.key
                                    } else null

                                    if (hitTab != hoverTargetTabId && hitTab != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    hoverTargetTabId = hitTab
                                    hoverTargetGroupId = hitGroup
                                }
                            },
                            onDragEnd = {
                                val src = draggingTab
                                val targetTab = hoverTargetTabId
                                val targetGrp = hoverTargetGroupId
                                val movedDist = dragTotalDistance

                                draggingTab = null
                                hoverTargetTabId = null
                                hoverTargetGroupId = null
                                dragTotalDistance = 0f

                                if (src != null) {
                                    when {
                                        targetTab != null -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val created = onMergeTabsIntoGroup(src.id, targetTab)
                                            if (created != null && !created.isDefault) {
                                                newlyMergedGroup = created
                                            }
                                        }
                                        targetGrp != null -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onMoveTabToGroup(src.id, targetGrp)
                                        }
                                        movedDist < 24f -> {
                                            contextTab = src
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                draggingTab = null
                                hoverTargetTabId = null
                                hoverTargetGroupId = null
                                dragTotalDistance = 0f
                            }
                        )
                    }
                }
            }

            // Floating Ghost Preview while dragging a tab card
            draggingTab?.let { dragged ->
                val localOffset = dragPointerRoot - rootOrigin
                Surface(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (localOffset.x - 160f).roundToInt(),
                                (localOffset.y - 110f).roundToInt()
                            )
                        }
                        .width(156.dp)
                        .scale(1.04f)
                        .shadow(20.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated.copy(alpha = 0.94f),
                    border = BorderStroke(2.dp, theme.primaryAccent)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dragged.title,
                                color = theme.onSurface,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hoverTargetTabId != null) "Gabung ke Tab Group"
                                else UrlUtils.formatDisplayHost(dragged.url),
                                color = if (hoverTargetTabId != null) theme.primaryAccent else theme.onSurfaceMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 6. Floating iOS 26 Liquid Glass Bottom Control Row
            // [ + ]     [  3 Tabs ⌄  ]     [ ✓ ]
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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

    // Quick Rename Dialog right after Drag-to-Group creates a new Tab Group
    newlyMergedGroup?.let { grp ->
        var groupName by remember(grp.id) { mutableStateOf(grp.name) }
        AlertDialog(
            onDismissRequest = { newlyMergedGroup = null },
            containerColor = theme.surface,
            titleContentColor = theme.onSurface,
            textContentColor = theme.onSurface,
            shape = RoundedCornerShape(22.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(grp.colorHex))
                    )
                    Text("Tab Group Dibuat!", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Beri nama Tab Group baru kamu:",
                        color = theme.onSurfaceMuted,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (groupName.isNotBlank() && groupName.trim() != grp.name) {
                            onRenameTabGroup(grp.id, groupName.trim())
                        }
                        newlyMergedGroup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent)
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { newlyMergedGroup = null }) {
                    Text("OK")
                }
            }
        )
    }

    // Tab Context Menu Dialog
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
private fun ModeSegmentButton(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    isPrivateStyle: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val activeBg = when {
        selected && isPrivateStyle -> Color(0xFF6D28D9)
        selected -> theme.primaryAccent
        else -> Color.Transparent
    }
    val contentColor = when {
        selected -> Color.White
        isPrivateStyle -> Color(0xFFB8B4CC)
        else -> theme.onSurfaceMuted
    }

    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(activeBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(modifier = Modifier.width(5.dp))
        Surface(
            shape = CircleShape,
            color = if (selected) Color.White.copy(alpha = 0.24f) else theme.glassBorder.copy(alpha = 0.35f)
        ) {
            Text(
                text = count.toString(),
                color = contentColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun CleanTabCard(
    tab: BrowserTab,
    isSelected: Boolean,
    isBeingDragged: Boolean,
    isDropTarget: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onOpenMenu: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val targetScale by animateFloatAsState(
        targetValue = when {
            isDropTarget -> 1.04f
            isBeingDragged -> 0.94f
            else -> 1f
        },
        label = "tab_card_scale"
    )

    val cardBg = if (tab.isPrivate) Color(0xFF1D1D28) else theme.surface
    val headerBg = if (tab.isPrivate) Color(0xFF272736) else theme.surfaceElevated
    val titleColor = if (tab.isPrivate) Color.White else theme.onSurface
    val subColor = if (tab.isPrivate) Color(0xFFB4B4C6) else theme.onSurfaceMuted
    val borderColor = when {
        isDropTarget -> theme.primaryAccent
        isSelected -> theme.primaryAccent
        else -> theme.glassBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(targetScale)
            .alpha(if (isBeingDragged) 0.32f else 1f)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) }
            .pointerInput(tab.id, tab.isPrivate) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset -> onDragStart(offset) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragMove(dragAmount)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel
                )
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isDropTarget) 3.dp else if (isSelected) 2.2.dp else 0.9.dp,
            color = borderColor
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Crisp In-Card Header Strip (Favicon + Clear Title + Domain + Menu + Close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Favicon badge
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (tab.isPrivate) Color(0xFF3A3452)
                            else theme.primaryAccent.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val fav = tab.favicon
                    if (fav != null) {
                        Image(
                            bitmap = fav.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        Icon(
                            imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (tab.isPrivate) Color(0xFFC4B5FD) else theme.primaryAccent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.title.ifBlank { "Start Page" },
                        color = titleColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tab.isStartPage) {
                            if (tab.isPrivate) "Private Mode" else "Start Page"
                        } else {
                            UrlUtils.formatDisplayHost(tab.url)
                        },
                        color = subColor,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Menu '⋮' button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onOpenMenu() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Tab options",
                        tint = subColor,
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Close '×' button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (tab.isPrivate) Color.White.copy(alpha = 0.12f)
                            else theme.onSurface.copy(alpha = 0.08f)
                        )
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close tab",
                        tint = titleColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Clean Preview Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f)
            ) {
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
                                    if (tab.isPrivate) listOf(Color(0xFF232232), Color(0xFF13131B))
                                    else listOf(theme.gradientTop, theme.gradientBottom)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (tab.isPrivate) Color(0xFF6D28D9).copy(alpha = 0.25f)
                                        else theme.primaryAccent.copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = UrlUtils.monogramForTitle(tab.title, tab.url),
                                    color = if (tab.isPrivate) Color(0xFFD8B4FE) else theme.primaryAccent,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (tab.isStartPage) {
                                    if (tab.isPrivate) "Private Tab" else "New Tab"
                                } else {
                                    UrlUtils.formatDisplayHost(tab.url)
                                },
                                color = subColor,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }

                // Active tab crisp pill badge
                if (isSelected) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = theme.primaryAccent
                    ) {
                        Text(
                            text = "Aktif",
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Drop-to-Group glowing overlay when another tab is dragged over this card!
                androidx.compose.animation.AnimatedVisibility(
                    visible = isDropTarget,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(theme.primaryAccent.copy(alpha = 0.28f))
                            .border(2.dp, theme.primaryAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = theme.primaryAccent,
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "+ Tab Group",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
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
