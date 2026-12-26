package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.ui.theme.LocalBrowserTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabGroupsSheet(
    tabGroups: List<TabGroup>,
    activeGroupId: String,
    allTabs: List<BrowserTab>,
    onSelectGroup: (String) -> Unit,
    onCreateGroup: (name: String, colorHex: Long, moveCurrentTabs: Boolean) -> Unit,
    onRenameGroup: (groupId: String, newName: String) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showCreateDialog by remember { mutableStateOf(false) }
    var createMovingCurrentTabs by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<TabGroup?>(null) }

    val privateGroup = tabGroups.firstOrNull { it.isPrivate } ?: TabGroup.PrivateGroup
    val defaultGroup = tabGroups.firstOrNull { it.isDefault } ?: TabGroup.DefaultGroup
    val customGroups = tabGroups.filter { !it.isPrivate && !it.isDefault }
    val currentGroupTabCount = allTabs.count { it.groupId == activeGroupId }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Tab Groups",
                color = theme.onSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )

            // Built-in Safari Groups: Private & Default Tabs
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.6.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TabGroupRow(
                        title = "Private",
                        count = allTabs.count { it.groupId == privateGroup.id },
                        selected = activeGroupId == privateGroup.id,
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = theme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        onClick = {
                            onSelectGroup(privateGroup.id)
                            onDismiss()
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 48.dp),
                        color = theme.glassBorder.copy(alpha = 0.5f),
                        thickness = 0.5.dp
                    )
                    val defaultCount = allTabs.count { it.groupId == defaultGroup.id }
                    TabGroupRow(
                        title = if (defaultCount == 1) "1 Tab" else "$defaultCount Tabs",
                        count = defaultCount,
                        selected = activeGroupId == defaultGroup.id,
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        onClick = {
                            onSelectGroup(defaultGroup.id)
                            onDismiss()
                        }
                    )
                }
            }

            // User Custom Tab Groups
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MY TAB GROUPS",
                    color = theme.onSurfaceMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(start = 6.dp)
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.6.dp, theme.glassBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (customGroups.isEmpty()) {
                            Text(
                                text = "Organize tabs by project, research, or topic — just like Safari iOS.",
                                color = theme.onSurfaceMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            customGroups.forEachIndexed { idx, grp ->
                                TabGroupRow(
                                    title = grp.name,
                                    count = allTabs.count { it.groupId == grp.id },
                                    selected = activeGroupId == grp.id,
                                    leading = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color(grp.colorHex))
                                        )
                                    },
                                    trailingActions = {
                                        IconButton(
                                            onClick = { renamingGroup = grp },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Rename",
                                                tint = theme.onSurfaceMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteGroup(grp.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete",
                                                tint = theme.dangerRed,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectGroup(grp.id)
                                        onDismiss()
                                    }
                                )
                                if (idx < customGroups.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 48.dp),
                                        color = theme.glassBorder.copy(alpha = 0.5f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Safari Create Tab Group Actions
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.6.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                createMovingCurrentTabs = false
                                showCreateDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "New Empty Tab Group",
                            color = theme.primaryAccent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (activeGroupId != TabGroup.PRIVATE_GROUP_ID && currentGroupTabCount > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp),
                            color = theme.glassBorder.copy(alpha = 0.5f),
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    createMovingCurrentTabs = true
                                    showCreateDialog = true
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "New Tab Group from $currentGroupTabCount Tab${if (currentGroupTabCount == 1) "" else "s"}",
                                color = theme.primaryAccent,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTabGroupDialog(
            title = if (createMovingCurrentTabs) "New Tab Group from Tabs" else "New Tab Group",
            onConfirm = { name, colorHex ->
                onCreateGroup(name, colorHex, createMovingCurrentTabs)
                showCreateDialog = false
                onDismiss()
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    renamingGroup?.let { target ->
        RenameTabGroupDialog(
            initialName = target.name,
            onConfirm = { newName ->
                onRenameGroup(target.id, newName)
                renamingGroup = null
            },
            onDismiss = { renamingGroup = null }
        )
    }
}

@Composable
private fun TabGroupRow(
    title: String,
    count: Int,
    selected: Boolean,
    leading: @Composable () -> Unit,
    trailingActions: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            leading()
        }
        Text(
            text = title,
            color = if (selected) theme.primaryAccent else theme.onSurface,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(),
            color = theme.onSurfaceMuted,
            fontSize = 14.sp
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Active",
                tint = theme.primaryAccent,
                modifier = Modifier.size(18.dp)
            )
        }
        trailingActions?.invoke()
    }
}

@Composable
private fun CreateTabGroupDialog(
    title: String,
    onConfirm: (name: String, colorHex: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(TabGroup.PaletteColors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("e.g. Work, Shopping, Coding") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TabGroup.PaletteColors.forEach { hex ->
                        val isPicked = hex == selectedColor
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (isPicked) Modifier.border(2.5.dp, theme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim().ifBlank { "New Group" }, selectedColor) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.primaryAccent,
                    contentColor = theme.onPrimaryAccent
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun RenameTabGroupDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Rename Tab Group", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun MoveTabToGroupDialog(
    tab: BrowserTab,
    tabGroups: List<TabGroup>,
    onMoveToGroup: (targetGroupId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val targets = tabGroups.filter { it.id != tab.groupId }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Move to Tab Group", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                targets.forEach { grp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onMoveToGroup(grp.id)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(
                                    if (grp.isPrivate) theme.onSurfaceMuted
                                    else Color(grp.colorHex)
                                )
                        )
                        Text(
                            text = if (grp.isDefault) "Start / All Tabs" else grp.name,
                            color = theme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
