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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.data.BookmarkItem
import com.racikode.browser.data.HistoryItem
import com.racikode.browser.ui.theme.LocalBrowserTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySheet(
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    currentPageTitle: String = "",
    currentPageUrl: String = "",
    isCurrentPageBookmarked: Boolean = false,
    onBookmarkCurrentPage: () -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onImportHistory: () -> Unit = {},
    onExportHistoryJson: () -> Unit = {},
    onExportHistoryCsv: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Bookmarks, 1 = History
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val filteredBookmarks = remember(bookmarks, query) {
        if (query.isBlank()) bookmarks
        else bookmarks.filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }

    val filteredHistory = remember(history, query) {
        if (query.isBlank()) history
        else history.filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.surface,
        contentColor = theme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar: Clean Segmented Tabs + Search Icon / Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.75.dp, theme.glassBorder)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        LibraryTabChip(
                            label = "Bookmarks",
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 }
                        )
                        LibraryTabChip(
                            label = "History",
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedTab == 1 && history.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Hapus", color = theme.dangerRed, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) query = ""
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = theme.onSurfaceMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Optional Clean Search Bar (only shown when user taps Search icon)
            if (showSearch) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            if (selectedTab == 0) "Cari bookmark..." else "Cari riwayat...",
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Prominent Clean "Bookmark Current Website" Button (on Bookmarks tab when viewing a website)
            if (selectedTab == 0 && currentPageUrl.startsWith("http", ignoreCase = true)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isCurrentPageBookmarked) {
                        theme.shieldGreen.copy(alpha = 0.13f)
                    } else {
                        theme.primaryAccent.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        0.85.dp,
                        if (isCurrentPageBookmarked) theme.shieldGreen.copy(alpha = 0.4f)
                        else theme.primaryAccent.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentPageTitle.ifBlank { UrlUtils.formatDisplayHost(currentPageUrl) },
                                color = theme.onSurface,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = UrlUtils.formatDisplayHost(currentPageUrl),
                                color = theme.onSurfaceMuted,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val bookmarkBtnBg = if (isCurrentPageBookmarked) theme.shieldGreen else theme.primaryAccent
                        val bookmarkBtnFg = if (isCurrentPageBookmarked) theme.onShieldGreen else theme.onPrimaryAccent
                        Button(
                            onClick = onBookmarkCurrentPage,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = bookmarkBtnBg,
                                contentColor = bookmarkBtnFg
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrentPageBookmarked) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = bookmarkBtnFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isCurrentPageBookmarked) "Tersimpan" else "Bookmark",
                                color = bookmarkBtnFg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Clean History Import / Export Bar (Chrome, Brave, Firefox, CSV, HTML, JSON)
            if (selectedTab == 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onImportHistory() },
                        shape = RoundedCornerShape(12.dp),
                        color = theme.primaryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, theme.primaryAccent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Import",
                                color = theme.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onExportHistoryJson() },
                        shape = RoundedCornerShape(12.dp),
                        color = theme.surfaceElevated,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = theme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "JSON",
                                color = theme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onExportHistoryCsv() },
                        shape = RoundedCornerShape(12.dp),
                        color = theme.surfaceElevated,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = theme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "CSV",
                                color = theme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Clean Inset Grouped List
            val isEmpty = if (selectedTab == 0) filteredBookmarks.isEmpty() else filteredHistory.isEmpty()
            if (isEmpty) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedTab == 0) "Belum ada bookmark tersimpan" else "Riwayat penjelajahan kosong",
                        color = theme.onSurfaceMuted,
                        fontSize = 13.5.sp
                    )
                }
            } else {
                Surface(
                    modifier = Modifier.weight(1f, fill = false),
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.6.dp, theme.glassBorder)
                ) {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        if (selectedTab == 0) {
                            itemsIndexed(filteredBookmarks, key = { _, bm -> "bm_${bm.id}" }) { idx, bm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onOpenUrl(bm.url)
                                            onDismiss()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(theme.primaryAccent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (bm.isFavorite) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = theme.primaryAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                text = UrlUtils.monogramForTitle(bm.title, bm.url),
                                                color = theme.primaryAccent,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bm.title,
                                            color = theme.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = UrlUtils.formatDisplayHost(bm.url),
                                            color = theme.onSurfaceMuted,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onDeleteBookmark(bm.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = theme.onSurfaceMuted.copy(alpha = 0.75f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                if (idx < filteredBookmarks.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 60.dp),
                                        color = theme.glassBorder.copy(alpha = 0.45f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(filteredHistory, key = { _, item -> "hist_${item.id}" }) { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onOpenUrl(item.url)
                                            onDismiss()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = theme.onSurfaceMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = theme.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = UrlUtils.formatDisplayHost(item.url),
                                            color = theme.onSurfaceMuted,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onDeleteHistoryItem(item.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = theme.onSurfaceMuted.copy(alpha = 0.75f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                if (idx < filteredHistory.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 44.dp),
                                        color = theme.glassBorder.copy(alpha = 0.45f),
                                        thickness = 0.5.dp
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

@Composable
private fun LibraryTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(11.dp),
        color = if (selected) theme.primaryAccent.copy(alpha = 0.22f) else Color.Transparent
    ) {
        Text(
            text = label,
            color = if (selected) theme.primaryAccent else theme.onSurfaceMuted,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}
