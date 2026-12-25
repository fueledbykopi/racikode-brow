package com.racikode.browser.video

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

/**
 * Pure Kotlin analyzer for sniffing, validating, deduplicating, parsing HLS playlists,
 * inspecting binary video headers, and ranking downloadable video content found on webpages.
 */
object VideoUrlAnalyzer {

    private val NON_VIDEO_EXTENSIONS = setOf(
        ".js", ".mjs", ".css", ".html", ".htm", ".php", ".asp", ".aspx", ".jsp",
        ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg", ".ico", ".bmp", ".avif",
        ".woff", ".woff2", ".ttf", ".otf", ".eot",
        ".vtt", ".webvtt", ".srt", ".ass", ".ttml", ".xml", ".txt", ".pdf", ".zip", ".wasm", ".json"
    )

    private val NON_VIDEO_SEGMENT_EXTENSIONS = setOf(
        ".vtt", ".webvtt", ".srt", ".ttml", ".jpg", ".jpeg", ".png", ".webp", ".gif", ".aac", ".mp3", ".m4a"
    )

    private val DIRECT_VIDEO_EXTENSIONS = setOf(
        ".mp4", ".m4v", ".webm", ".mkv", ".mov", ".avi", ".flv", ".3gp", ".ogv"
    )

    private val EMBED_PAGE_REGEX = Regex(
        """(youtube\.com/embed/|youtu\.be/|player\.vimeo\.com/video/|dailymotion\.com/embed/|twitch\.tv/embed|/embed/\d)""",
        RegexOption.IGNORE_CASE
    )

    private val SEGMENT_CHUNK_REGEX = Regex(
        """(^|[/_\-.])(seg|segment|chunk|frag|fragment|part|media|hls)[-_]?\d{1,6}(\.(ts|m4s|m4v|mp4|aac|cmfv|cmfa))?$""",
        RegexOption.IGNORE_CASE
    )

    private val NUMBERED_TS_REGEX = Regex("""\d{2,}\.ts$""", RegexOption.IGNORE_CASE)

    private val QUALITY_REGEX = Regex("""(?:^|[_\-./=?&])(2160|1440|1080|720|540|480|360|240|144)p?(?:$|[_\-./&])""", RegexOption.IGNORE_CASE)
    private val RESOLUTION_REGEX = Regex("""(\d{3,4})x(\d{3,4})""", RegexOption.IGNORE_CASE)

    private val EPHEMERAL_QUERY_KEYS = setOf(
        "range", "rn", "rbuf", "cver", "cpn", "sq", "ump", "srfvp", "_", "cb", "t", "nocache"
    )

    private val VIDEO_PATH_HINT_REGEX = Regex(
        """(/videoplayback|/v\.redd\.it/|video\.twimg\.com|master\.m3u8|index\.m3u8|playlist\.m3u8|manifest\.mpd|tiktokcdn\.com/video|fbcdn\.net/v/|cdninstagram\.com/v/|bilivideo\.com)""",
        RegexOption.IGNORE_CASE
    )

    @Volatile
    private var dynamicPathPatterns: List<String> = emptyList()

    fun setDynamicPathPatterns(patterns: List<String>) {
        dynamicPathPatterns = patterns.map { it.trim().lowercase(Locale.US) }.filter { it.length >= 4 }
    }

