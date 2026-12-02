package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.ToolbarAction
import com.racikode.browser.ui.theme.LocalBrowserTheme

fun toolbarActionIcon(action: ToolbarAction): ImageVector = when (action) {
    ToolbarAction.BACK -> Icons.Rounded.ArrowBackIosNew
    ToolbarAction.FORWARD -> Icons.Rounded.ArrowForwardIos
    ToolbarAction.HOME -> Icons.Rounded.Home
    ToolbarAction.NEW_TAB -> Icons.Rounded.AddBox
    ToolbarAction.TABS -> Icons.Rounded.Tab
    ToolbarAction.PRIVATE_SWITCH -> Icons.Rounded.VisibilityOff
    ToolbarAction.BOOKMARKS -> Icons.Rounded.Bookmarks
    ToolbarAction.DOWNLOADS -> Icons.Rounded.DownloadForOffline
    ToolbarAction.VIDEO_GRABBER -> Icons.Rounded.OndemandVideo
    ToolbarAction.SHIELDS -> Icons.Rounded.VerifiedUser
    ToolbarAction.EYE_CARE -> Icons.Rounded.Bedtime
    ToolbarAction.DARK_MODE -> Icons.Rounded.Contrast
    ToolbarAction.RELOAD -> Icons.Rounded.Refresh
    ToolbarAction.READER -> Icons.Rounded.MenuBook
    ToolbarAction.SETTINGS -> Icons.Rounded.Settings
    ToolbarAction.MORE -> Icons.Rounded.MoreHoriz
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolbarCustomizationSheet(
    activeActions: List<ToolbarAction>,
    onUpdateActions: (List<ToolbarAction>) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableActions = ToolbarAction.entries.filterNot { activeActions.contains(it) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.surface,
        contentColor = theme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Customize Toolbar",
                        color = theme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pilih & atur urutan ikon toolbar (2–6 ikon)",
                        color = theme.onSurfaceMuted,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = { onUpdateActions(ToolbarAction.DefaultActions) }) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset",
                        modifier = Modifier.size(16.dp)
                    )
                    Text(" Reset", fontSize = 12.5.sp)
                }
            }

            // Live Visual Preview of Current Toolbar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(1.dp, theme.primaryAccent.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "LIVE PREVIEW (${activeActions.size}/6)",
                        color = theme.primaryAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(theme.background.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeActions.forEach { action ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = toolbarActionIcon(action),
                                    contentDescription = action.label,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = action.label,
                                    color = theme.onSurfaceMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Quick Presets Row
            val presets = listOf(
                "Default" to ToolbarAction.DefaultActions,
                "Compact" to ToolbarAction.CompactPreset,
                "Power User" to ToolbarAction.PowerUserPreset,
                "Privacy" to ToolbarAction.PrivacyPreset,
                "Classic Safari" to ToolbarAction.ClassicSafariPreset
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { (name, presetList) ->
                    val isCurrent = activeActions == presetList
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onUpdateActions(presetList) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) theme.primaryAccent.copy(alpha = 0.2f) else theme.surfaceElevated,
                        border = BorderStroke(
                            width = if (isCurrent) 1.4.dp else 0.75.dp,
                            color = if (isCurrent) theme.primaryAccent else theme.glassBorder
                        )
                    ) {
                        Text(
                            text = name,
                            color = if (isCurrent) theme.primaryAccent else theme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Active Icons List (Reorder + Remove)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "IKON AKTIF (ATUR URUTAN)",
                    color = theme.primaryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.75.dp, theme.glassBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        activeActions.forEachIndexed { idx, action ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(theme.primaryAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = toolbarActionIcon(action),
                                        contentDescription = null,
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = action.label,
                                        color = theme.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = action.description,
                                        color = theme.onSurfaceMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val next = activeActions.toMutableList()
                                            val item = next.removeAt(idx)
                                            next.add(idx - 1, item)
                                            onUpdateActions(next)
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = if (idx > 0) theme.onSurface else theme.onSurfaceMuted.copy(alpha = 0.3f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < activeActions.lastIndex) {
                                            val next = activeActions.toMutableList()
                                            val item = next.removeAt(idx)
                                            next.add(idx + 1, item)
                                            onUpdateActions(next)
                                        }
                                    },
                                    enabled = idx < activeActions.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = if (idx < activeActions.lastIndex) theme.onSurface else theme.onSurfaceMuted.copy(alpha = 0.3f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (activeActions.size > 2) {
                                            onUpdateActions(activeActions.filterNot { it == action })
                                        }
                                    },
                                    enabled = activeActions.size > 2,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = if (activeActions.size > 2) theme.dangerRed else theme.onSurfaceMuted.copy(alpha = 0.3f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (idx < activeActions.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 56.dp),
                                    color = theme.glassBorder.copy(alpha = 0.45f),
                                    thickness = 0.5.dp
                                )
                            }
                        }
                    }
                }
            }

            // Available Icons to Add
            if (availableActions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (activeActions.size >= 6) "IKON LAINNYA (MAKS 6 AKTIF)" else "TAMBAHKAN IKON",
                        color = theme.onSurfaceMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = theme.surfaceElevated,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            availableActions.forEachIndexed { idx, action ->
                                val canAdd = activeActions.size < 6
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = canAdd) {
                                            onUpdateActions(activeActions + action)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(theme.background.copy(alpha = 0.6f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = toolbarActionIcon(action),
                                            contentDescription = null,
                                            tint = theme.onSurfaceMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = action.label,
                                            color = if (canAdd) theme.onSurface else theme.onSurfaceMuted,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = action.description,
                                            color = theme.onSurfaceMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (canAdd) theme.primaryAccent.copy(alpha = 0.16f)
                                                else theme.glassBorder.copy(alpha = 0.2f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add",
                                            tint = if (canAdd) theme.primaryAccent else theme.onSurfaceMuted.copy(alpha = 0.35f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (idx < availableActions.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 56.dp),
                                        color = theme.glassBorder.copy(alpha = 0.45f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.size(4.dp))
        }
    }
}
