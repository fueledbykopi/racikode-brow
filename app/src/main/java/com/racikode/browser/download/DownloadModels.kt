package com.racikode.browser.download

enum class DownloadStatus(val dbValue: String) {
    QUEUED("queued"),
    RUNNING("running"),
    PAUSED("paused"),
    COMPLETED("completed"),
    FAILED("failed"),
    CANCELLED("cancelled");

    companion object {
        fun fromDb(value: String?): DownloadStatus {
            return entries.firstOrNull { it.dbValue == value } ?: QUEUED
        }
    }
}

enum class DownloadCategory(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

data class DownloadChunk(
    val downloadId: String,
    val chunkIndex: Int,
    val startByte: Long,
    val currentByte: Long,
    val endByte: Long
) {
    val isFinished: Boolean
        get() = endByte >= 0 && currentByte > endByte

    val downloadedInChunk: Long
        get() = (currentByte - startByte).coerceAtLeast(0L)
}

data class DownloadItem(
    val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val threadCount: Int = 8,
    val supportsRanges: Boolean = false,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val partFilePath: String = "",
    val finalFilePath: String = "",
    val contentUri: String = "",
    val userAgent: String = "",
    val referer: String = "",
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    val isActive: Boolean
        get() = status == DownloadStatus.RUNNING || status == DownloadStatus.QUEUED
}

data class PendingDownloadRequest(
    val url: String,
    val suggestedFileName: String,
    val mimeType: String,
    val contentLength: Long,
    val userAgent: String,
    val referer: String,
    val audioUrl: String = ""
)
