package com.racikode.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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

private enum class ChromeHubPane {
    TABS,
    PRIVATE,
    GROUPS
}

private sealed interface ChromeGridItem {
    val stableKey: String
    data class SingleTab(val tab: BrowserTab) : ChromeGridItem {
        override val stableKey: String = "tab_${tab.id}"
    }
    data class GroupFolder(val group: TabGroup, val tabs: List<BrowserTab>) : ChromeGridItem {
        override val stableKey: String = "grp_${group.id}"
    }
}

/**
 * Latest Google Chrome Android-inspired Tab Switcher Hub:
 * - Top Hub Bar: [ + New ]   [ (N) Tabs  |  Incognito  |  Groups ]   [ ⋮ ]
 * - Unified 2-column Tab Grid with individual Tab Cards + 2x2 Thumbnail Tab Group Folder Cards
 * - Drag any tab onto another tab to create a new Tab Group, or drop onto an existing Group Folder Card
 * - Tap any Tab Group Folder Card to open the expanded Chrome Tab Group modal with inline name & color picker
 * - Dedicated Private (Incognito) and Tab Groups Hub panes with 1-tap switching
 */
@Composable
fun TabSwitcherOverlay(
    allTabs: List<BrowserTab>,
    tabGroups: List<TabGroup>,
    activeTabId: String?,
    activeGroup: TabGroup,
    isMediaPlayingTab: (String) -> Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: (groupId: String, isPrivate: Boolean) -> Unit,
    onCreateTabGroup: (name: String, colorHex: Long) -> Unit,
    onSwitchGroup: (String) -> Unit,
    onMergeTabsIntoGroup: (sourceTabId: String, targetTabId: String) -> TabGroup?,
    onMoveTabToGroup: (tabId: String, targetGroupId: String) -> Unit,
    onRenameTabGroup: (groupId: String, newName: String) -> Unit,
    onUpdateTabGroupColor: (groupId: String, colorHex: Long) -> Unit,
    onUngroupTabGroup: (groupId: String) -> Unit,
    onDeleteTabGroup: (groupId: String) -> Unit,
    onTogglePinTab: (String) -> Unit,
    onRequestMoveTab: (BrowserTab) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onCloseOtherTabs: (String) -> Unit,
    onCloseAllInGroup: (String) -> Unit,
    onRestoreClosedTab: (BrowserTab) -> Unit = {},
    onDone: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    if (theme.isSpeedMode) {
        SpeedModeTabListOverlay(
            allTabs = allTabs,
            activeTabId = activeTabId,
            activeGroup = activeGroup,
            onSelectTab = onSelectTab,
            onCloseTab = onCloseTab,
            onCreateTab = onCreateTab,
            onDone = onDone
        )
        return
    }
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    var currentPane by remember(activeGroup.isPrivate) {
        mutableStateOf(if (activeGroup.isPrivate) ChromeHubPane.PRIVATE else ChromeHubPane.TABS)
    }
    var expandedGroupId by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var contextTab by remember { mutableStateOf<BrowserTab?>(null) }
    var editingGroup by remember { mutableStateOf<TabGroup?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var lastClosedTab by remember { mutableStateOf<BrowserTab?>(null) }

    androidx.compose.runtime.LaunchedEffect(lastClosedTab?.id) {
        if (lastClosedTab != null) {
            kotlinx.coroutines.delay(4500L)
            lastClosedTab = null
        }
    }

    val closeTabWithUndo: (BrowserTab) -> Unit = { target ->
        lastClosedTab = target
        onCloseTab(target.id)
    }

    // Drag-to-Group state
    var draggingTab by remember { mutableStateOf<BrowserTab?>(null) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var dragTotalDistance by remember { mutableFloatStateOf(0f) }
    var hoverTargetTabId by remember { mutableStateOf<String?>(null) }
    var hoverTargetGroupId by remember { mutableStateOf<String?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }

    val tabCardBounds = remember { mutableStateMapOf<String, Rect>() }
    val groupFolderBounds = remember { mutableStateMapOf<String, Rect>() }

    val normalTabs = remember(allTabs) { allTabs.filterNot { it.isPrivate } }
    val privateTabs = remember(allTabs) { allTabs.filter { it.isPrivate } }
    val customGroups = remember(tabGroups) { tabGroups.filter { !it.isPrivate && !it.isDefault } }

    // Unified Chrome grid items for Normal pane: custom Tab Group Folder Cards + ungrouped normal tabs
    val unifiedNormalItems = remember(normalTabs, customGroups) {
        buildList<ChromeGridItem> {
            customGroups.forEach { grp ->
                val members = normalTabs.filter { it.groupId == grp.id }
                if (members.isNotEmpty()) {
                    add(ChromeGridItem.GroupFolder(grp, members))
                }
            }
            normalTabs
                .filter { it.groupId == TabGroup.DEFAULT_GROUP_ID }
                .sortedByDescending { it.isPinned }
                .forEach { tab ->
                    add(ChromeGridItem.SingleTab(tab))
                }
        }
    }

    val isIncognitoPane = currentPane == ChromeHubPane.PRIVATE
    val hubBg = if (isIncognitoPane) Color(0xFF121118) else theme.background
    val hubSurface = if (isIncognitoPane) Color(0xFF1E1C2A) else theme.surfaceElevated
    val hubAccent = if (isIncognitoPane) Color(0xFFA78BFA) else theme.primaryAccent
    val hubOnBg = if (isIncognitoPane) Color.White else theme.onBackground
    val hubMuted = if (isIncognitoPane) Color(0xFFA6A1BC) else theme.onSurfaceMuted

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords -> rootOrigin = coords.boundsInRoot().topLeft },
        color = hubBg
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Latest Google Chrome Top Hub Bar
                // [ + ]     [ (N) | Incognito | Groups ]     [ ⋮ ]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left: Chrome New Tab / New Group '+' Button
                    Surface(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable {
                                when (currentPane) {
                                    ChromeHubPane.TABS -> {
                                        onCreateTab(TabGroup.DEFAULT_GROUP_ID, false)
                                        onDone()
                                    }
                                    ChromeHubPane.PRIVATE -> {
                                        onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                                        onDone()
                                    }
                                    ChromeHubPane.GROUPS -> {
                                        showCreateGroupDialog = true
                                    }
                                }
                            },
                        shape = CircleShape,
                        color = hubSurface,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New",
                                tint = hubOnBg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Center: Iconic 3-Way Google Chrome Hub Switcher Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hubSurface,
                        border = BorderStroke(0.85.dp, if (isIncognitoPane) Color(0x44A78BFA) else theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ChromeHubPillButton(
                                selected = currentPane == ChromeHubPane.TABS,
                                activeColor = theme.primaryAccent,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentPane = ChromeHubPane.TABS
                                }
                            ) { contentTint ->
                                ModernTabCounterGlyph(
                                    tabCount = normalTabs.size,
                                    color = contentTint,
                                    size = 20.dp
                                )
                            }

                            ChromeHubPillButton(
                                selected = currentPane == ChromeHubPane.PRIVATE,
                                activeColor = Color(0xFF7C3AED),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentPane = ChromeHubPane.PRIVATE
                                }
                            ) { contentTint ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = "Private Tabs",
                                        tint = contentTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (privateTabs.isNotEmpty()) {
                                        Text(
                                            text = privateTabs.size.toString(),
                                            color = contentTint,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            ChromeHubPillButton(
                                selected = currentPane == ChromeHubPane.GROUPS,
                                activeColor = theme.primaryAccent,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentPane = ChromeHubPane.GROUPS
                                }
                            ) { contentTint ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = "Tab Groups",
                                        tint = contentTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (customGroups.isNotEmpty()) {
                                        Text(
                                            text = customGroups.size.toString(),
                                            color = contentTint,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right: Chrome Overflow Menu '⋮'
                    Box {
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { showOverflowMenu = true },
                            shape = CircleShape,
                            color = hubSurface,
                            border = BorderStroke(0.75.dp, theme.glassBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Tab menu",
                                    tint = hubOnBg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("New tab") },
                                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onCreateTab(TabGroup.DEFAULT_GROUP_ID, false)
                                    onDone()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Private tab") },
                                leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                                    onDone()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Tab Group") },
                                leadingIcon = { Icon(Icons.Rounded.Layers, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showCreateGroupDialog = true
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isIncognitoPane) "Close all Private tabs" else "Close ungrouped tabs",
                                        color = theme.dangerRed
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = theme.dangerRed)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onCloseAllInGroup(
                                        if (isIncognitoPane) TabGroup.PRIVATE_GROUP_ID else TabGroup.DEFAULT_GROUP_ID
                                    )
                                }
                            )
                        }
                    }
                }

                // Live drag-to-group guidance banner (shown ONLY while actively dragging — clean Chrome grid otherwise!)
                if (currentPane == ChromeHubPane.TABS && draggingTab != null) {
                    val hintText = when {
                        hoverTargetTabId != null ->
                            "Lepaskan untuk membuat Tab Group baru!"
                        hoverTargetGroupId != null -> {
                            val name = customGroups.firstOrNull { it.id == hoverTargetGroupId }?.name ?: "Group"
                            "Lepaskan untuk masukkan ke grup \"$name\""
                        }
                        else ->
                            "Seret ke atas tab atau folder grup lain"
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = hubAccent.copy(alpha = 0.2f),
                        border = BorderStroke(width = 1.2.dp, color = hubAccent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = null,
                                tint = hubAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = hintText,
                                color = hubAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2. Active Chrome Hub Content Pane
                when (currentPane) {
                    ChromeHubPane.TABS -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 8.dp,
                                bottom = 92.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(unifiedNormalItems, key = { it.stableKey }) { item ->
                                when (item) {
                                    is ChromeGridItem.GroupFolder -> {
                                        val isDropHover = hoverTargetGroupId == item.group.id && draggingTab != null
                                        val containsActive = item.tabs.any { it.id == activeTabId }
                                        ChromeTabGroupFolderCard(
                                            group = item.group,
                                            tabs = item.tabs,
                                            isActiveGroup = containsActive,
                                            isDropTarget = isDropHover,
                                            onBoundsChanged = { rect -> groupFolderBounds[item.group.id] = rect },
                                            onOpenGroup = { expandedGroupId = item.group.id },
                                            onEditGroup = { editingGroup = item.group },
                                            onUngroup = { onUngroupTabGroup(item.group.id) },
                                            onCloseGroup = { onDeleteTabGroup(item.group.id) }
                                        )
                                    }
                                    is ChromeGridItem.SingleTab -> {
                                        val tab = item.tab
                                        val isBeingDragged = draggingTab?.id == tab.id
                                        val isDropTarget = hoverTargetTabId == tab.id && draggingTab != null && draggingTab?.id != tab.id
                                        ChromeTabCard(
                                            tab = tab,
                                            isSelected = tab.id == activeTabId,
                                            isPlayingMedia = isMediaPlayingTab(tab.id),
                                            isBeingDragged = isBeingDragged,
                                            isDropTarget = isDropTarget,
                                            isIncognitoStyle = false,
                                            onBoundsChanged = { rect -> tabCardBounds[tab.id] = rect },
                                            onSelect = {
                                                onSelectTab(tab.id)
                                                onDone()
                                            },
                                            onClose = { closeTabWithUndo(tab) },
                                            onOpenMenu = { contextTab = tab },
                                            onDragStart = { localOffset ->
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingTab = tab
                                                dragTotalDistance = 0f
                                                val rect = tabCardBounds[tab.id]
                                                dragPointerRoot = (rect?.topLeft ?: Offset.Zero) + localOffset
                                            },
                                            onDragMove = { dragAmount ->
                                                if (draggingTab != null) {
                                                    dragTotalDistance += hypot(dragAmount.x, dragAmount.y)
                                                    dragPointerRoot += dragAmount
                                                    val pt = dragPointerRoot
                                                    val hitGroup = groupFolderBounds.entries.firstOrNull { (_, rect) ->
                                                        rect.contains(pt)
                                                    }?.key
                                                    val hitTab = if (hitGroup == null) {
                                                        tabCardBounds.entries.firstOrNull { (id, rect) ->
                                                            id != tab.id && rect.contains(pt)
                                                        }?.key
                                                    } else null

                                                    if ((hitTab != hoverTargetTabId && hitTab != null) ||
                                                        (hitGroup != hoverTargetGroupId && hitGroup != null)
                                                    ) {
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
                                                val moved = dragTotalDistance

                                                draggingTab = null
                                                hoverTargetTabId = null
                                                hoverTargetGroupId = null
                                                dragTotalDistance = 0f

                                                if (src != null) {
                                                    when {
                                                        targetGrp != null -> {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            onMoveTabToGroup(src.id, targetGrp)
                                                        }
                                                        targetTab != null -> {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            val created = onMergeTabsIntoGroup(src.id, targetTab)
                                                            if (created != null && !created.isDefault) {
                                                                editingGroup = created
                                                            }
                                                        }
                                                        moved < 24f -> {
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
                        }
                    }

                    ChromeHubPane.PRIVATE -> {
                        if (privateTabs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF7C3AED).copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = null,
                                            tint = Color(0xFFC4B5FD),
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Text(
                                        text = "Private Browsing",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Riwayat & cache tidak disimpan. Tap tombol di bawah untuk membuka tab Private baru.",
                                        color = Color(0xFFA6A1BC),
                                        fontSize = 13.sp
                                    )
                                    Button(
                                        onClick = {
                                            onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                                            onDone()
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED))
                                    ) {
                                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("New Private Tab")
                                    }
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 8.dp,
                                    bottom = 92.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(privateTabs, key = { "priv_${it.id}" }) { tab ->
                                    ChromeTabCard(
                                        tab = tab,
                                        isSelected = tab.id == activeTabId,
                                        isPlayingMedia = isMediaPlayingTab(tab.id),
                                        isBeingDragged = false,
                                        isDropTarget = false,
                                        isIncognitoStyle = true,
                                        onBoundsChanged = {},
                                        onSelect = {
                                            onSelectTab(tab.id)
                                            onDone()
                                        },
                                        onClose = { closeTabWithUndo(tab) },
                                        onOpenMenu = { contextTab = tab },
                                        onDragStart = { contextTab = tab },
                                        onDragMove = {},
                                        onDragEnd = {},
                                        onDragCancel = {}
                                    )
                                }
                            }
                        }
                    }

                    ChromeHubPane.GROUPS -> {
                        if (customGroups.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(theme.primaryAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GridView,
                                            contentDescription = null,
                                            tint = theme.primaryAccent,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = "Belum Ada Tab Group",
                                        color = theme.onBackground,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Seret satu tab ke atas tab lain, atau buat Tab Group baru untuk mengelompokkan situs.",
                                        color = theme.onSurfaceMuted,
                                        fontSize = 13.sp
                                    )
                                    Button(
                                        onClick = { showCreateGroupDialog = true },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent)
                                    ) {
                                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Buat Tab Group")
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 8.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(customGroups, key = { "hub_grp_${it.id}" }) { grp ->
                                    val members = normalTabs.filter { it.groupId == grp.id }
                                    ChromeTabGroupHubListCard(
                                        group = grp,
                                        tabs = members,
                                        onOpen = {
                                            if (members.isNotEmpty()) {
                                                expandedGroupId = grp.id
                                            } else {
                                                onSwitchGroup(grp.id)
                                                onDone()
                                            }
                                        },
                                        onEdit = { editingGroup = grp },
                                        onUngroup = { onUngroupTabGroup(grp.id) },
                                        onDelete = { onDeleteTabGroup(grp.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Ghost Preview while dragging a tab
            draggingTab?.let { dragged ->
                val localOffset = dragPointerRoot - rootOrigin
                Surface(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (localOffset.x - 150f).roundToInt(),
                                (localOffset.y - 105f).roundToInt()
                            )
                        }
                        .width(164.dp)
                        .scale(1.05f)
                        .shadow(22.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated.copy(alpha = 0.96f),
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
                                text = when {
                                    hoverTargetTabId != null -> "+ Buat Tab Group"
                                    hoverTargetGroupId != null -> "+ Masukkan ke Grup"
                                    else -> UrlUtils.formatDisplayHost(dragged.url)
                                },
                                color = if (hoverTargetTabId != null || hoverTargetGroupId != null) theme.primaryAccent else theme.onSurfaceMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Bottom Floating Action Bar (Chrome Material You FABs: Quick New + Done)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            when (currentPane) {
                                ChromeHubPane.TABS -> {
                                    onCreateTab(TabGroup.DEFAULT_GROUP_ID, false)
                                    onDone()
                                }
                                ChromeHubPane.PRIVATE -> {
                                    onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                                    onDone()
                                }
                                ChromeHubPane.GROUPS -> showCreateGroupDialog = true
                            }
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = hubSurface,
                    border = BorderStroke(0.9.dp, if (isIncognitoPane) Color(0x55A78BFA) else theme.glassBorder),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = hubAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when (currentPane) {
                                ChromeHubPane.TABS -> "New Tab"
                                ChromeHubPane.PRIVATE -> "Private Tab"
                                ChromeHubPane.GROUPS -> "New Group"
                            },
                            color = hubOnBg,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onDone),
                    shape = RoundedCornerShape(18.dp),
                    color = hubAccent,
                    shadowElevation = 12.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Done",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Done",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Chrome-style "Tab closed · UNDO" Floating Snackbar
            AnimatedVisibility(
                visible = lastClosedTab != null,
                enter = fadeIn() + scaleIn(initialScale = 0.94f),
                exit = fadeOut() + scaleOut(targetScale = 0.94f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 74.dp)
            ) {
                lastClosedTab?.let { closed ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xEE222226),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                        shadowElevation = 14.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Closed \"${closed.title.ifBlank { "Tab" }}\"",
                                color = Color.White,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 10.dp)
                            )
                            Text(
                                text = "UNDO",
                                color = theme.primaryAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onRestoreClosedTab(closed)
                                        lastClosedTab = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 3. Expanded Chrome Tab Group Overlay Modal (opens when tapping a Tab Group Folder Card!)
            val expandedGroup = expandedGroupId?.let { id -> customGroups.firstOrNull { it.id == id } }
            androidx.compose.animation.AnimatedVisibility(
                visible = expandedGroup != null,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.92f),
                modifier = Modifier.fillMaxSize()
            ) {
                if (expandedGroup != null) {
                    val groupTabs = normalTabs.filter { it.groupId == expandedGroup.id }
                    ChromeExpandedGroupOverlay(
                        group = expandedGroup,
                        tabs = groupTabs,
                        activeTabId = activeTabId,
                        isMediaPlayingTab = isMediaPlayingTab,
                        onSelectTab = { tabId ->
                            onSelectTab(tabId)
                            expandedGroupId = null
                            onDone()
                        },
                        onCloseTab = { tabId ->
                            onCloseTab(tabId)
                            if (groupTabs.size <= 1) expandedGroupId = null
                        },
                        onAddTabInGroup = {
                            onCreateTab(expandedGroup.id, false)
                            expandedGroupId = null
                            onDone()
                        },
                        onUpdateColor = { hex -> onUpdateTabGroupColor(expandedGroup.id, hex) },
                        onRenameClick = { editingGroup = expandedGroup },
                        onUngroup = {
                            onUngroupTabGroup(expandedGroup.id)
                            expandedGroupId = null
                        },
                        onDeleteGroup = {
                            onDeleteTabGroup(expandedGroup.id)
                            expandedGroupId = null
                        },
                        onRemoveTabFromGroup = { tabId ->
                            onMoveTabToGroup(tabId, TabGroup.DEFAULT_GROUP_ID)
                        },
                        onDismiss = { expandedGroupId = null }
                    )
                }
            }
        }
    }

    // Rename & Color Edit Dialog (also shown right after Drag-to-Group!)
    editingGroup?.let { grp ->
        ChromeGroupEditorDialog(
            title = "Edit Tab Group",
            initialName = grp.name,
            initialColorHex = grp.colorHex,
            onSave = { name, colorHex ->
                onRenameTabGroup(grp.id, name)
                onUpdateTabGroupColor(grp.id, colorHex)
                editingGroup = null
            },
            onDismiss = { editingGroup = null }
        )
    }

    if (showCreateGroupDialog) {
        ChromeGroupEditorDialog(
            title = "New Tab Group",
            initialName = "",
            initialColorHex = TabGroup.PaletteColors[customGroups.size % TabGroup.PaletteColors.size],
            onSave = { name, colorHex ->
                onCreateTabGroup(name, colorHex)
                showCreateGroupDialog = false
            },
            onDismiss = { showCreateGroupDialog = false }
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
private fun ChromeHubPillButton(
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    content: @Composable (contentTint: Color) -> Unit
) {
    val theme = LocalBrowserTheme.current
    val bg = if (selected) activeColor else Color.Transparent
    val tint = if (selected) Color.White else theme.onSurfaceMuted
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        content(tint)
    }
}

/**
 * Latest Google Chrome Tab Card:
 * Crisp Material You rounded card with single-line header (favicon + title + close) & thumbnail body.
 */
@Composable
private fun ChromeTabCard(
    tab: BrowserTab,
    isSelected: Boolean,
    isPlayingMedia: Boolean,
    isBeingDragged: Boolean,
    isDropTarget: Boolean,
    isIncognitoStyle: Boolean,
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
    val haptics = LocalHapticFeedback.current
    var swipeOffsetX by remember(tab.id) { mutableFloatStateOf(0f) }
    val animatedSwipeX by animateFloatAsState(
        targetValue = swipeOffsetX,
        label = "chrome_tab_swipe_x"
    )
    val swipeAlpha = (1f - (kotlin.math.abs(animatedSwipeX) / 260f)).coerceIn(0.22f, 1f)

    val targetScale by animateFloatAsState(
        targetValue = when {
            isDropTarget -> 1.04f
            isBeingDragged -> 0.93f
            else -> 1f
        },
        label = "chrome_tab_card_scale"
    )

    val accent = if (isIncognitoStyle) Color(0xFFA78BFA) else theme.primaryAccent
    val cardBg = if (isIncognitoStyle) Color(0xFF1D1B29) else theme.surface
    val headerBg = if (isIncognitoStyle) Color(0xFF282538) else theme.surfaceElevated
    val titleColor = if (isIncognitoStyle) Color.White else theme.onSurface
    val subColor = if (isIncognitoStyle) Color(0xFFB6B1CC) else theme.onSurfaceMuted

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(animatedSwipeX.roundToInt(), 0) }
            .scale(targetScale)
            .alpha(if (isBeingDragged) 0.3f else swipeAlpha)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) }
            .pointerInput(tab.id, isIncognitoStyle) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(swipeOffsetX) > 115f) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClose()
                        }
                        swipeOffsetX = 0f
                    },
                    onDragCancel = { swipeOffsetX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(-300f, 300f)
                    }
                )
            }
            .pointerInput(tab.id, isIncognitoStyle) {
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
            width = when {
                isDropTarget -> 3.dp
                isSelected -> 2.4.dp
                else -> 0.8.dp
            },
            color = when {
                isDropTarget -> accent
                isSelected -> accent
                else -> theme.glassBorder.copy(alpha = 0.7f)
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Authentic Latest Google Chrome Card Header: [Favicon] Title [×]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    val fav = tab.favicon
                    if (fav != null) {
                        Image(
                            bitmap = fav.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    } else {
                        Icon(
                            imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Text(
                    text = tab.title.ifBlank { "New Tab" },
                    color = titleColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close tab",
                        tint = titleColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Thumbnail Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(15.dp))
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
                                    if (isIncognitoStyle) listOf(Color(0xFF252236), Color(0xFF151320))
                                    else listOf(theme.gradientTop, theme.gradientBottom)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = UrlUtils.monogramForTitle(tab.title, tab.url),
                                    color = accent,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (tab.isStartPage) {
                                    if (tab.isPrivate) "Private" else "New Tab"
                                } else {
                                    UrlUtils.formatDisplayHost(tab.url)
                                },
                                color = subColor,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }

                // Live Audio/YouTube Playing Badge!
                if (isPlayingMedia) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(0xCC0F172A)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Playing audio",
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Playing",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Active Pill Badge
                if (isSelected) {
                    val onAccent = com.racikode.browser.ui.theme.contrastColorOn(accent)
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = accent
                    ) {
                        Text(
                            text = "Aktif",
                            color = onAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Drop-to-Group overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = isDropTarget,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    val onAccent = com.racikode.browser.ui.theme.contrastColorOn(accent)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(accent.copy(alpha = 0.3f))
                            .border(2.dp, accent, RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accent,
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = onAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "+ Tab Group",
                                    color = onAccent,
                                    fontSize = 11.5.sp,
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

/**
 * Latest Google Chrome Tab Group Folder Card (2x2 Mini Thumbnail Collage right in the main Tab Grid!)
 */
@Composable
private fun ChromeTabGroupFolderCard(
    group: TabGroup,
    tabs: List<BrowserTab>,
    isActiveGroup: Boolean,
    isDropTarget: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onOpenGroup: () -> Unit,
    onEditGroup: () -> Unit,
    onUngroup: () -> Unit,
    onCloseGroup: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val groupColor = Color(group.colorHex)
    var showMenu by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isDropTarget) 1.04f else 1f,
        label = "group_folder_scale"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) }
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenGroup),
        shape = RoundedCornerShape(20.dp),
        color = theme.surface,
        border = BorderStroke(
            width = if (isDropTarget) 3.dp else if (isActiveGroup) 2.2.dp else 1.2.dp,
            color = if (isDropTarget || isActiveGroup) groupColor else groupColor.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Colored Chrome Group Folder Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(groupColor.copy(alpha = 0.16f))
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(groupColor)
                )
                Text(
                    text = group.name,
                    color = theme.onSurface,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = groupColor.copy(alpha = 0.24f)
                ) {
                    Text(
                        text = tabs.size.toString(),
                        color = theme.onSurface,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                Box {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { showMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Group options",
                            tint = theme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Rename & Color") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = { showMenu = false; onEditGroup() }
                        )
                        DropdownMenuItem(
                            text = { Text("Ungroup tabs") },
                            leadingIcon = { Icon(Icons.Rounded.UnfoldLess, null) },
                            onClick = { showMenu = false; onUngroup() }
                        )
                        DropdownMenuItem(
                            text = { Text("Close group", color = theme.dangerRed) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = theme.dangerRed) },
                            onClick = { showMenu = false; onCloseGroup() }
                        )
                    }
                }
            }

            // 2x2 Mini-Thumbnail Collage Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f)
                    .padding(6.dp)
            ) {
                ChromeMiniCollageGrid(
                    tabs = tabs,
                    groupColor = groupColor,
                    modifier = Modifier.fillMaxSize()
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = isDropTarget,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(groupColor.copy(alpha = 0.34f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = groupColor
                        ) {
                            Text(
                                text = "+ Add to Group",
                                color = com.racikode.browser.ui.theme.contrastColorOn(groupColor),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeMiniCollageGrid(
    tabs: List<BrowserTab>,
    groupColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (row in 0..1) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (col in 0..1) {
                    val idx = row * 2 + col
                    val isOverflowTile = idx == 3 && tabs.size > 4
                    val tileTab = tabs.getOrNull(idx)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isOverflowTile -> groupColor.copy(alpha = 0.22f)
                                    tileTab != null -> theme.surfaceElevated
                                    else -> theme.surfaceElevated.copy(alpha = 0.42f)
                                }
                            )
                            .border(0.5.dp, theme.glassBorder.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isOverflowTile -> {
                                Text(
                                    text = "+${tabs.size - 3}",
                                    color = groupColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            tileTab != null -> {
                                val thumb = tileTab.thumbnail
                                if (thumb != null && !tileTab.isStartPage) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val fav = tileTab.favicon
                                    if (fav != null) {
                                        Image(
                                            bitmap = fav.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Text(
                                            text = UrlUtils.monogramForTitle(tileTab.title, tileTab.url),
                                            color = groupColor,
                                            fontSize = 14.sp,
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
    }
}

/**
 * Chrome Tab Group Expanded Modal Dialog Overlay (tap a Tab Group folder card to open!)
 */
@Composable
private fun ChromeExpandedGroupOverlay(
    group: TabGroup,
    tabs: List<BrowserTab>,
    activeTabId: String?,
    isMediaPlayingTab: (String) -> Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTabInGroup: () -> Unit,
    onUpdateColor: (Long) -> Unit,
    onRenameClick: () -> Unit,
    onUngroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onRemoveTabFromGroup: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val groupColor = Color(group.colorHex)
    var showColorStrip by remember { mutableStateOf(false) }
    var showGroupMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 16.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            color = theme.surface,
            border = BorderStroke(1.5.dp, groupColor.copy(alpha = 0.7f)),
            shadowElevation = 24.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Colored Chrome Group Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(groupColor.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tappable Color Dot
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(groupColor)
                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .clickable { showColorStrip = !showColorStrip }
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onRenameClick() }
                    ) {
                        Text(
                            text = group.name,
                            color = theme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${tabs.size} tab${if (tabs.size == 1) "" else "s"} • Tap judul/warna untuk edit",
                            color = theme.onSurfaceMuted,
                            fontSize = 11.sp
                        )
                    }

                    IconButton(onClick = onAddTabInGroup, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Add, "Add tab", tint = theme.onSurface)
                    }

                    Box {
                        IconButton(onClick = { showGroupMenu = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.MoreVert, "More", tint = theme.onSurface)
                        }
                        DropdownMenu(expanded = showGroupMenu, onDismissRequest = { showGroupMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Rename group") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = { showGroupMenu = false; onRenameClick() }
                            )
                            DropdownMenuItem(
                                text = { Text("Change color") },
                                leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                                onClick = { showGroupMenu = false; showColorStrip = !showColorStrip }
                            )
                            DropdownMenuItem(
                                text = { Text("Ungroup all tabs") },
                                leadingIcon = { Icon(Icons.Rounded.UnfoldLess, null) },
                                onClick = { showGroupMenu = false; onUngroup() }
                            )
                            DropdownMenuItem(
                                text = { Text("Close group", color = theme.dangerRed) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = theme.dangerRed) },
                                onClick = { showGroupMenu = false; onDeleteGroup() }
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, "Close overlay", tint = theme.onSurface)
                    }
                }

                // Inline Chrome Color Picker Strip
                AnimatedVisibility(visible = showColorStrip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.surfaceElevated)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TabGroup.PaletteColors.forEach { hex ->
                            val picked = hex == group.colorHex
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (picked) Modifier.border(2.5.dp, theme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable {
                                        onUpdateColor(hex)
                                        showColorStrip = false
                                    }
                            )
                        }
                    }
                }

                // Tabs Inside This Group
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tabs, key = { "exp_${it.id}" }) { tab ->
                        ChromeTabCard(
                            tab = tab,
                            isSelected = tab.id == activeTabId,
                            isPlayingMedia = isMediaPlayingTab(tab.id),
                            isBeingDragged = false,
                            isDropTarget = false,
                            isIncognitoStyle = false,
                            onBoundsChanged = {},
                            onSelect = { onSelectTab(tab.id) },
                            onClose = { onCloseTab(tab.id) },
                            onOpenMenu = { onRemoveTabFromGroup(tab.id) },
                            onDragStart = {},
                            onDragMove = {},
                            onDragEnd = {},
                            onDragCancel = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeTabGroupHubListCard(
    group: TabGroup,
    tabs: List<BrowserTab>,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onUngroup: () -> Unit,
    onDelete: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val groupColor = Color(group.colorHex)
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(1.dp, groupColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(56.dp)) {
                ChromeMiniCollageGrid(
                    tabs = tabs,
                    groupColor = groupColor,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(groupColor)
                    )
                    Text(
                        text = group.name,
                        color = theme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${tabs.size} tab${if (tabs.size == 1) "" else "s"}",
                    color = theme.onSurfaceMuted,
                    fontSize = 12.sp
                )
                if (tabs.isNotEmpty()) {
                    Text(
                        text = tabs.take(3).joinToString(" • ") {
                            UrlUtils.formatDisplayHost(it.url).ifBlank { it.title }
                        },
                        color = theme.onSurfaceMuted.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, "Options", tint = theme.onSurfaceMuted)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename & Color") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                        onClick = { showMenu = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Ungroup tabs") },
                        leadingIcon = { Icon(Icons.Rounded.UnfoldLess, null) },
                        onClick = { showMenu = false; onUngroup() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete group", color = theme.dangerRed) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = theme.dangerRed) },
                        onClick = { showMenu = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChromeGroupEditorDialog(
    title: String,
    initialName: String,
    initialColorHex: Long,
    onSave: (name: String, colorHex: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColorHex) { mutableLongStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("e.g. Work, Shopping, Study") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TabGroup.PaletteColors.forEach { hex ->
                        val picked = hex == selectedColor
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (picked) Modifier.border(2.5.dp, theme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            val btnColor = Color(selectedColor)
            val btnFg = com.racikode.browser.ui.theme.contrastColorOn(btnColor)
            Button(
                onClick = { onSave(name.trim().ifBlank { "New Group" }, selectedColor) },
                colors = ButtonDefaults.buttonColors(containerColor = btnColor, contentColor = btnFg)
            ) {
                Text("Simpan", color = btnFg)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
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

/**
 * Barebones Classic Flat Tab List for Speed Mode:
 * Zero thumbnail bitmaps, zero 2-column grid cards, zero animations, zero shadows —
 * instant 1-tap switching & lowest possible RAM usage.
 */
@Composable
private fun SpeedModeTabListOverlay(
    allTabs: List<BrowserTab>,
    activeTabId: String?,
    activeGroup: TabGroup,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: (groupId: String, isPrivate: Boolean) -> Unit,
    onDone: () -> Unit
) {
    val bgColor = Color(0xFF0D0E11)
    val rowBg = Color(0xFF15171D)
    val borderColor = Color(0xFF262A34)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111317))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Tabs (${allTabs.size})",
                color = Color(0xFFF3F4F6),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .background(Color(0xFF1E222B), RoundedCornerShape(4.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                    .clickable {
                        onCreateTab(if (activeGroup.isPrivate) TabGroup.DEFAULT_GROUP_ID else activeGroup.id, false)
                        onDone()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("+ Tab", color = Color(0xFF38BDF8), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .background(Color(0xFF1E222B), RoundedCornerShape(4.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                    .clickable {
                        onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                        onDone()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("+ Private", color = Color(0xFFC4B5FD), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .clickable { onDone() }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color(0xFFD1D5DB), modifier = Modifier.size(20.dp))
            }
        }

        HorizontalDivider(color = borderColor, thickness = 1.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(allTabs, key = { it.id }) { tab ->
                val selected = tab.id == activeTabId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) Color(0xFF1C2330) else rowBg, RoundedCornerShape(4.dp))
                        .border(
                            1.dp,
                            if (selected) Color(0xFF38BDF8) else borderColor,
                            RoundedCornerShape(4.dp)
                        )
                        .clickable {
                            onSelectTab(tab.id)
                            onDone()
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (if (tab.isPrivate) "[Private] " else "") + tab.title.ifBlank { "New Tab" },
                            color = Color(0xFFF3F4F6),
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (tab.isStartPage) "Start Page" else UrlUtils.formatDisplayHost(tab.url),
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clickable { onCloseTab(tab.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup tab",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