    fun isCandidateVideoRequest(
        url: String,
        acceptHeader: String? = null,
        mimeHint: String? = null
    ): Boolean {
        val trimmed = url.trim()
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (lower.startsWith("blob:") || lower.startsWith("data:")) return false

        // Reject HTML player embed pages (often listed in og:video)
        if (EMBED_PAGE_REGEX.containsMatchIn(lower)) return false

        val cleanPath = lower.substringBefore('?').substringBefore('#')
        val lastSegment = cleanPath.substringAfterLast('/', "")

        // Reject known non-video static assets (unless MIME explicitly declares video/HLS)
        val normalizedMime = mimeHint?.lowercase(Locale.US)?.substringBefore(';')?.trim().orEmpty()
        val explicitVideoMime = normalizedMime.startsWith("video/") ||
            normalizedMime == "application/vnd.apple.mpegurl" ||
            normalizedMime == "application/x-mpegurl" ||
            normalizedMime == "application/dash+xml"

        if (!explicitVideoMime && NON_VIDEO_EXTENSIONS.any { cleanPath.endsWith(it) }) {
            return false
        }

        // Ignore subtitle/storyboard/thumbnail playlists & streams
        if (lower.contains("subtitle") || lower.contains("caption") || lower.contains("storyboard") ||
            lower.contains("thumb") || lower.contains("sprite") || lower.contains("preview.jpg") ||
            lower.contains("webvtt")
        ) {
            return false
        }

        // Ignore tiny HLS/DASH media segments so users see the stream/video instead of 300 chunks
        if (cleanPath.endsWith(".m4s") || cleanPath.endsWith(".cmfv") || cleanPath.endsWith(".cmfa")) {
            return false
        }
        if (cleanPath.endsWith(".ts") && (SEGMENT_CHUNK_REGEX.containsMatchIn(lastSegment) || NUMBERED_TS_REGEX.containsMatchIn(lastSegment))) {
            return false
        }
        if (lastSegment.startsWith("init", ignoreCase = true) && (cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4s"))) {
            return false
        }
        // Ignore audio-only tracks
        if (lower.contains("mime=audio") || lower.contains("mime%3daudio") || lower.contains("audio_only")) {
            return false
        }
        // Ignore YouTube UMP/SABR binary envelope requests (not directly playable MP4 files)
        if (lower.contains("/videoplayback") && (lower.contains("ump=1") || lower.contains("sabr=1"))) {
            return false
        }

        // 1. Explicit video MIME type
        if (explicitVideoMime) return true

        // 2. Direct video file or adaptive playlist extensions
        if (cleanPath.endsWith(".m3u8") || cleanPath.endsWith(".mpd")) return true
        if (DIRECT_VIDEO_EXTENSIONS.any { cleanPath.endsWith(it) }) return true

        // 3. Explicit video MIME declared in query string (e.g. mime=video/mp4)
        val query = lower.substringAfter('?', "")
        if (query.isNotEmpty()) {
            if (query.contains("mime=video%2f") || query.contains("mime=video/")) {
                return true
            }
        }

        // 4. Known video CDN / playback path patterns (built-in + remotely updatable)
        if (VIDEO_PATH_HINT_REGEX.containsMatchIn(lower)) {
            return true
        }
        val extra = dynamicPathPatterns
        if (extra.isNotEmpty() && extra.any { lower.contains(it) }) {
            return true
        }

        // 5. Accept header explicitly requesting video
        val accept = acceptHeader?.lowercase(Locale.US).orEmpty()
        if (accept.startsWith("video/") && !accept.contains("image/")) {
            return true
        }

        return false
    }

    /**
     * Checks whether the first bytes of a response are actually HTML/JSON/XML/text error content
     * rather than a playable binary video or HLS playlist.
     */
    fun looksLikeHtmlOrErrorText(bytes: ByteArray, length: Int = bytes.size): Boolean {
        val len = minOf(bytes.size, length, 512)
        if (len <= 0) return true
        // Binary video files often contain NUL bytes in the first 32 bytes (e.g. MP4 ftyp box size 00 00 00 18)
        if (isKnownVideoMagicBytes(bytes, len)) return false

        val text = String(bytes, 0, len, Charsets.UTF_8).trimStart()
        if (text.startsWith("#EXTM3U", ignoreCase = true)) return false
        val lower = text.lowercase(Locale.US)
        return lower.startsWith("<!doctype") ||
            lower.startsWith("<html") ||
            lower.startsWith("<head") ||
            lower.startsWith("<body") ||
            lower.startsWith("<script") ||
            lower.startsWith("<?xml") ||
            lower.startsWith("<error") ||
            lower.startsWith("webvtt") ||
            (text.startsWith("{") && text.contains("\"")) ||
            (text.startsWith("[") && text.contains("\""))
    }

    /**
     * Detects standard playable video container headers (MP4/MOV/M4V, WebM/MKV, MPEG-TS, FLV, AVI, Ogg).
     */
    fun isKnownVideoMagicBytes(bytes: ByteArray, length: Int = bytes.size): Boolean {
        val len = minOf(bytes.size, length)
        if (len < 4) return false

        // MP4 / M4V / MOV / 3GP: box type at bytes 4..7 ('ftyp', 'moov', 'mdat', 'free', 'wide', 'styp')
        if (len >= 8) {
            val box = String(bytes, 4, 4, Charsets.US_ASCII)
            if (box == "ftyp" || box == "moov" || box == "mdat" || box == "free" || box == "wide" || box == "styp") {
                return true
            }
        }
        // WebM / Matroska (EBML header: 1A 45 DF A3)
        if (bytes[0] == 0x1A.toByte() && bytes[1] == 0x45.toByte() &&
            bytes[2] == 0xDF.toByte() && bytes[3] == 0xA3.toByte()
        ) {
            return true
        }
        // FLV ('FLV')
        if (bytes[0] == 'F'.code.toByte() && bytes[1] == 'L'.code.toByte() && bytes[2] == 'V'.code.toByte()) {
            return true
        }
        // Ogg ('OggS')
        if (bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() &&
            bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte()
        ) {
            return true
        }
        // AVI ('RIFF' ... 'AVI ')
        if (len >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'A'.code.toByte() && bytes[9] == 'V'.code.toByte() && bytes[10] == 'I'.code.toByte()
        ) {
            return true
        }
        // MPEG-TS (0x47 sync byte every 188 bytes)
        if (bytes[0] == 0x47.toByte() && (len < 189 || bytes[188] == 0x47.toByte())) {
            return true
        }
        return false
    }

    fun isRejectedContentType(contentType: String?): Boolean {
        val ct = contentType?.lowercase(Locale.US)?.substringBefore(';')?.trim().orEmpty()
        if (ct.isEmpty()) return false
        return ct.startsWith("text/html") ||
            ct.startsWith("image/") ||
            ct.startsWith("audio/") ||
            ct.startsWith("text/css") ||
            ct.startsWith("text/vtt") ||
            ct.contains("javascript") ||
            ct.contains("application/json") ||
            ct.contains("application/xml") ||
            ct.contains("text/xml")
    }

    fun inferFormat(url: String, mimeType: String? = null): VideoFormat {
        val lowerUrl = url.lowercase(Locale.US)
        val cleanPath = lowerUrl.substringBefore('?').substringBefore('#')
        val mime = mimeType?.lowercase(Locale.US)?.substringBefore(';')?.trim().orEmpty()

        return when {
            cleanPath.endsWith(".m3u8") ||
                mime == "application/vnd.apple.mpegurl" || mime == "application/x-mpegurl" ||
                mime == "audio/mpegurl" -> VideoFormat.HLS
            cleanPath.endsWith(".mpd") ||
                mime == "application/dash+xml" -> VideoFormat.DASH
            cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4v") ||
                mime == "video/mp4" || lowerUrl.contains("mime=video%2fmp4") ||
                lowerUrl.contains("mime=video/mp4") -> VideoFormat.MP4
            cleanPath.endsWith(".webm") || mime == "video/webm" ||
                lowerUrl.contains("mime=video%2fwebm") || lowerUrl.contains("mime=video/webm") -> VideoFormat.WEBM
            cleanPath.endsWith(".mkv") || mime == "video/x-matroska" -> VideoFormat.MKV
            cleanPath.endsWith(".mov") || mime == "video/quicktime" -> VideoFormat.MOV
            cleanPath.endsWith(".ts") || mime == "video/mp2t" -> VideoFormat.TS
            else -> VideoFormat.OTHER
        }
    }

    fun normalizeDedupeKey(url: String): String {
        val trimmed = url.trim().substringBefore('#')
        val base = trimmed.substringBefore('?')
        val query = trimmed.substringAfter('?', "")
        if (query.isEmpty()) return base.lowercase(Locale.US)

        val keptParams = query.split('&')
            .filter { it.isNotBlank() }
            .filterNot { param ->
                val key = param.substringBefore('=').lowercase(Locale.US)
                EPHEMERAL_QUERY_KEYS.contains(key)
            }
            .sorted()

        return if (keptParams.isEmpty()) {
            base.lowercase(Locale.US)
        } else {
            "${base.lowercase(Locale.US)}?${keptParams.joinToString("&")}"
        }
    }

    /**
     * Strips ephemeral byte-range chunk query params (e.g. `&range=0-65535&rn=1` on videoplayback URLs)
     * so downloading grabs the complete video instead of a single 64 KB MSE chunk.
     */
    fun cleanDownloadUrl(url: String): String {
        val trimmed = url.trim()
        val qIdx = trimmed.indexOf('?')
        if (qIdx < 0) return trimmed
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.contains("range=") && !lower.contains("rn=") && !lower.contains("rbuf=")) {
            return trimmed
        }
        val base = trimmed.substring(0, qIdx)
        val fragment = trimmed.substringAfter('#', "")
        val query = trimmed.substring(qIdx + 1).substringBefore('#')
        val filtered = query.split('&')
            .filter { it.isNotBlank() }
            .filterNot { param ->
                val key = param.substringBefore('=').lowercase(Locale.US)
                key == "range" || key == "rn" || key == "rbuf" || key == "sq" || key == "ump"
            }
        val rebuilt = if (filtered.isEmpty()) base else "$base?${filtered.joinToString("&")}"
        return if (fragment.isNotEmpty()) "$rebuilt#$fragment" else rebuilt
    }

