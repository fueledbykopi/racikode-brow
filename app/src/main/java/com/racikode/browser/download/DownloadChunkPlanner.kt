package com.racikode.browser.download

import java.net.URLDecoder
import java.util.Locale

/**
 * Pure Kotlin planning & formatting utilities for multi-threaded segmented downloads.
 */
object DownloadChunkPlanner {

    private const val MIN_CHUNK_SIZE_BYTES = 256L * 1024L

    fun planChunks(
        downloadId: String,
        totalBytes: Long,
        requestedThreads: Int,
        supportsRanges: Boolean
    ): List<DownloadChunk> {
        if (totalBytes <= 0L || !supportsRanges || requestedThreads <= 1) {
            val end = if (totalBytes > 0L) totalBytes - 1L else -1L
            return listOf(
                DownloadChunk(
                    downloadId = downloadId,
                    chunkIndex = 0,
                    startByte = 0L,
                    currentByte = 0L,
                    endByte = end
                )
            )
        }

        val maxBySize = (totalBytes / MIN_CHUNK_SIZE_BYTES).toInt().coerceAtLeast(1)
        val chunkCount = requestedThreads.coerceIn(1, 16).coerceAtMost(maxBySize)
        if (chunkCount <= 1) {
            return listOf(
                DownloadChunk(
                    downloadId = downloadId,
                    chunkIndex = 0,
                    startByte = 0L,
                    currentByte = 0L,
                    endByte = totalBytes - 1L
                )
            )
        }

        val chunkSize = totalBytes / chunkCount
        val chunks = ArrayList<DownloadChunk>(chunkCount)
        var start = 0L
        for (i in 0 until chunkCount) {
            val end = if (i == chunkCount - 1) totalBytes - 1L else (start + chunkSize - 1L)
            chunks.add(
                DownloadChunk(
                    downloadId = downloadId,
                    chunkIndex = i,
                    startByte = start,
                    currentByte = start,
                    endByte = end
                )
            )
            start = end + 1L
        }
        return chunks
    }

    fun resolveFileName(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ): String {
        val fromDisposition = parseContentDisposition(contentDisposition)
        val rawName = if (!fromDisposition.isNullOrBlank()) {
            fromDisposition
        } else {
            val noQuery = url.substringBefore('?').substringBefore('#')
            val lastSeg = noQuery.substringAfterLast('/', "").trim()
            runCatching { URLDecoder.decode(lastSeg, "UTF-8") }.getOrDefault(lastSeg)
        }

        var cleaned = rawName
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .trim('.')

        if (cleaned.isEmpty()) {
            cleaned = "download_${System.currentTimeMillis()}"
        }

        if (!cleaned.contains('.') && !mimeType.isNullOrBlank()) {
            val ext = extensionForMime(mimeType)
            if (ext.isNotEmpty()) {
                cleaned = "$cleaned.$ext"
            }
        }
        return cleaned.take(180)
    }

    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null

        // RFC 5987: filename*=UTF-8''encoded_name.ext
        val extRegex = Regex("""filename\*\s*=\s*(?:UTF-8|utf-8)''([^;\s]+)""")
        extRegex.find(header)?.groupValues?.getOrNull(1)?.let { encoded ->
            val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded.trim('"', ' ')
        }

        // Standard: filename="example.zip" or filename=example.zip
        val stdRegex = Regex("""filename\s*=\s*"?([^";]+)"?""", RegexOption.IGNORE_CASE)
        return stdRegex.find(header)?.groupValues?.getOrNull(1)?.trim('"', ' ')
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long): String {
        if (seconds < 0L) return "--"
        if (seconds < 60L) return "${seconds}s"
        val mins = seconds / 60L
        val secs = seconds % 60L
        if (mins < 60L) return "${mins}m ${secs}s"
        val hrs = mins / 60L
        val remMins = mins % 60L
        return "${hrs}h ${remMins}m"
    }

    private fun extensionForMime(mimeType: String): String {
        return when (mimeType.lowercase().substringBefore(';').trim()) {
            "application/pdf" -> "pdf"
            "application/zip" -> "zip"
            "application/vnd.android.package-archive" -> "apk"
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/mp2t" -> "ts"
            "video/x-matroska" -> "mkv"
            "video/quicktime" -> "mov"
            "application/vnd.apple.mpegurl", "application/x-mpegurl" -> "ts"
            "audio/mpeg" -> "mp3"
            "audio/mp4" -> "m4a"
            "text/plain" -> "txt"
            "text/html" -> "html"
            "application/json" -> "json"
            else -> ""
        }
    }
}
