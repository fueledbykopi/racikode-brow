package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.adblock.AdBlockStats
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.data.WebsiteShortcut
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.DownloadItem
import com.racikode.browser.ui.theme.BrowserThemePalette
import com.racikode.browser.ui.theme.LocalBrowserTheme

/**
 * Clean Chrome-style Start Page (ZERO news feed, ZERO tips clutter):
 * - Minimal header + BrowserGuweh wordmark
 * - Large Material 3 Search Pill
 * - Two quick action pills: Bookmarks (100% separated from shortcuts) & Incognito
 * - Dedicated "Pintasan Website" card (default: Gemini AI, YouTube, Google + Add/Edit/Delete)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartPage(
    isPrivate: Boolean,
    activeGroup: TabGroup,
    shortcuts: List<WebsiteShortcut>,
    adBlockStats: AdBlockStats,
    activeDownloads: List<DownloadItem>,
    hasTopAddressBar: Boolean,
    onOpenUrl: (String) -> Unit,
    onSearchTap: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onTogglePrivate: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onUpdateShortcut: (id: Long, title: String, url: String) -> Unit,
    onDeleteShortcut: (id: Long) -> Unit,
    onOpenTabGroups: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<WebsiteShortcut?>(null) }

    if (theme.isSpeedMode) {
        SpeedModeBarebonesStartPage(
            isPrivate = isPrivate,
            shortcuts = shortcuts,
            adBlockStats = adBlockStats,
            hasTopAddressBar = hasTopAddressBar,
            onOpenUrl = onOpenUrl,
            onSearchTap = onSearchTap,
            onOpenBookmarks = onOpenBookmarks,
            onTogglePrivate = onTogglePrivate,
            onAddShortcutTap = { showAddShortcutDialog = true },
            onLongPressShortcut = { editingShortcut = it },
            onOpenShields = onOpenShields,
            modifier = modifier
        )
    } else {
        val scrollState = rememberScrollState()
        val pageBg = if (isPrivate) Color(0xFF121017) else theme.background
        val cardBg = if (isPrivate) Color(0xFF1C1824) else theme.surface
        val pillBg = if (isPrivate) {
            Color(0xFF282038)
        } else if (theme.isDark) {
            theme.primaryAccent.copy(alpha = 0.16f)
        } else {
            theme.primaryAccent.copy(alpha = 0.12f)
        }
        val pillContentColor = if (isPrivate) Color(0xFFE9D5FF) else theme.onBackground

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(pageBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!hasTopAddressBar) Modifier.statusBarsPadding() else Modifier)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 18.dp)
                    .padding(top = if (hasTopAddressBar) 10.dp else 14.dp, bottom = 128.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Minimal Chrome-style top-right action strip (shown cleanly when no top bar covers Home)
                if (!hasTopAddressBar) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onOpenBookmarks() },
                            shape = CircleShape,
                            color = cardBg,
                            border = BorderStroke(0.6.dp, theme.glassBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = "Bookmarks",
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.size(6.dp))
                        IconButton(
                            onClick = onOpenMoreMenu,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Menu",
                                tint = theme.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (hasTopAddressBar) 18.dp else 26.dp))

                // Clean Header: Private banner OR Custom Group badge OR BrowserGuweh Wordmark
                if (isPrivate) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF211B2E),
                        border = BorderStroke(0.8.dp, Color(0x44C084FC)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF36284F)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = Color(0xFFE9D5FF),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode Incognito",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Riwayat & cookie tidak disimpan saat tab ditutup.",
                                    color = Color(0xFFB9AECB),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                } else {
                    if (!activeGroup.isDefault) {
                        Surface(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onOpenTabGroups() },
                            shape = RoundedCornerShape(50),
                            color = Color(activeGroup.colorHex).copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, Color(activeGroup.colorHex).copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(Color(activeGroup.colorHex))
                                )
                                Text(
                                    text = activeGroup.name,
                                    color = theme.onBackground,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = theme.onBackground, fontWeight = FontWeight.Bold)) {
                                append("Browser")
                            }
                            withStyle(SpanStyle(color = theme.primaryAccent, fontWeight = FontWeight.Bold)) {
                                append("Guweh")
                            }
                        },
                        fontSize = 31.sp,
                        letterSpacing = (-0.8).sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Subtle single Shields pill
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenShields() },
                        shape = RoundedCornerShape(50),
                        color = cardBg,
                        border = BorderStroke(0.6.dp, theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = theme.shieldGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${adBlockStats.totalBlockedCount} iklan diblokir",
                                color = theme.onSurfaceMuted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Chrome Material 3 Search Pill
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onSearchTap() },
                    shape = RoundedCornerShape(50),
                    color = pillBg,
                    border = BorderStroke(0.8.dp, theme.primaryAccent.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = if (isPrivate) Color(0xFFD8B4FE) else theme.primaryAccent,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = if (isPrivate) "Cari secara privat atau ketik URL" else "Cari di Google atau ketik URL",
                            color = pillContentColor.copy(alpha = 0.85f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Two Chrome Action Pills: Bookmarks (100% separated!) | Incognito
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenBookmarks() },
                        shape = RoundedCornerShape(50),
                        color = pillBg,
                        border = BorderStroke(0.6.dp, theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = if (isPrivate) Color(0xFFD8B4FE) else theme.primaryAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.size(7.dp))
                            Text(
                                text = "Bookmarks",
                                color = pillContentColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onTogglePrivate() },
                        shape = RoundedCornerShape(50),
                        color = if (isPrivate) Color(0xFF581C87) else pillBg,
                        border = BorderStroke(
                            0.6.dp,
                            if (isPrivate) Color(0x88C084FC) else theme.glassBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = if (isPrivate) Color.White else theme.primaryAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.size(7.dp))
                            Text(
                                text = if (isPrivate) "Mode Normal" else "Incognito",
                                color = if (isPrivate) Color.White else pillContentColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Separated Website Shortcuts Card (Chrome-style rounded 4-col card, NO news & NO tips!)
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = cardBg,
                    border = BorderStroke(0.7.dp, theme.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PINTASAN WEBSITE",
                                color = theme.onSurfaceMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Tahan untuk edit",
                                color = theme.onSurfaceMuted.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }

                        val visibleShortcuts = shortcuts.take(7)
                        val totalCells = visibleShortcuts.size + 1
                        val rows = (totalCells + 3) / 4

                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            for (r in 0 until rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (c in 0 until 4) {
                                        val index = r * 4 + c
                                        if (index < visibleShortcuts.size) {
                                            val item = visibleShortcuts[index]
                                            ChromeShortcutTile(
                                                shortcut = item,
                                                theme = theme,
                                                isPrivate = isPrivate,
                                                onClick = { onOpenUrl(item.url) },
                                                onLongClick = { editingShortcut = item },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else if (index == visibleShortcuts.size) {
                                            ChromeAddShortcutTile(
                                                theme = theme,
                                                isPrivate = isPrivate,
                                                onClick = { showAddShortcutDialog = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Slim Active Download Pill (only shown while an active download is running)
                if (activeDownloads.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    val top = activeDownloads.first()
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenDownloads() },
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(0.7.dp, theme.primaryAccent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = top.fileName,
                                    color = theme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${DownloadChunkPlanner.formatSpeed(top.speedBytesPerSec)} • ${(top.progressFraction * 100).toInt()}%",
                                    color = theme.onSurfaceMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddShortcutDialog) {
        ShortcutEditorDialog(
            initialTitle = "",
            initialUrl = "",
            isEditing = false,
            onDismiss = { showAddShortcutDialog = false },
            onSave = { title, url ->
                onAddShortcut(title, url)
                showAddShortcutDialog = false
            },
            onDelete = null
        )
    }

    editingShortcut?.let { target ->
        ShortcutEditorDialog(
            initialTitle = target.title,
            initialUrl = target.url,
            isEditing = true,
            onDismiss = { editingShortcut = null },
            onSave = { title, url ->
                if (target.id > 0L) onUpdateShortcut(target.id, title, url)
                else onAddShortcut(title, url)
                editingShortcut = null
            },
            onDelete = if (target.id > 0L) {
                {
                    onDeleteShortcut(target.id)
                    editingShortcut = null
                }
            } else null
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChromeShortcutTile(
    shortcut: WebsiteShortcut,
    theme: BrowserThemePalette,
    isPrivate: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val host = UrlUtils.extractDomain(shortcut.url).lowercase()
    val isGemini = host.contains("gemini.google")
    val isYoutube = host.contains("youtube.com") || host.contains("youtu.be")
    val isGoogle = host == "google.com" || host == "www.google.com"

    val iconBg = when {
        isGemini -> Color(0xFF1B2B48)
        isYoutube -> Color(0xFF381619)
        isGoogle -> if (theme.isDark) Color(0xFF252D27) else Color(0xFFEAF0EC)
        isPrivate -> Color(0xFF2A2238)
        else -> theme.surfaceElevated
    }
    val initial = shortcut.title.firstOrNull()?.uppercaseChar()?.toString()
        ?: host.firstOrNull()?.uppercaseChar()?.toString()
        ?: "W"

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            when {
                isGemini -> {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = shortcut.title,
                        tint = Color(0xFF60A5FA),
                        modifier = Modifier.size(24.dp)
                    )
                }
                isYoutube -> {
                    Box(
                        modifier = Modifier
                            .size(width = 30.dp, height = 21.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFEF4444)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = shortcut.title,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                isGoogle -> {
                    Text(
                        text = "G",
                        color = if (theme.isDark) Color.White else Color(0xFF1A73E8),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                else -> {
                    Text(
                        text = initial,
                        color = theme.primaryAccent,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text(
            text = shortcut.title,
            color = if (isPrivate) Color(0xFFE5DEF0) else theme.onSurface,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ChromeAddShortcutTile(
    theme: BrowserThemePalette,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Surface(
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (isPrivate) Color(0xFF282036) else theme.surfaceElevated,
            border = BorderStroke(1.dp, theme.glassBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah Pintasan",
                    tint = theme.primaryAccent,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Text(
            text = "Tambah",
            color = theme.onSurfaceMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun ShortcutEditorDialog(
    initialTitle: String,
    initialUrl: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String) -> Unit,
    onDelete: (() -> Unit)?
) {
    val theme = LocalBrowserTheme.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        title = {
            Text(
                text = if (isEditing) "Edit Pintasan Website" else "Tambah Pintasan Website",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Situs") },
                    placeholder = { Text("Contoh: Gemini AI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL Website") },
                    placeholder = { Text("https://gemini.google.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (url.trim().isNotEmpty()) {
                        onSave(title, url)
                    }
                }
            ) {
                Text("Simpan", color = theme.primaryAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Hapus", color = Color(0xFFEF4444))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = theme.onSurfaceMuted)
                }
            }
        }
    )
}

/**
 * Ultra-lightweight Speed Mode Start Page:
 * Zero gradients, zero shadows, flat surfaces, lowest RAM & instant frame draw.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedModeBarebonesStartPage(
    isPrivate: Boolean,
    shortcuts: List<WebsiteShortcut>,
    adBlockStats: AdBlockStats,
    hasTopAddressBar: Boolean,
    onOpenUrl: (String) -> Unit,
    onSearchTap: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onTogglePrivate: () -> Unit,
    onAddShortcutTap: () -> Unit,
    onLongPressShortcut: (WebsiteShortcut) -> Unit,
    onOpenShields: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()
    val bg = if (isPrivate) Color(0xFF0E0E14) else theme.background

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .then(if (!hasTopAddressBar) Modifier.statusBarsPadding() else Modifier)
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isPrivate) "BrowserGuweh • Incognito" else "BrowserGuweh • Speed",
                color = theme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${adBlockStats.totalBlockedCount} blocked",
                color = theme.shieldGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onOpenShields() }
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clickable { onSearchTap() },
            shape = RoundedCornerShape(8.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, theme.glassBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "Cari di Google atau ketik URL...",
                    color = theme.onSurfaceMuted,
                    fontSize = 13.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clickable { onOpenBookmarks() },
                shape = RoundedCornerShape(6.dp),
                color = theme.surface,
                border = BorderStroke(1.dp, theme.glassBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Bookmarks", color = theme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clickable { onTogglePrivate() },
                shape = RoundedCornerShape(6.dp),
                color = theme.surface,
                border = BorderStroke(1.dp, theme.glassBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isPrivate) "Normal" else "Incognito",
                        color = theme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Text(
            text = "Pintasan Website",
            color = theme.onSurfaceMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )

        val visibleShortcuts = shortcuts.take(8)
        visibleShortcuts.forEach { item ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onOpenUrl(item.url) },
                        onLongClick = { onLongPressShortcut(item) }
                    ),
                shape = RoundedCornerShape(6.dp),
                color = theme.surface,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        color = theme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = UrlUtils.formatDisplayHost(item.url),
                        color = theme.onSurfaceMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAddShortcutTap() },
            shape = RoundedCornerShape(6.dp),
            color = theme.surface,
            border = BorderStroke(0.75.dp, theme.glassBorder)
        ) {
            Box(
                modifier = Modifier.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("+ Tambah Pintasan", color = theme.primaryAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
