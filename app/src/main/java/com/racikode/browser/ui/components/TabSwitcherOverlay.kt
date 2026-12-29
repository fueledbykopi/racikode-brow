package com.racikode.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.BrowserThemePalette
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ChromeSwitcherSegment {
    TABS,
    INCOGNITO,
    GROUPS
}

private sealed class ChromeGridEntry {
    abstract val key: String

    data class GroupCard(
        val group: TabGroup,
        val tabs: List<BrowserTab>
    ) : ChromeGridEntry() {
        override val key: String = "grp_${group.id}"
    }

    data class SingleTabCard(
        val tab: BrowserTab
    ) : ChromeGridEntry() {
        override val key: String = "tab_${tab.id}"
    }
}

/**
 * Complete Google Chrome Android Tab Switcher & Tab Group UX:
 * - 3-Segment Top Switcher Bar: [ Tabs (N) ] | [ Incognito ] | [ Tab Groups ]
 * - 2-Column Chrome Tab Grid with 2x2 Tab Group collage cards, drag-to-group, swipe-to-close + Undo
 * - Floating Chrome Tab Group Dialog with inline color picker, rename, +, Ungroup, and 2-col group tabs
 * - Dedicated Tab Groups list pane
 */
@Composable
fun TabSwitcherOverlay(
    allTabs: List<BrowserTab>,
    tabGroups: List<TabGroup>,
    activeTabId: String,
    activeGroup: TabGroup,
    initialOpenGroupId: String? = null,
    isMediaPlayingTab: (String) -> Boolean = { false },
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
    onRestoreClosedTab: (BrowserTab) -> Unit,
    onDone: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    var segment by remember(activeGroup.isPrivate) {
        mutableStateOf(
            if (activeGroup.isPrivate) ChromeSwitcherSegment.INCOGNITO else ChromeSwitcherSegment.TABS
        )
    }
    var expandedGroupId by remember(initialOpenGroupId) { mutableStateOf(initialOpenGroupId) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<TabGroup?>(null) }
    var actionMenuTab by remember { mutableStateOf<BrowserTab?>(null) }
    var recentlyClosedTab by remember { mutableStateOf<BrowserTab?>(null) }

    // Drag-to-group state (Chrome-style: drag any tab onto another tab or group to merge!)
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var dragFingerOffset by remember { mutableStateOf(Offset.Zero) }
    var dropTargetKey by remember { mutableStateOf<String?>(null) }
    val cardBoundsMap = remember { mutableStateMapOf<String, Rect>() }

    LaunchedEffect(recentlyClosedTab) {
        if (recentlyClosedTab != null) {
            delay(4200L)
            recentlyClosedTab = null
        }
    }

    val normalTabs = remember(allTabs) { allTabs.filter { !it.isPrivate } }
    val privateTabs = remember(allTabs) { allTabs.filter { it.isPrivate } }
    val customGroups = remember(tabGroups) { tabGroups.filter { !it.isPrivate && !it.isDefault } }

    // Build Chrome 2-col grid items: custom Tab Groups (2x2 collage cards) + standalone normal tabs
    val gridEntries = remember(normalTabs, customGroups) {
        val out = ArrayList<ChromeGridEntry>()
        val groupedById = normalTabs.groupBy { it.groupId }
        for (grp in customGroups) {
            val gTabs = groupedById[grp.id].orEmpty()
            if (gTabs.isNotEmpty()) {
                out.add(ChromeGridEntry.GroupCard(grp, gTabs))
            }
        }
        val standalone = groupedById[TabGroup.DEFAULT_GROUP_ID].orEmpty()
            .sortedByDescending { it.isPinned }
        for (tab in standalone) {
            out.add(ChromeGridEntry.SingleTabCard(tab))
        }
        out
    }

    val isIncognitoPane = segment == ChromeSwitcherSegment.INCOGNITO
    val bgColor = if (isIncognitoPane) Color(0xFF121017) else theme.background
    val fgColor = if (isIncognitoPane) Color(0xFFF3EBFF) else theme.onBackground
    val mutedColor = if (isIncognitoPane) Color(0xFFA89BC0) else theme.onSurfaceMuted

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Chrome 3-Segment Top Switcher Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left '+' button (creates new tab or new group based on current segment)
                IconButton(
                    onClick = {
                        when (segment) {
                            ChromeSwitcherSegment.TABS -> {
                                onCreateTab(TabGroup.DEFAULT_GROUP_ID, false)
                                onDone()
                            }
                            ChromeSwitcherSegment.INCOGNITO -> {
                                onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                                onDone()
                            }
                            ChromeSwitcherSegment.GROUPS -> {
                                showNewGroupDialog = true
                            }
                        }
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New Tab",
                        tint = fgColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Center Chrome 3-Segment Pill: [ Tabs ] | [ Incognito ] | [ Tab Groups ]
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isIncognitoPane) Color(0xFF211B2E) else theme.surface,
                    border = BorderStroke(0.75.dp, theme.glassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Segment 1: Normal Tabs Counter
                        val tabsSelected = segment == ChromeSwitcherSegment.TABS
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (tabsSelected) theme.primaryAccent.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .clickable { segment = ChromeSwitcherSegment.TABS }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .border(
                                        width = 1.8.dp,
                                        color = if (tabsSelected) theme.primaryAccent else mutedColor,
                                        shape = RoundedCornerShape(5.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (normalTabs.size > 99) ":D" else normalTabs.size.toString(),
                                    color = if (tabsSelected) theme.primaryAccent else mutedColor,
                                    fontSize = if (normalTabs.size > 9) 9.sp else 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Segment 2: Incognito
                        val incSelected = segment == ChromeSwitcherSegment.INCOGNITO
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (incSelected) Color(0xFF581C87).copy(alpha = 0.55f) else Color.Transparent
                                )
                                .clickable { segment = ChromeSwitcherSegment.INCOGNITO }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Incognito",
                                tint = if (incSelected) Color(0xFFE9D5FF) else mutedColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Segment 3: Tab Groups Pane
                        val grpSelected = segment == ChromeSwitcherSegment.GROUPS
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (grpSelected) theme.primaryAccent.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .clickable { segment = ChromeSwitcherSegment.GROUPS }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = "Tab Groups",
                                tint = if (grpSelected) theme.primaryAccent else mutedColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Right Overflow Menu (⋮)
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Tab Options",
                            tint = fgColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = theme.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tab baru", color = theme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                onCreateTab(
                                    if (isIncognitoPane) TabGroup.PRIVATE_GROUP_ID else TabGroup.DEFAULT_GROUP_ID,
                                    isIncognitoPane
                                )
                                onDone()
                            }
                        )
                        if (!isIncognitoPane) {
                            DropdownMenuItem(
                                text = { Text("Buat grup tab baru", color = theme.onSurface) },
                                onClick = {
                                    showOverflowMenu = false
                                    showNewGroupDialog = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isIncognitoPane) "Tutup semua tab Incognito" else "Tutup semua tab",
                                    color = Color(0xFFEF4444)
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                if (isIncognitoPane) {
                                    onCloseAllInGroup(TabGroup.PRIVATE_GROUP_ID)
                                } else {
                                    customGroups.forEach { onDeleteTabGroup(it.id) }
                                    onCloseAllInGroup(TabGroup.DEFAULT_GROUP_ID)
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Kembali ke halaman", color = theme.onSurfaceMuted) },
                            onClick = {
                                showOverflowMenu = false
                                onDone()
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(theme.glassBorder.copy(alpha = 0.6f))
            )

            // 2. Main Segment Body
            when (segment) {
                ChromeSwitcherSegment.TABS -> {
                    if (gridEntries.isEmpty()) {
                        EmptySwitcherPlaceholder(
                            title = "Belum ada tab terbuka",
                            subtitle = "Ketuk + untuk membuka tab baru",
                            buttonLabel = "+ Tab Baru",
                            accent = theme.primaryAccent,
                            fgColor = fgColor,
                            mutedColor = mutedColor,
                            onAction = {
                                onCreateTab(TabGroup.DEFAULT_GROUP_ID, false)
                                onDone()
                            }
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 92.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(items = gridEntries, key = { it.key }) { entry ->
                                when (entry) {
                                    is ChromeGridEntry.GroupCard -> {
                                        val isDropTarget = dropTargetKey == entry.key && draggingTabId != null
                                        val containsActive = entry.tabs.any { it.id == activeTabId }
                                        ChromeGroupCollageCard(
                                            group = entry.group,
                                            tabs = entry.tabs,
                                            isActiveGroup = containsActive,
                                            isDropTarget = isDropTarget,
                                            theme = theme,
                                            onPositioned = { rect -> cardBoundsMap[entry.key] = rect },
                                            onClick = { expandedGroupId = entry.group.id },
                                            onRename = { renamingGroup = entry.group },
                                            onUngroup = { onUngroupTabGroup(entry.group.id) },
                                            onCloseGroup = { onDeleteTabGroup(entry.group.id) }
                                        )
                                    }

                                    is ChromeGridEntry.SingleTabCard -> {
                                        val tab = entry.tab
                                        val isDragging = draggingTabId == tab.id
                                        val isDropTarget = dropTargetKey == entry.key && draggingTabId != null && draggingTabId != tab.id
                                        ChromeSingleTabCard(
                                            tab = tab,
                                            isActive = tab.id == activeTabId,
                                            isMediaPlaying = isMediaPlayingTab(tab.id),
                                            isDragging = isDragging,
                                            dragOffset = if (isDragging) dragFingerOffset else Offset.Zero,
                                            isDropTarget = isDropTarget,
                                            isIncognito = false,
                                            theme = theme,
                                            onPositioned = { rect -> cardBoundsMap[entry.key] = rect },
                                            onClick = {
                                                onSelectTab(tab.id)
                                                onDone()
                                            },
                                            onClose = {
                                                recentlyClosedTab = tab
                                                onCloseTab(tab.id)
                                            },
                                            onOpenTabMenu = { actionMenuTab = tab },
                                            onDragStart = {
                                                draggingTabId = tab.id
                                                dragFingerOffset = Offset.Zero
                                                dropTargetKey = null
                                            },
                                            onDragDelta = { delta ->
                                                dragFingerOffset += delta
                                                val selfRect = cardBoundsMap[entry.key]
                                                if (selfRect != null) {
                                                    val probe = Offset(
                                                        selfRect.center.x + dragFingerOffset.x,
                                                        selfRect.center.y + dragFingerOffset.y
                                                    )
                                                    val hit = cardBoundsMap.entries.firstOrNull { (k, r) ->
                                                        k != entry.key && r.contains(probe)
                                                    }?.key
                                                    dropTargetKey = hit
                                                }
                                            },
                                            onDragEnd = {
                                                val srcId = draggingTabId
                                                val targetK = dropTargetKey
                                                draggingTabId = null
                                                dragFingerOffset = Offset.Zero
                                                dropTargetKey = null
                                                if (srcId != null && targetK != null) {
                                                    if (targetK.startsWith("grp_")) {
                                                        val targetGrpId = targetK.removePrefix("grp_")
                                                        onMoveTabToGroup(srcId, targetGrpId)
                                                        expandedGroupId = targetGrpId
                                                    } else if (targetK.startsWith("tab_")) {
                                                        val dstTabId = targetK.removePrefix("tab_")
                                                        val created = onMergeTabsIntoGroup(srcId, dstTabId)
                                                        if (created != null) {
                                                            expandedGroupId = created.id
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ChromeSwitcherSegment.INCOGNITO -> {
                    if (privateTabs.isEmpty()) {
                        EmptySwitcherPlaceholder(
                            title = "Mode Incognito",
                            subtitle = "Riwayat, cookie, dan cache tidak disimpan setelah tab ditutup.",
                            buttonLabel = "+ Tab Incognito Baru",
                            accent = Color(0xFFA855F7),
                            fgColor = fgColor,
                            mutedColor = mutedColor,
                            onAction = {
                                onCreateTab(TabGroup.PRIVATE_GROUP_ID, true)
                                onDone()
                            }
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 92.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(items = privateTabs, key = { it.id }) { tab ->
                                ChromeSingleTabCard(
                                    tab = tab,
                                    isActive = tab.id == activeTabId,
                                    isMediaPlaying = isMediaPlayingTab(tab.id),
                                    isDragging = false,
                                    dragOffset = Offset.Zero,
                                    isDropTarget = false,
                                    isIncognito = true,
                                    theme = theme,
                                    onPositioned = {},
                                    onClick = {
                                        onSelectTab(tab.id)
                                        onDone()
                                    },
                                    onClose = { onCloseTab(tab.id) },
                                    onOpenTabMenu = { actionMenuTab = tab },
                                    onDragStart = {},
                                    onDragDelta = {},
                                    onDragEnd = {}
                                )
                            }
                        }
                    }
                }

                ChromeSwitcherSegment.GROUPS -> {
                    if (customGroups.isEmpty()) {
                        EmptySwitcherPlaceholder(
                            title = "Belum ada Tab Group",
                            subtitle = "Seret satu tab ke atas tab lain, atau tahan link lalu pilih 'Open in new tab in group'.",
                            buttonLabel = "+ Buat Tab Group",
                            accent = theme.primaryAccent,
                            fgColor = fgColor,
                            mutedColor = mutedColor,
                            onAction = { showNewGroupDialog = true }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(items = customGroups, key = { it.id }) { grp ->
                                val gTabs = normalTabs.filter { it.groupId == grp.id }
                                ChromeSavedGroupRow(
                                    group = grp,
                                    tabs = gTabs,
                                    theme = theme,
                                    onOpen = {
                                        if (gTabs.isNotEmpty()) {
                                            expandedGroupId = grp.id
                                        } else {
                                            onSwitchGroup(grp.id)
                                            onDone()
                                        }
                                    },
                                    onRename = { renamingGroup = grp },
                                    onUngroup = { onUngroupTabGroup(grp.id) },
                                    onDelete = { onDeleteTabGroup(grp.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Drag hint banner when dragging a tab card to group
        AnimatedVisibility(
            visible = draggingTabId != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = theme.primaryAccent,
                shadowElevation = 6.dp
            ) {
                Text(
                    text = if (dropTargetKey != null) "Lepas untuk gabungkan ke Tab Group" else "Seret ke tab lain untuk buat Tab Group",
                    color = theme.onPrimaryAccent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }

        // Undo Closed Tab Snackbar
        AnimatedVisibility(
            visible = recentlyClosedTab != null && draggingTabId == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            recentlyClosedTab?.let { closed ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.75.dp, theme.glassBorder),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tab \"${closed.title}\" ditutup",
                            color = theme.onSurface,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onRestoreClosedTab(closed)
                                recentlyClosedTab = null
                            }
                        ) {
                            Text("URUNGKAN", color = theme.primaryAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // Chrome Expanded Tab Group Dialog (opens from 2x2 Group Card, Groups Pane, OR Bottom Strip '^'!)
    expandedGroupId?.let { gid ->
        val groupObj = tabGroups.firstOrNull { it.id == gid }
        val groupTabs = normalTabs.filter { it.groupId == gid }
        if (groupObj != null) {
            ChromeExpandedTabGroupDialog(
                group = groupObj,
                tabs = groupTabs,
                activeTabId = activeTabId,
                isMediaPlayingTab = isMediaPlayingTab,
                theme = theme,
                onSelectTab = { tid ->
                    expandedGroupId = null
                    onSelectTab(tid)
                    onDone()
                },
                onCloseTab = { tid ->
                    onCloseTab(tid)
                    if (groupTabs.size <= 1) expandedGroupId = null
                },
                onAddTabInGroup = {
                    expandedGroupId = null
                    onCreateTab(groupObj.id, false)
                    onDone()
                },
                onRenameGroup = { renamingGroup = groupObj },
                onChangeColor = { colorHex -> onUpdateTabGroupColor(groupObj.id, colorHex) },
                onUngroup = {
                    expandedGroupId = null
                    onUngroupTabGroup(groupObj.id)
                },
                onDeleteGroup = {
                    expandedGroupId = null
                    onDeleteTabGroup(groupObj.id)
                },
                onDismiss = {
                    expandedGroupId = null
                    if (initialOpenGroupId != null) onDone()
                }
            )
        } else {
            expandedGroupId = null
        }
    }

    // New Tab Group Dialog
    if (showNewGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        var selectedColor by remember { mutableStateOf(TabGroup.PaletteColors.first()) }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            containerColor = theme.surface,
            titleContentColor = theme.onSurface,
            textContentColor = theme.onSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Buat Tab Group Baru", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Nama Grup") },
                        placeholder = { Text("Contoh: Riset, Nonton, Kerja") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TabGroup.PaletteColors.take(6).forEach { hex ->
                            val selected = selectedColor == hex
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedColor = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val finalName = groupName.trim().ifBlank { "Grup ${customGroups.size + 1}" }
                        onCreateTabGroup(finalName, selectedColor)
                        showNewGroupDialog = false
                        onDone()
                    }
                ) {
                    Text("Buat", color = theme.primaryAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) {
                    Text("Batal", color = theme.onSurfaceMuted)
                }
            }
        )
    }

    // Rename Group Dialog
    renamingGroup?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
            containerColor = theme.surface,
            titleContentColor = theme.onSurface,
            textContentColor = theme.onSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Ubah Nama Tab Group", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Nama Grup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (text.trim().isNotEmpty()) {
                            onRenameTabGroup(target.id, text.trim())
                        }
                        renamingGroup = null
                    }
                ) {
                    Text("Simpan", color = theme.primaryAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingGroup = null }) {
                    Text("Batal", color = theme.onSurfaceMuted)
                }
            }
        )
    }

    // Single Tab Quick Action Menu Dialog
    actionMenuTab?.let { target ->
        Dialog(onDismissRequest = { actionMenuTab = null }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = theme.surface,
                border = BorderStroke(0.8.dp, theme.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = target.title.ifBlank { "Tab" },
                        color = theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(0.7.dp).background(theme.glassBorder))
                    if (!target.isPrivate) {
                        TabActionDialogRow(if (target.isPinned) "Lepas sematan tab" else "Sematkan tab") {
                            onTogglePinTab(target.id)
                            actionMenuTab = null
                        }
                        TabActionDialogRow("Pindahkan ke Tab Group...") {
                            onRequestMoveTab(target)
                            actionMenuTab = null
                        }
                    }
                    TabActionDialogRow("Duplikat tab") {
                        onDuplicateTab(target.id)
                        actionMenuTab = null
                    }
                    TabActionDialogRow("Tutup tab lainnya") {
                        onCloseOtherTabs(target.id)
                        actionMenuTab = null
                    }
                    TabActionDialogRow("Tutup tab ini", danger = true) {
                        recentlyClosedTab = target
                        onCloseTab(target.id)
                        actionMenuTab = null
                    }
                }
            }
        }
    }
}

@Composable
private fun TabActionDialogRow(
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (danger) Color(0xFFEF4444) else theme.onSurface,
            fontSize = 14.5.sp
        )
    }
}

/**
 * Chrome's signature 2×2 Tab Group Collage Card in the 2-column Tab Grid.
 */
@Composable
private fun ChromeGroupCollageCard(
    group: TabGroup,
    tabs: List<BrowserTab>,
    isActiveGroup: Boolean,
    isDropTarget: Boolean,
    theme: BrowserThemePalette,
    onPositioned: (Rect) -> Unit,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onUngroup: () -> Unit,
    onCloseGroup: () -> Unit
) {
    val groupColor = Color(group.colorHex)
    var showMenu by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isDropTarget) 1.04f else 1f,
        animationSpec = spring(stiffness = 400f),
        label = "grp_drop_scale"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .scale(scale)
            .onGloballyPositioned { onPositioned(it.boundsInRoot()) }
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = theme.surface,
        border = BorderStroke(
            width = if (isDropTarget || isActiveGroup) 2.dp else 0.85.dp,
            color = if (isDropTarget || isActiveGroup) groupColor else theme.glassBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Group Header: color dot + title + overflow menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Group menu",
                        tint = theme.onSurfaceMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { showMenu = true }
                    )
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = theme.surfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Ganti nama grup", color = theme.onSurface) },
                            onClick = { showMenu = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text("Ungroup", color = theme.onSurface) },
                            onClick = { showMenu = false; onUngroup() }
                        )
                        DropdownMenuItem(
                            text = { Text("Tutup grup", color = Color(0xFFEF4444)) },
                            onClick = { showMenu = false; onCloseGroup() }
                        )
                    }
                }
            }

            // 2×2 Mini-Preview Collage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (row in 0..1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0..1) {
                            val idx = row * 2 + col
                            val showOverflow = idx == 3 && tabs.size > 4
                            val miniTab = tabs.getOrNull(idx)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.background)
                                    .border(0.6.dp, theme.glassBorder, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    showOverflow -> {
                                        Text(
                                            text = "+${tabs.size - 3}",
                                            color = groupColor,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    miniTab != null -> {
                                        val thumb = miniTab.thumbnail
                                        val fav = miniTab.favicon
                                        if (thumb != null && !thumb.isRecycled) {
                                            Image(
                                                bitmap = thumb.asImageBitmap(),
                                                contentDescription = miniTab.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else if (fav != null && !fav.isRecycled) {
                                            Image(
                                                bitmap = fav.asImageBitmap(),
                                                contentDescription = miniTab.title,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Text(
                                                text = if (miniTab.isStartPage) "⌂" else {
                                                    UrlUtils.formatDisplayHost(miniTab.url)
                                                        .firstOrNull()?.uppercaseChar()?.toString() ?: "W"
                                                },
                                                color = theme.onSurfaceMuted,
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
}

/**
 * Chrome-style Single Tab Card:
 * - Rounded 20dp container with favicon + title + close button
 * - Swipe left/right to close
 * - Long-press drag onto another tab/group to create/join a Tab Group
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChromeSingleTabCard(
    tab: BrowserTab,
    isActive: Boolean,
    isMediaPlaying: Boolean,
    isDragging: Boolean,
    dragOffset: Offset,
    isDropTarget: Boolean,
    isIncognito: Boolean,
    theme: BrowserThemePalette,
    onPositioned: (Rect) -> Unit,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onOpenTabMenu: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    var swipeOffsetX by remember(tab.id) { mutableFloatStateOf(0f) }
    val animSwipeX by animateFloatAsState(
        targetValue = swipeOffsetX,
        animationSpec = spring(stiffness = 450f),
        label = "tab_swipe_x"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.05f
            isDropTarget -> 1.04f
            else -> 1f
        },
        animationSpec = spring(stiffness = 400f),
        label = "tab_card_scale"
    )

    val swipeAlpha = (1f - (abs(animSwipeX) / 260f)).coerceIn(0.25f, 1f)
    val cardBg = if (isIncognito) Color(0xFF1F1A2B) else theme.surface
    val previewBg = if (isIncognito) Color(0xFF14111C) else theme.background
    val fg = if (isIncognito) Color(0xFFF3EBFF) else theme.onSurface
    val muted = if (isIncognito) Color(0xFFA89BC0) else theme.onSurfaceMuted
    val borderColor = when {
        isDropTarget -> theme.primaryAccent
        isActive -> if (isIncognito) Color(0xFFC084FC) else theme.primaryAccent
        else -> theme.glassBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .zIndex(if (isDragging) 10f else 0f)
            .offset {
                if (isDragging) IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt())
                else IntOffset(animSwipeX.roundToInt(), 0)
            }
            .scale(scale)
            .alpha(if (isDragging) 0.92f else swipeAlpha)
            .onGloballyPositioned { onPositioned(it.boundsInRoot()) }
            .pointerInput(tab.id, isIncognito) {
                if (isIncognito) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDrag = { change, amount ->
                        change.consume()
                        onDragDelta(amount)
                    },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() }
                )
            }
            .pointerInput(tab.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        swipeOffsetX += dragAmount
                    },
                    onDragEnd = {
                        if (abs(swipeOffsetX) > 165f) {
                            onClose()
                        } else {
                            swipeOffsetX = 0f
                        }
                    },
                    onDragCancel = { swipeOffsetX = 0f }
                )
            }
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { if (isIncognito) onOpenTabMenu() }
            ),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isActive || isDropTarget) 2.dp else 0.85.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Card Header: favicon + title + pin/audio + close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val fav = tab.favicon
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(theme.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        fav != null && !fav.isRecycled -> {
                            Image(
                                bitmap = fav.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        tab.isStartPage -> {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        else -> {
                            Text(
                                text = UrlUtils.formatDisplayHost(tab.url)
                                    .firstOrNull()?.uppercaseChar()?.toString() ?: "W",
                                color = fg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = if (tab.isStartPage) (if (isIncognito) "Incognito" else "Tab Baru") else tab.title.ifBlank { UrlUtils.formatDisplayHost(tab.url) },
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (tab.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = theme.primaryAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (isMediaPlaying) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Playing Audio",
                        tint = theme.shieldGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Tab",
                        tint = muted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Tab Preview Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(previewBg)
                    .border(0.6.dp, theme.glassBorder, RoundedCornerShape(13.dp))
            ) {
                val thumb = tab.thumbnail
                if (thumb != null && !thumb.isRecycled && !tab.isStartPage) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = tab.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (tab.isStartPage) "BrowserGuweh" else UrlUtils.formatDisplayHost(tab.url).ifBlank { "Web" },
                            color = fg.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        if (!tab.isStartPage && tab.url.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tab.url.removePrefix("https://").removePrefix("http://"),
                                color = muted.copy(alpha = 0.75f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Quick 3-dot menu button at bottom-right of preview
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { onOpenTabMenu() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Tab Menu",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * Chrome Tab Group Expanded Floating Dialog:
 * Shows group color dot, editable title, inline color picker dots, +, Ungroup, Close Group, and 2-col grid of tabs inside the group.
 */
@Composable
private fun ChromeExpandedTabGroupDialog(
    group: TabGroup,
    tabs: List<BrowserTab>,
    activeTabId: String,
    isMediaPlayingTab: (String) -> Boolean,
    theme: BrowserThemePalette,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTabInGroup: () -> Unit,
    onRenameGroup: () -> Unit,
    onChangeColor: (Long) -> Unit,
    onUngroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val groupColor = Color(group.colorHex)
    var showGroupMenu by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 48.dp),
            shape = RoundedCornerShape(28.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, groupColor.copy(alpha = 0.5f)),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: Color Dot + Title (tap to rename) + '+' + '⋮' + '×'
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(groupColor)
                    )
                    Text(
                        text = group.name,
                        color = theme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onRenameGroup() }
                    )
                    IconButton(onClick = onAddTabInGroup, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add tab", tint = theme.onSurface)
                    }
                    Box {
                        IconButton(onClick = { showGroupMenu = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Group options", tint = theme.onSurface)
                        }
                        DropdownMenu(
                            expanded = showGroupMenu,
                            onDismissRequest = { showGroupMenu = false },
                            containerColor = theme.surfaceElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("Ganti nama grup", color = theme.onSurface) },
                                onClick = { showGroupMenu = false; onRenameGroup() }
                            )
                            DropdownMenuItem(
                                text = { Text("Ungroup semua tab", color = theme.onSurface) },
                                onClick = { showGroupMenu = false; onUngroup() }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus grup & tab", color = Color(0xFFEF4444)) },
                                onClick = { showGroupMenu = false; onDeleteGroup() }
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = theme.onSurfaceMuted)
                    }
                }

                // Inline Chrome Color Picker Row + Ungroup shortcut
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TabGroup.PaletteColors.take(6).forEach { hex ->
                            val selected = group.colorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (selected) Modifier.border(2.2.dp, Color.White, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onChangeColor(hex) }
                            )
                        }
                    }
                    Text(
                        text = "Ungroup",
                        color = theme.primaryAccent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onUngroup() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.7.dp)
                        .background(theme.glassBorder)
                )

                // 2-Column Tabs inside this group
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (tabs.size <= 2) 236.dp else 430.dp)
                ) {
                    items(items = tabs, key = { it.id }) { tab ->
                        ChromeSingleTabCard(
                            tab = tab,
                            isActive = tab.id == activeTabId,
                            isMediaPlaying = isMediaPlayingTab(tab.id),
                            isDragging = false,
                            dragOffset = Offset.Zero,
                            isDropTarget = false,
                            isIncognito = false,
                            theme = theme,
                            onPositioned = {},
                            onClick = { onSelectTab(tab.id) },
                            onClose = { onCloseTab(tab.id) },
                            onOpenTabMenu = { onSelectTab(tab.id) },
                            onDragStart = {},
                            onDragDelta = {},
                            onDragEnd = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeSavedGroupRow(
    group: TabGroup,
    tabs: List<BrowserTab>,
    theme: BrowserThemePalette,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onUngroup: () -> Unit,
    onDelete: () -> Unit
) {
    val groupColor = Color(group.colorHex)
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpen() },
        shape = RoundedCornerShape(20.dp),
        color = theme.surface,
        border = BorderStroke(0.75.dp, theme.glassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2×2 Mini Favicon Collage
            Column(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.background)
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (r in 0..1) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (c in 0..1) {
                            val t = tabs.getOrNull(r * 2 + c)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (t != null) theme.surfaceElevated else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                if (t != null) {
                                    Text(
                                        text = if (t.isStartPage) "⌂" else {
                                            UrlUtils.formatDisplayHost(t.url).firstOrNull()?.uppercaseChar()?.toString() ?: "W"
                                        },
                                        color = theme.onSurface,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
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
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${tabs.size} tab • Ketuk untuk buka",
                    color = theme.onSurfaceMuted,
                    fontSize = 12.sp
                )
            }

            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = theme.onSurfaceMuted)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = theme.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Ganti nama", color = theme.onSurface) },
                        onClick = { showMenu = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Ungroup", color = theme.onSurface) },
                        onClick = { showMenu = false; onUngroup() }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus grup", color = Color(0xFFEF4444)) },
                        onClick = { showMenu = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySwitcherPlaceholder(
    title: String,
    subtitle: String,
    buttonLabel: String,
    accent: Color,
    fgColor: Color,
    mutedColor: Color,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            color = fgColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = mutedColor,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onAction() },
            shape = RoundedCornerShape(50),
            color = accent
        ) {
            Text(
                text = buttonLabel,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}
