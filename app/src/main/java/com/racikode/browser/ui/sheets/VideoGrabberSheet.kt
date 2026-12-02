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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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

private fun formatVideoSizeDisplay(video: DetectedVideo): String {
    if (video.sizeBytes > 0L) {
        val formatted = DownloadChunkPlanner.formatBytes(video.sizeBytes)
        return if (video.isEstimatedSize) "~$formatted" else formatted
    }
    return if (!video.isProbed) "Mengukur..." else "Ukuran dinamis"
}

/**
 * Proactive Liquid Glass floating banner telling the user that downloadable video(s)
 * were detected on the current webpage, with clear quality and file size preview.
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
    val sizeText = if (topPick.sizeBytes > 0L) formatVideoSizeDisplay(topPick) else ""
    val pickSummary = buildString {
        if (topPick.qualityLabel.isNotBlank()) {
            append(topPick.qualityLabel)
            append(" ")
        }
        append(topPick.format.badge)
        if (sizeText.isNotEmpty()) {
            append(" • ")
            append(sizeText)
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
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(theme.primaryAccent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.OndemandVideo,
                    contentDescription = null,
                    tint = theme.primaryAccent,
                    modifier = Modifier.size(21.dp)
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
                    text = "Terbaik: $pickSummary",
                    color = theme.onSurfaceMuted,
                    fontSize = 12.sp,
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                        text = "Pilih",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup",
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
                .heightIn(min = 360.dp, max = 690.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Clean Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Video Grabber",
                        color = theme.onSurface,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            isScanning -> "Memindai video & mengukur ukuran di $domain..."
                            videos.isEmpty() -> "Belum ada video terdeteksi di $domain"
                            else -> "${downloadableVideos.size} video siap unduh • $domain"
                        },
                        color = theme.onSurfaceMuted,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = theme.surfaceElevated,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        IconButton(onClick = onScanAgain, modifier = Modifier.size(38.dp)) {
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
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Semua (${downloadableVideos.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Concise Recommendation Strip
            if (recommendedVideo != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = theme.primaryAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, theme.primaryAccent.copy(alpha = 0.38f))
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
                                text = "Pilihan Terbaik untuk Diunduh",
                                color = theme.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val sizeLabel = if (recommendedVideo.sizeBytes > 0L) {
                                " • ${formatVideoSizeDisplay(recommendedVideo)}"
                            } else ""
                            val qualLabel = recommendedVideo.qualityLabel.ifBlank { recommendedVideo.format.badge }
                            Text(
                                text = "$qualLabel (${recommendedVideo.format.badge}$sizeLabel) — ${
                                    if (recommendedVideo.format == VideoFormat.HLS) {
                                        "stream digabung otomatis menjadi video siap putar."
                                    } else {
                                        "unduhan langsung kualitas terbaik di halaman ini."
                                    }
                                }",
                                color = theme.onSurface,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            // 3. Videos List or Helpful Empty State
            if (videos.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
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
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(theme.primaryAccent.copy(alpha = 0.16f)),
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
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Putar video di halaman ini selama 1–2 detik agar browser menangkap aliran video aslinya, lalu ketuk Scan Halaman.",
                            color = theme.onSurfaceMuted,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = onScanAgain,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan Halaman Sekarang", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                            onCustomize = { onCustomizeDownload(video) },
                            onCopyUrl = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Video URL", video.url))
                                Toast.makeText(context, "Link video disalin", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            // 4. Footer Bar
            HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Disimpan di Downloads/BrowserGuweh",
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
                    Text("Download Manager", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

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
    val sizeDisplay = formatVideoSizeDisplay(video)
    val borderColor = when {
        video.isRecommended -> theme.primaryAccent.copy(alpha = 0.8f)
        video.isDrmProtected -> theme.dangerRed.copy(alpha = 0.55f)
        else -> theme.glassBorder
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(if (video.isRecommended) 1.4.dp else 0.85.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Quality + Format + Recommended Tag on left | BOLD VIDEO SIZE on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (video.isRecommended) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = theme.primaryAccent
                        ) {
                            Text(
                                text = "TERBAIK",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.primaryAccent.copy(alpha = 0.16f),
                        border = BorderStroke(0.5.dp, theme.primaryAccent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = if (video.qualityLabel.isNotBlank()) {
                                "${video.qualityLabel} • ${video.format.badge}"
                            } else {
                                video.format.badge
                            },
                            color = theme.primaryAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Prominent Size Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (video.sizeBytes > 0L) {
                        theme.shieldGreen.copy(alpha = 0.16f)
                    } else {
                        theme.background.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        0.75.dp,
                        if (video.sizeBytes > 0L) theme.shieldGreen.copy(alpha = 0.45f) else theme.glassBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!video.isProbed && video.sizeBytes <= 0L) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                color = theme.primaryAccent,
                                strokeWidth = 1.6.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SdStorage,
                                contentDescription = null,
                                tint = if (video.sizeBytes > 0L) theme.shieldGreen else theme.onSurfaceMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = sizeDisplay,
                            color = if (video.sizeBytes > 0L) theme.shieldGreen else theme.onSurfaceMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Row 2: Video Title + Secondary Details (Duration, Bitrate, Hint)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = video.fileName,
                    color = theme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val details = buildList {
                    if (video.durationSec > 0L) add("Durasi ${VideoUrlAnalyzer.formatDuration(video.durationSec)}")
                    if (video.bitrateBps > 0L) add(VideoUrlAnalyzer.formatBitrate(video.bitrateBps))
                    add(
                        if (video.isDrmProtected) "Dilindungi DRM (tidak bisa diunduh)"
                        else video.format.downloadHint
                    )
                }.joinToString("  •  ")

                Text(
                    text = details,
                    color = if (video.isDrmProtected) theme.dangerRed else theme.onSurfaceMuted,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Row 3: Live Download Progress / Error Status
            if (downloadItem != null) {
                when (downloadItem.status) {
                    DownloadStatus.QUEUED, DownloadStatus.RUNNING -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (downloadItem.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { downloadItem.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = theme.primaryAccent,
                                    trackColor = theme.glassBorder
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = theme.primaryAccent,
                                    trackColor = theme.glassBorder
                                )
                            }
                            val statusInfo = buildString {
                                if (downloadItem.totalBytes > 0L) {
                                    append("${downloadItem.progressPercent}%  •  ")
                                    append(DownloadChunkPlanner.formatBytes(downloadItem.downloadedBytes))
                                    append(" / ")
                                    append(DownloadChunkPlanner.formatBytes(downloadItem.totalBytes))
                                } else {
                                    append("Mengunduh  •  ")
                                    append(DownloadChunkPlanner.formatBytes(downloadItem.downloadedBytes))
                                }
                                if (downloadItem.speedBytesPerSec > 0L) {
                                    append("  •  ")
                                    append(DownloadChunkPlanner.formatSpeed(downloadItem.speedBytesPerSec))
                                }
                            }
                            Text(
                                text = statusInfo,
                                color = theme.primaryAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    DownloadStatus.FAILED -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = theme.dangerRed.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Gagal: ${downloadItem.errorMessage ?: "Server menolak unduhan"}",
                                color = theme.dangerRed,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    else -> {}
                }
            }

            // Row 4: Clear Action Buttons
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
                                modifier = Modifier.weight(1f).height(42.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.shieldGreen,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Putar Video (${DownloadChunkPlanner.formatBytes(downloadItem.downloadedBytes)})",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        dlStatus == DownloadStatus.FAILED && downloadItem != null -> {
                            Button(
                                onClick = { onRetry(downloadItem.id) },
                                modifier = Modifier.weight(1f).height(42.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.dangerRed,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Coba Unduh Lagi", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        dlStatus == DownloadStatus.RUNNING || dlStatus == DownloadStatus.QUEUED || isQueued -> {
                            Button(
                                onClick = {},
                                enabled = false,
                                modifier = Modifier.weight(1f).height(42.dp),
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
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        else -> {
                            val btnLabel = if (video.sizeBytes > 0L) {
                                "Unduh ${video.format.badge} • $sizeDisplay"
                            } else {
                                "Unduh ${video.format.badge}"
                            }
                            Button(
                                onClick = onDownload,
                                modifier = Modifier.weight(1f).height(42.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.primaryAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = btnLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onCustomize,
                        modifier = Modifier.height(42.dp),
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
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = theme.background.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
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
                                text = if (video.isDrmProtected) "Dilindungi DRM" else "Salin Link Manifest",
                                color = theme.onSurfaceMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onCopyUrl,
                    modifier = Modifier.height(42.dp),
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
