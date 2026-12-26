package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.download.DownloadCategory
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.DownloadItem
import com.racikode.browser.download.DownloadStatus
import com.racikode.browser.download.PendingDownloadRequest
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadManagerSheet(
    downloads: List<DownloadItem>,
    defaultThreads: Int,
    onAddUrlDownload: (url: String, customName: String?, threads: Int) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onClearCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by remember { mutableStateOf(DownloadCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(downloads, category, searchQuery) {
        downloads.filter { item ->
            val matchesCat = when (category) {
                DownloadCategory.ALL -> true
                DownloadCategory.ACTIVE -> item.isActive || item.status == DownloadStatus.PAUSED
                DownloadCategory.COMPLETED -> item.status == DownloadStatus.COMPLETED
                DownloadCategory.FAILED -> item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED
            }
            val matchesSearch = searchQuery.isBlank() ||
                item.fileName.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesSearch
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
                .heightIn(min = 380.dp, max = 660.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Download Manager",
                        color = theme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Multi-threaded segmented engine (${defaultThreads}x)",
                        color = theme.onSurfaceMuted,
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onClearCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear Completed",
                            tint = theme.onSurfaceMuted
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent, contentColor = theme.onPrimaryAccent),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Add URL", fontSize = 13.sp)
                    }
                }
            }

            // Search Box
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter downloads...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DownloadCategory.entries) { cat ->
                    val selected = cat == category
                    Surface(
                        modifier = Modifier.clickable { category = cat },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) theme.primaryAccent.copy(alpha = 0.2f) else theme.surfaceElevated,
                        border = BorderStroke(1.dp, if (selected) theme.primaryAccent else theme.glassBorder)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (selected) theme.primaryAccent else theme.onSurfaceMuted,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Downloads List
            if (filtered.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = theme.onSurfaceMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No downloads yet",
                            color = theme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Tap + Add URL or download any file from the web",
                            color = theme.onSurfaceMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        DownloadItemCard(
                            item = item,
                            onPause = { onPause(item.id) },
                            onResume = { onResume(item.id) },
                            onRetry = { onRetry(item.id) },
                            onCancel = { onCancel(item.id) },
                            onDelete = { onDelete(item.id) },
                            onOpen = { onOpen(item) },
                            onShare = { onShare(item) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddUrlDownloadDialog(
            defaultThreads = defaultThreads,
            onConfirm = { url, name, threads ->
                onAddUrlDownload(url, name, threads)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    val theme = LocalBrowserTheme.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.status == DownloadStatus.COMPLETED) { onOpen() },
        shape = RoundedCornerShape(16.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(0.75.dp, theme.glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.fileName,
                        color = theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusDetail = when (item.status) {
                        DownloadStatus.RUNNING -> {
                            val sizePart = if (item.totalBytes > 0) {
                                "${DownloadChunkPlanner.formatBytes(item.downloadedBytes)} / ${DownloadChunkPlanner.formatBytes(item.totalBytes)}"
                            } else {
                                DownloadChunkPlanner.formatBytes(item.downloadedBytes)
                            }
                            "$sizePart • ${DownloadChunkPlanner.formatSpeed(item.speedBytesPerSec)} • ETA ${DownloadChunkPlanner.formatEta(item.etaSeconds)}"
                        }
                        DownloadStatus.QUEUED -> "Queued (${item.threadCount}x threads)..."
                        DownloadStatus.PAUSED -> "Paused • ${DownloadChunkPlanner.formatBytes(item.downloadedBytes)}" +
                            if (item.totalBytes > 0) " / ${DownloadChunkPlanner.formatBytes(item.totalBytes)}" else ""
                        DownloadStatus.COMPLETED -> "Completed • ${DownloadChunkPlanner.formatBytes(item.downloadedBytes)}"
                        DownloadStatus.FAILED -> item.errorMessage ?: "Download failed"
                        DownloadStatus.CANCELLED -> "Cancelled"
                    }
                    Text(
                        text = statusDetail,
                        color = if (item.status == DownloadStatus.FAILED) theme.dangerRed else theme.onSurfaceMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = theme.primaryAccent.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = when (item.status) {
                                DownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
                                DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline
                                else -> Icons.Rounded.Bolt
                            },
                            contentDescription = null,
                            tint = when (item.status) {
                                DownloadStatus.COMPLETED -> theme.shieldGreen
                                DownloadStatus.FAILED -> theme.dangerRed
                                else -> theme.primaryAccent
                            },
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${item.threadCount}x",
                            color = theme.onSurface,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.QUEUED) {
                if (item.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = theme.primaryAccent,
                        trackColor = theme.glassBorder
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = theme.primaryAccent,
                        trackColor = theme.glassBorder
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (item.status) {
                    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = theme.primaryAccent, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = theme.dangerRed, modifier = Modifier.size(19.dp))
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = theme.shieldGreen, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = theme.dangerRed, modifier = Modifier.size(18.dp))
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                        IconButton(onClick = onRetry, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = theme.primaryAccent, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = theme.dangerRed, modifier = Modifier.size(18.dp))
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onOpen, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open", tint = theme.primaryAccent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = theme.secondaryAccent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = theme.onSurfaceMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddUrlDownloadDialog(
    defaultThreads: Int,
    onConfirm: (url: String, customName: String?, threads: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    var url by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var threads by remember { mutableIntStateOf(defaultThreads) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        title = { Text("New Multi-Thread Download", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Download URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Custom File Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Parallel Threads: $threads",
                    color = theme.primaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = threads.toFloat(),
                    onValueChange = { threads = it.roundToInt().coerceIn(1, 16) },
                    valueRange = 1f..16f,
                    steps = 14
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (url.isNotBlank()) {
                        onConfirm(url.trim(), fileName.trim().ifBlank { null }, threads)
                    }
                },
                enabled = url.startsWith("http://", true) || url.startsWith("https://", true)
            ) {
                Text("Download")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmDownloadSheet(
    request: PendingDownloadRequest,
    defaultThreads: Int,
    onConfirm: (fileName: String, threads: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fileName by remember(request) { mutableStateOf(request.suggestedFileName) }
    var threads by remember(defaultThreads) { mutableIntStateOf(defaultThreads) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.surface,
        contentColor = theme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Download File?",
                color = theme.onSurface,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (request.contentLength > 0) {
                    "${DownloadChunkPlanner.formatBytes(request.contentLength)} • ${request.mimeType}"
                } else {
                    request.mimeType
                },
                color = theme.onSurfaceMuted,
                fontSize = 13.sp
            )

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("File Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column {
                Text(
                    text = "Acceleration Threads: ${threads}x",
                    color = theme.primaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = threads.toFloat(),
                    onValueChange = { threads = it.roundToInt().coerceIn(1, 16) },
                    valueRange = 1f..16f,
                    steps = 14
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onConfirm(fileName.ifBlank { request.suggestedFileName }, threads) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent, contentColor = theme.onPrimaryAccent)
                ) {
                    Text("Download")
                }
            }
        }
    }
}
