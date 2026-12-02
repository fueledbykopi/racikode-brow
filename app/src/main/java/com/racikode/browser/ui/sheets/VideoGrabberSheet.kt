package com.racikode.browser.ui.sheets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.DownloadItem
import com.racikode.browser.download.DownloadStatus
import com.racikode.browser.ui.components.LiquidGlassContainer
import com.racikode.browser.ui.theme.LocalBrowserTheme
import com.racikode.browser.video.DetectedVideo
import com.racikode.browser.video.VideoFormat
import com.racikode.browser.video.VideoUrlAnalyzer

/**
 * Proactive Liquid Glass floating banner telling the user that downloadable video(s)
 * were detected on the current webpage, with a clear summary of the best pick.
 */
@Composable
fun VideoFoundFloatingPrompt(
    videos: List<DetectedVideo>,
    isPrivate: Boolean,
    onOpenGrabber: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val downloadable = remember(videos) { videos.filter { it.isDownloadable } }
    if (downloadable.isEmpty()) return

    val topPick = downloadable.firstOrNull { it.isRecommended } ?: downloadable.first()
    val pickSummary = buildString {
        if (topPick.qualityLabel.isNotBlank()) {
            append(topPick.qualityLabel)
            append(" ")
        }
        append(topPick.format.badge)
        if (topPick.sizeBytes > 0L) {
            append(" • ")
            append(DownloadChunkPlanner.formatBytes(topPick.sizeBytes))
        } else if (topPick.durationSec > 0L) {
            append(" • ")
            append(VideoUrlAnalyzer.formatDuration(topPick.durationSec))
        }
    }

    LiquidGlassContainer(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        shape = RoundedCornerShape(22.dp),
        isPrivate = isPrivate,
        elevation = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenGrabber() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(theme.primaryAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.OndemandVideo,
                    contentDescription = null,
                    tint = theme.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (downloadable.size == 1) {
                        "1 Video Siap Diunduh"
                    } else {
                        "${downloadable.size} Video Ditemukan"
                    },
                    color = theme.onSurface,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Saran: $pickSummary",
                    color = theme.onSurfaceMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = theme.primaryAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenGrabber() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Unduh",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = theme.onSurfaceMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoGrabberSheet(
    pageUrl: String,
    videos: List<DetectedVideo>,
    downloads: List<DownloadItem>,
    isScanning: Boolean,
    onScanAgain: () -> Unit,
    onDownloadVideo: (DetectedVideo) -> Unit,
    onCustomizeDownload: (DetectedVideo) -> Unit,
    onDownloadAll: (List<DetectedVideo>) -> Unit,
    onOpenDownloadedItem: (DownloadItem) -> Boolean,
    onRetryDownload: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var queuedIds by remember { mutableStateOf(emptySet<String>()) }

    val domain = remember(pageUrl) { UrlUtils.formatDisplayHost(pageUrl).ifBlank { "halaman ini" } }
    val downloadableVideos = remember(videos) { videos.filter { it.isDownloadable } }
    val recommendedVideo = remember(downloadableVideos) {
        downloadableVideos.firstOrNull { it.isRecommended } ?: downloadableVideos.firstOrNull()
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
                .heightIn(min = 340.dp, max = 660.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Video Grabber",
                        color = theme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            isScanning -> "Memindai video di $domain..."
                            videos.isEmpty() -> "Tidak ada video terdeteksi di $domain"
                            else -> "${videos.size} sumber video ditemukan di $domain"
                        },
                        color = theme.onSurfaceMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = onScanAgain) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = theme.primaryAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Scan Ulang",
                                tint = theme.primaryAccent
                            )
                        }
                    }

                    if (downloadableVideos.size > 1) {
                        Button(
                            onClick = {
                                queuedIds = queuedIds + downloadableVideos.map { it.id }
                                onDownloadAll(downloadableVideos)
                                Toast.makeText(
                                    context,
                                    "Mengunduh ${downloadableVideos.size} video...",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Semua (${downloadableVideos.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Smart "What to Download" Recommendation Card
            if (recommendedVideo != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = theme.primaryAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, theme.primaryAccent.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rekomendasi Unduhan Terbaik",
                                color = theme.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val detail = buildString {
                                if (recommendedVideo.qualityLabel.isNotBlank()) {
                                    append(recommendedVideo.qualityLabel)
                                    append(" ")
                                }
                                append(recommendedVideo.format.badge)
                                if (recommendedVideo.sizeBytes > 0L) {
                                    append(" (")
                                    append(DownloadChunkPlanner.formatBytes(recommendedVideo.sizeBytes))
                                    append(")")
                                }
                            }
                            val advice = when (recommendedVideo.format) {
                                VideoFormat.HLS -> "Pilih $detail — browser akan otomatis menggabungkan stream HLS menjadi file video utuh."
                                else -> "Pilih $detail — unduhan langsung multi-thread tercepat dengan kualitas terbaik di halaman ini."
                            }
                            Text(
                                text = advice,
                                color = theme.onSurface,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            // Detected Videos List or Helpful Empty State
            if (videos.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.75.dp, theme.glassBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(theme.primaryAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "Belum Ada Video Terdeteksi",
                            color = theme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Putar video di halaman ini selama 1–2 detik agar browser menangkap aliran videonya, lalu ketuk Scan Halaman.",
                            color = theme.onSurfaceMuted,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = onScanAgain,
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan Halaman Sekarang", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(videos, key = { it.id }) { video ->
                        val matchedDownload = remember(downloads, video.url) {
                            downloads.firstOrNull { it.url == video.url }
                        }
                        val isQueued = queuedIds.contains(video.id)
                        DetectedVideoCard(
                            video = video,
                            downloadItem = matchedDownload,
                            isQueued = isQueued,
                            onDownload = {
                                queuedIds = queuedIds + video.id
                                onDownloadVideo(video)
                                Toast.makeText(
                                    context,
                                    "Mulai mengunduh ${video.fileName}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onOpenDownloaded = { item ->
                                if (!onOpenDownloadedItem(item)) {
                                    Toast.makeText(context, "Buka file lewat Download Manager", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onRetry = { dlId -> onRetryDownload(dlId) },
                            onCustomize = {
                                onCustomizeDownload(video)
                            },
                            onCopyUrl = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Video URL", video.url))
                                Toast.makeText(context, "Link video disalin", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            // Quick Footer to Open Download Manager
            if (queuedIds.isNotEmpty() || videos.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (queuedIds.isNotEmpty()) {
                            "${queuedIds.size} unduhan dimulai"
                        } else {
                            "File disimpan di Downloads/BrowserGuweh"
                        },
                        color = theme.onSurfaceMuted,
                        fontSize = 11.5.sp
                    )
                    TextButton(onClick = {
                        onDismiss()
                        onOpenDownloads()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Download Manager", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedVideoCard(
    video: DetectedVideo,
    downloadItem: DownloadItem?,
    isQueued: Boolean,
    onDownload: () -> Unit,
    onOpenDownloaded: (DownloadItem) -> Unit,
    onRetry: (String) -> Unit,
    onCustomize: () -> Unit,
    onCopyUrl: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val borderColor = when {
        video.isRecommended -> theme.primaryAccent.copy(alpha = 0.7f)
        video.isDrmProtected -> theme.dangerRed.copy(alpha = 0.5f)
        else -> theme.glassBorder
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(if (video.isRecommended) 1.25.dp else 0.75.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badges & title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (video.isRecommended) theme.primaryAccent.copy(alpha = 0.2f)
                            else theme.background.copy(alpha = 0.65f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (video.isDrmProtected) Icons.Rounded.Lock else Icons.Rounded.OndemandVideo,
                        contentDescription = null,
                        tint = when {
                            video.isDrmProtected -> theme.dangerRed
                            video.isRecommended -> theme.primaryAccent
                            else -> theme.onSurface
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (video.isRecommended) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = theme.primaryAccent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "REKOMENDASI",
                                color = theme.primaryAccent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = video.fileName,
                        color = theme.onSurface,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = if (video.isDrmProtected) {
                            "Dilindungi DRM — tidak dapat diunduh langsung"
                        } else {
                            video.format.downloadHint
                        },
                        color = if (video.isDrmProtected) theme.dangerRed else theme.onSurfaceMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Metadata Chips Row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VideoMetaChip(
                    label = video.format.badge,
                    accent = true
                )
                if (video.qualityLabel.isNotBlank()) {
                    VideoMetaChip(
                        label = video.qualityLabel,
                        accent = video.resolutionRank >= 720
                    )
                }
                if (video.sizeBytes > 0L) {
                    VideoMetaChip(label = DownloadChunkPlanner.formatBytes(video.sizeBytes))
                } else if (video.bitrateBps > 0L) {
                    VideoMetaChip(label = VideoUrlAnalyzer.formatBitrate(video.bitrateBps))
                }
                if (video.durationSec > 0L) {
                    VideoMetaChip(label = VideoUrlAnalyzer.formatDuration(video.durationSec))
                }
                VideoMetaChip(label = video.source.label)
            }

            // Live Download Status Bar (when active, completed, or failed)
            if (downloadItem != null) {
                when (downloadItem.status) {
                    DownloadStatus.QUEUED, DownloadStatus.RUNNING -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (downloadItem.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { downloadItem.progressFraction },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                                    color = theme.primaryAccent,
                                    trackColor = theme.glassBorder
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                                    color = theme.primaryAccent,
                                    trackColor = theme.glassBorder
                                )
                            }
                            val statusInfo = buildString {
                                if (downloadItem.totalBytes > 0L) {
                                    append("${downloadItem.progressPercent}% • ")
                                    append(DownloadChunkPlanner.formatBytes(downloadItem.downloadedBytes))
                                    append(" / ")
                                    append(DownloadChunkPlanner.formatBytes(downloadItem.totalBytes))
                                } else {
                                    append("Mengunduh • ")
                                    append(DownloadChunkPlanner.formatBytes(downloadItem.downloadedBytes))
                                }
                                if (downloadItem.speedBytesPerSec > 0L) {
                                    append(" • ")
                                    append(DownloadChunkPlanner.formatSpeed(downloadItem.speedBytesPerSec))
                                }
                            }
                            Text(
                                text = statusInfo,
                                color = theme.primaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    DownloadStatus.FAILED -> {
                        Text(
                            text = "Gagal: ${downloadItem.errorMessage ?: "Koneksi terputus"}",
                            color = theme.dangerRed,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    else -> {}
                }
            }

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (video.isDownloadable) {
                    val dlStatus = downloadItem?.status
                    when {
                        dlStatus == DownloadStatus.COMPLETED && downloadItem != null -> {
                            Button(
                                onClick = { onOpenDownloaded(downloadItem) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.shieldGreen),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Selesai • Putar Video", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        dlStatus == DownloadStatus.FAILED && downloadItem != null -> {
                            Button(
                                onClick = { onRetry(downloadItem.id) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.dangerRed),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Coba Lagi", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        dlStatus == DownloadStatus.RUNNING || dlStatus == DownloadStatus.QUEUED || isQueued -> {
                            Button(
                                onClick = {},
                                enabled = false,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = theme.primaryAccent.copy(alpha = 0.72f),
                                    disabledContentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (downloadItem != null && downloadItem.totalBytes > 0L) {
                                        "Mengunduh ${downloadItem.progressPercent}%"
                                    } else {
                                        "Mengunduh..."
                                    },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        else -> {
                            Button(
                                onClick = onDownload,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download Video", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onCustomize,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Ubah Nama & Threads",
                            tint = theme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = theme.background.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (video.isDrmProtected) Icons.Rounded.Lock else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = theme.onSurfaceMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (video.isDrmProtected) "Stream DRM" else "Salin Link Manifest",
                                color = theme.onSurfaceMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onCopyUrl,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, theme.glassBorder)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Salin Link",
                        tint = theme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoMetaChip(
    label: String,
    accent: Boolean = false
) {
    val theme = LocalBrowserTheme.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (accent) theme.primaryAccent.copy(alpha = 0.16f) else theme.background.copy(alpha = 0.6f),
        border = BorderStroke(
            0.5.dp,
            if (accent) theme.primaryAccent.copy(alpha = 0.4f) else theme.glassBorder
        )
    ) {
        Text(
            text = label,
            color = if (accent) theme.primaryAccent else theme.onSurfaceMuted,
            fontSize = 11.sp,
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