    fun extractOrigin(refererUrl: String): String {
        if (refererUrl.isBlank()) return ""
        return runCatching {
            val uri = URI(refererUrl)
            val scheme = uri.scheme ?: return ""
            val host = uri.host ?: return ""
            val port = if (uri.port > 0 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            "$scheme://$host$port"
        }.getOrDefault("")
    }

    fun inferQualityLabel(
        url: String,
        width: Int = 0,
        height: Int = 0,
        explicitLabel: String = ""
    ): String {
        val cleanedExplicit = explicitLabel.trim()
        if (cleanedExplicit.isNotEmpty() && cleanedExplicit.length <= 16) {
            return cleanedExplicit
        }
        val effectiveHeight = when {
            height > 0 -> height
            width >= 3800 -> 2160
            width >= 2500 -> 1440
            width >= 1900 -> 1080
            width >= 1260 -> 720
            width >= 840 -> 480
            width >= 600 -> 360
            else -> 0
        }
        if (effectiveHeight > 0) {
            return formatHeightToQuality(effectiveHeight)
        }

        val resMatch = RESOLUTION_REGEX.find(url)
        if (resMatch != null) {
            val w = resMatch.groupValues[1].toIntOrNull() ?: 0
            val h = resMatch.groupValues[2].toIntOrNull() ?: 0
            val minDim = minOf(w, h)
            val maxDim = maxOf(w, h)
            val inferredH = if (minDim in 144..2160 && maxDim >= minDim) minDim else h
            if (inferredH in 144..2160) {
                return formatHeightToQuality(inferredH)
            }
        }

        val qMatch = QUALITY_REGEX.find(url)
        if (qMatch != null) {
            val h = qMatch.groupValues[1].toIntOrNull() ?: 0
            if (h > 0) return formatHeightToQuality(h)
        }

        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains("4k") || lower.contains("uhd") -> "4K"
            lower.contains("fhd") || lower.contains("fullhd") -> "1080p"
            lower.contains("_hd") || lower.contains("-hd") || lower.contains("/hd/") || lower.contains("quality=hd") -> "HD"
            lower.contains("_sd") || lower.contains("-sd") || lower.contains("/sd/") || lower.contains("quality=sd") -> "SD"
            else -> ""
        }
    }

