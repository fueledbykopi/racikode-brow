package com.racikode.browser.video

enum class VideoFormat(
    val badge: String,
    val defaultExtension: String,
    val defaultMimeType: String,
    val downloadHint: String
) {
    MP4("MP4", "mp4", "video/mp4", "Video MP4 langsung • Siap putar"),
    WEBM("WEBM", "webm", "video/webm", "Video WebM langsung • Siap putar"),
    MKV("MKV", "mkv", "video/x-matroska", "Video MKV langsung • Siap putar"),
    MOV("MOV", "mov", "video/quicktime", "Video MOV langsung • Siap putar"),
    HLS("HLS", "ts", "application/vnd.apple.mpegurl", "Stream HLS • Otomatis digabung jadi video"),
    DASH("DASH", "mpd", "application/dash+xml", "Manifest MPEG-DASH"),
    TS("TS", "ts", "video/mp2t", "Video MPEG-TS"),
    OTHER("VIDEO", "mp4", "video/mp4", "Video Stream");

    val isDirectlyDownloadable: Boolean
        get() = this != DASH
}

enum class VideoSourceType(val label: String) {
    NETWORK_SNIFF("Stream"),
    DOM_VIDEO("Player"),
    HLS_VARIANT("Kualitas HLS"),
    META_TAG("Meta"),
    DIRECT_LINK("Link")
}

data class HlsVariant(
    val url: String,
    val bandwidth: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val qualityLabel: String = "",
    val codecs: String = ""
)

data class HlsKeyInfo(
    val method: String,
    val uri: String? = null,
    val ivHex: String? = null
) {
    val isAes128: Boolean
        get() = method.equals("AES-128", ignoreCase = true) && !uri.isNullOrBlank()

    val isUnsupportedDrm: Boolean
        get() = method.isNotBlank() &&
            !method.equals("NONE", ignoreCase = true) &&
            !method.equals("AES-128", ignoreCase = true)
}

data class HlsSegment(
    val url: String,
    val byteRangeLength: Long = -1L,
    val byteRangeOffset: Long = -1L
) {
    val hasByteRange: Boolean
        get() = byteRangeLength > 0L && byteRangeOffset >= 0L
}

data class HlsMediaPlaylist(
    val playlistUrl: String,
    val segments: List<String>,
    val segmentEntries: List<HlsSegment> = segments.map { HlsSegment(it) },
    val initMapUrl: String? = null,
    val initMapByteRangeLength: Long = -1L,
    val initMapByteRangeOffset: Long = -1L,
    val keyInfo: HlsKeyInfo? = null,
    val totalDurationSec: Double = 0.0,
    val mediaSequence: Long = 0L,
    val isNonVideoTrack: Boolean = false
)

data class DetectedVideo(
    val id: String,
    val dedupeKey: String,
    val tabId: String,
    val pageUrl: String,
    val url: String,
    val audioUrl: String = "",
    val title: String,
    val fileName: String,
    val mimeType: String,
    val format: VideoFormat,
    val qualityLabel: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Long = 0L,
    val sizeBytes: Long = -1L,
    val isEstimatedSize: Boolean = false,
    val bitrateBps: Long = 0L,
    val posterUrl: String = "",
    val referer: String = "",
    val userAgent: String = "",
    val source: VideoSourceType = VideoSourceType.NETWORK_SNIFF,
    val isRecommended: Boolean = false,
    val isDrmProtected: Boolean = false,
    val isProbed: Boolean = false,
    val detectedAt: Long = System.currentTimeMillis()
) {
    val resolutionRank: Int
        get() = when {
            height > 0 -> height
            qualityLabel.contains("2160") || qualityLabel.contains("4K", ignoreCase = true) -> 2160
            qualityLabel.contains("1440") || qualityLabel.contains("2K", ignoreCase = true) -> 1440
            qualityLabel.contains("1080") -> 1080
            qualityLabel.contains("720") -> 720
            qualityLabel.contains("540") -> 540
            qualityLabel.contains("480") -> 480
            qualityLabel.contains("360") -> 360
            qualityLabel.contains("240") -> 240
            qualityLabel.contains("HD", ignoreCase = true) -> 720
            qualityLabel.contains("SD", ignoreCase = true) -> 480
            else -> 0
        }

    val isDownloadable: Boolean
        get() = !isDrmProtected &&
            format.isDirectlyDownloadable &&
            (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))
}