    fun formatHeightToQuality(height: Int): String = when {
        height >= 2100 -> "2160p (4K)"
        height >= 1400 -> "1440p"
        height >= 1000 -> "1080p"
        height >= 700 -> "720p"
        height >= 520 -> "540p"
        height >= 450 -> "480p"
        height >= 340 -> "360p"
        height >= 220 -> "240p"
        height > 0 -> "${height}p"
        else -> ""
    }

    fun buildSuggestedFileName(
        pageTitle: String,
        videoTitle: String,
        qualityLabel: String,
        format: VideoFormat,
        url: String
    ): String {
        val rawTitle = videoTitle.trim()
            .ifBlank { pageTitle.trim() }
            .ifBlank {
                val noQuery = url.substringBefore('?').substringBefore('#')
                val seg = noQuery.substringAfterLast('/', "").substringBeforeLast('.')
                runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
            }
            .ifBlank { "video_${System.currentTimeMillis() / 1000}" }

        val cleanBase = rawTitle
            .replace(Regex("""\s*[-|•]\s*(YouTube|Vimeo|Dailymotion|TikTok|Instagram|Facebook|X|Twitter).*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\\/:*?"<>|;\r\n\t]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.')
            .take(64)
            .ifBlank { "video" }

        val cleanQuality = qualityLabel
            .replace(Regex("""[^a-zA-Z0-9]"""), "")
            .take(12)

        val ext = format.defaultExtension
        val stem = if (cleanQuality.isNotEmpty() && !cleanBase.contains(cleanQuality, ignoreCase = true)) {
            "${cleanBase}_$cleanQuality"
        } else {
            cleanBase
        }
        return "$stem.$ext"
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return ""
        val hrs = seconds / 3600L
        val mins = (seconds % 3600L) / 60L
        val secs = seconds % 60L
        return if (hrs > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatBitrate(bps: Long): String {
        if (bps <= 0L) return ""
        return if (bps >= 1_000_000L) {
            String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
        } else {
            "${bps / 1000L} Kbps"
        }
    }

    /**
     * Parses an HLS Master Playlist (#EXT-X-STREAM-INF) into individual video quality variants.
     */
    fun parseHlsMasterPlaylist(masterUrl: String, content: String): List<HlsVariant> {
        if (!content.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return emptyList()
        val lines = content.lineSequence().map { it.trim() }.toList()
        val variants = mutableListOf<HlsVariant>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                val attrs = line.substringAfter(':')
                val bandwidth = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)
                    .find(attrs)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                val resMatch = Regex("""RESOLUTION=(\d+)x(\d+)""", RegexOption.IGNORE_CASE).find(attrs)
                val width = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val height = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                val codecs = Regex("""CODECS="([^"]+)"""", RegexOption.IGNORE_CASE)
                    .find(attrs)?.groupValues?.getOrNull(1).orEmpty()

                var nextIdx = i + 1
                while (nextIdx < lines.size && (lines[nextIdx].isEmpty() || lines[nextIdx].startsWith("#"))) {
                    nextIdx++
                }
                if (nextIdx < lines.size) {
                    val resolved = resolveRelativeUrl(masterUrl, lines[nextIdx])
                    val isAudioOnlyCodecs = codecs.isNotBlank() &&
                        !codecs.contains("avc", true) &&
                        !codecs.contains("hev", true) &&
                        !codecs.contains("hvc", true) &&
                        !codecs.contains("vp09", true) &&
                        !codecs.contains("av01", true) &&
                        height == 0

                    if (!isAudioOnlyCodecs &&
                        (resolved.startsWith("http://", ignoreCase = true) || resolved.startsWith("https://", ignoreCase = true))
                    ) {
                        val label = inferQualityLabel(resolved, width = width, height = height)
                            .ifBlank { if (bandwidth > 0L) formatBitrate(bandwidth) else "HLS" }
                        variants.add(
                            HlsVariant(
                                url = resolved,
                                bandwidth = bandwidth,
                                width = width,
                                height = height,
                                qualityLabel = label,
                                codecs = codecs
                            )
                        )
                    }
                    i = nextIdx
                }
            }
            i++
        }
        return variants
            .distinctBy { normalizeDedupeKey(it.url) }
            .sortedWith(compareByDescending<HlsVariant> { it.height }.thenByDescending { it.bandwidth })
    }

    /**
     * Parses an HLS Media Playlist (#EXTINF segments, #EXT-X-BYTERANGE, #EXT-X-KEY, #EXT-X-MAP).
     */
    fun parseHlsMediaPlaylist(playlistUrl: String, content: String): HlsMediaPlaylist {
        val lines = content.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val segmentEntries = mutableListOf<HlsSegment>()
        var initMapUrl: String? = null
        var initMapLen = -1L
        var initMapOffset = -1L
        var keyInfo: HlsKeyInfo? = null
        var totalDuration = 0.0
        var mediaSequence = 0L

        var pendingByteRangeLen = -1L
        var pendingByteRangeOffset = -1L
        var runningByteOffset = 0L

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", ignoreCase = true) -> {
                    mediaSequence = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val dur = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull() ?: 0.0
                    if (dur > 0.0) totalDuration += dur
                }
                line.startsWith("#EXT-X-BYTERANGE:", ignoreCase = true) -> {
                    val spec = line.substringAfter(':').trim()
                    val lenPart = spec.substringBefore('@').toLongOrNull() ?: -1L
                    val offPart = if (spec.contains('@')) spec.substringAfter('@').toLongOrNull() ?: runningByteOffset else runningByteOffset
                    pendingByteRangeLen = lenPart
                    pendingByteRangeOffset = offPart
                    if (lenPart > 0L && offPart >= 0L) {
                        runningByteOffset = offPart + lenPart
                    }
                }
                line.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val uri = Regex("""URI="([^"]+)"""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    if (!uri.isNullOrBlank()) {
                        initMapUrl = resolveRelativeUrl(playlistUrl, uri)
                    }
                    val br = Regex("""BYTERANGE="([^"]+)"""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    if (!br.isNullOrBlank()) {
                        initMapLen = br.substringBefore('@').toLongOrNull() ?: -1L
                        initMapOffset = if (br.contains('@')) br.substringAfter('@').toLongOrNull() ?: 0L else 0L
                    }
                }
                line.startsWith("#EXT-X-KEY:", ignoreCase = true) -> {
                    val method = Regex("""METHOD=([A-Za-z0-9\-]+)""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1).orEmpty()
                    val uri = Regex("""URI="([^"]+)"""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                        ?.let { resolveRelativeUrl(playlistUrl, it) }
                    val iv = Regex("""IV=0x([0-9a-fA-F]+)""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    if (method.isNotBlank() && !method.equals("NONE", ignoreCase = true)) {
                        keyInfo = HlsKeyInfo(method = method, uri = uri, ivHex = iv)
                    }
                }
                !line.startsWith("#") -> {
                    val resolved = resolveRelativeUrl(playlistUrl, line)
                    if (resolved.startsWith("http://", ignoreCase = true) || resolved.startsWith("https://", ignoreCase = true)) {
                        segmentEntries.add(
                            HlsSegment(
                                url = resolved,
                                byteRangeLength = pendingByteRangeLen,
                                byteRangeOffset = pendingByteRangeOffset
                            )
                        )
                    }
                    pendingByteRangeLen = -1L
                    pendingByteRangeOffset = -1L
                }
            }
        }

        val firstClean = segmentEntries.firstOrNull()?.url?.lowercase(Locale.US)?.substringBefore('?')?.substringBefore('#').orEmpty()
        val isNonVideo = segmentEntries.isNotEmpty() && NON_VIDEO_SEGMENT_EXTENSIONS.any { firstClean.endsWith(it) }

        return HlsMediaPlaylist(
            playlistUrl = playlistUrl,
            segments = segmentEntries.map { it.url },
            segmentEntries = segmentEntries,
            initMapUrl = initMapUrl,
            initMapByteRangeLength = initMapLen,
            initMapByteRangeOffset = initMapOffset,
            keyInfo = keyInfo,
            totalDurationSec = totalDuration,
            mediaSequence = mediaSequence,
            isNonVideoTrack = isNonVideo
        )
    }

    fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        val trimmed = relative.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        return runCatching {
            URI(baseUrl).resolve(trimmed).toString()
        }.getOrElse { trimmed }
    }

    /**
     * Sorts detected videos by usefulness (verified downloadable direct MP4/WebM & highest quality HLS first)
     * and flags the single best choice with `isRecommended = true` so the user knows what to download.
     */
    fun rankAndRecommend(videos: List<DetectedVideo>): List<DetectedVideo> {
        if (videos.isEmpty()) return emptyList()

        val sorted = videos.sortedWith(
            compareByDescending<DetectedVideo> { it.isDownloadable }
                .thenByDescending { it.sizeBytes > 0L }
                .thenByDescending { formatPriority(it.format) }
                .thenByDescending { it.resolutionRank }
                .thenByDescending { it.sizeBytes }
                .thenByDescending { it.bitrateBps }
                .thenByDescending { it.detectedAt }
        )

        val recommendedIndex = sorted.indexOfFirst { it.isDownloadable }
        return sorted.mapIndexed { idx, video ->
            video.copy(isRecommended = idx == recommendedIndex)
        }
    }

    private fun formatPriority(format: VideoFormat): Int = when (format) {
        VideoFormat.MP4 -> 6
        VideoFormat.WEBM -> 5
        VideoFormat.MKV -> 4
        VideoFormat.MOV -> 4
        VideoFormat.HLS -> 3
        VideoFormat.TS -> 2
        VideoFormat.OTHER -> 1
        VideoFormat.DASH -> 0
    }
}
