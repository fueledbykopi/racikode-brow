package com.racikode.browser.video

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

/**
 * Extracts direct, HTTP-200/206 downloadable YouTube MP4 streams via YouTube InnerTube API
 * (ANDROID / IOS clients), completely avoiding WebView signatureCipher / 403 Forbidden errors.
 */
object YouTubeVideoExtractor {

    const val ANDROID_CLIENT_UA = "com.google.android.youtube/20.10.38 (Linux; U; Android 15) gzip"
    private const val ANDROID_CLIENT_NAME_ID = "3"
    private const val ANDROID_CLIENT_VERSION = "20.10.38"

    const val IOS_CLIENT_UA = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    private const val IOS_CLIENT_NAME_ID = "5"
    private const val IOS_CLIENT_VERSION = "20.10.4"

    private const val INNERTUBE_PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val WATCH_ID_REGEX = Regex("""(?:[?&]v=|/shorts/|youtu\.be/|/live/)([A-Za-z0-9_-]{11})""")

    fun extractVideoId(url: String): String? {
        val trimmed = url.trim()
        if (!isYouTubeDomain(trimmed)) return null
        return WATCH_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
    }

    fun isYouTubeWatchUrl(url: String): Boolean = extractVideoId(url) != null

    fun isYouTubeDomain(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    fun extractStreams(
        tabId: String,
        pageUrl: String,
        httpClient: OkHttpClient
    ): List<DetectedVideo> {
        val videoId = extractVideoId(pageUrl) ?: return emptyList()

        // Primary: ANDROID client (gives direct progressive MP4 + H.264 HD MP4 + AAC audio, all HTTP 206!)
        val androidResult = fetchInnerTubeStreams(
            tabId = tabId,
            pageUrl = pageUrl,
            videoId = videoId,
            httpClient = httpClient,
            clientName = "ANDROID",
            clientVersion = ANDROID_CLIENT_VERSION,
            clientIdHeader = ANDROID_CLIENT_NAME_ID,
            userAgent = ANDROID_CLIENT_UA,
            extraClientJson = """"androidSdkVersion":35,"""
        )
        if (androidResult.isNotEmpty()) return androidResult

        // Fallback: IOS client (gives H.264 HD MP4 + AAC audio and/or HLS manifest)
        return fetchInnerTubeStreams(
            tabId = tabId,
            pageUrl = pageUrl,
            videoId = videoId,
            httpClient = httpClient,
            clientName = "IOS",
            clientVersion = IOS_CLIENT_VERSION,
            clientIdHeader = IOS_CLIENT_NAME_ID,
            userAgent = IOS_CLIENT_UA,
            extraClientJson = """"deviceMake":"Apple","deviceModel":"iPhone16,2","osName":"iPhone","osVersion":"18.3.2.22D82","""
        )
    }

    private fun fetchInnerTubeStreams(
        tabId: String,
        pageUrl: String,
        videoId: String,
        httpClient: OkHttpClient,
        clientName: String,
        clientVersion: String,
        clientIdHeader: String,
        userAgent: String,
        extraClientJson: String
    ): List<DetectedVideo> {
        val payload = """
            {
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true,
              "context": {
                "client": {
                  "clientName": "$clientName",
                  "clientVersion": "$clientVersion",
                  $extraClientJson
                  "hl": "id",
                  "gl": "ID"
                }
              }
            }
        """.trimIndent()

        val req = Request.Builder()
            .url(INNERTUBE_PLAYER_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", userAgent)
            .header("X-YouTube-Client-Name", clientIdHeader)
            .header("X-YouTube-Client-Version", clientVersion)
            .header("Origin", "https://www.youtube.com")
            .build()

        val root = runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val text = resp.body?.string() ?: return emptyList()
                JSONObject(text)
            }
        }.getOrNull() ?: return emptyList()

        val status = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
        if (!status.equals("OK", ignoreCase = true)) return emptyList()

        val details = root.optJSONObject("videoDetails")
        val title = details?.optString("title").orEmpty().trim().ifBlank { "YouTube Video" }
        val durationSec = details?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
        val streamingData = root.optJSONObject("streamingData") ?: return emptyList()

        val results = mutableListOf<DetectedVideo>()

        // 1. Progressive muxed MP4 streams (already contain both video + audio, most reliable HTTP 200/206!)
        val progArr = streamingData.optJSONArray("formats")
        if (progArr != null) {
            for (i in 0 until progArr.length()) {
                val fmt = progArr.optJSONObject(i) ?: continue
                val url = fmt.optString("url").trim()
                if (url.isBlank()) continue
                val rawMime = fmt.optString("mimeType", "video/mp4")
                if (!rawMime.startsWith("video/", ignoreCase = true)) continue

                val width = fmt.optInt("width", 0)
                val height = fmt.optInt("height", 0)
                val quality = fmt.optString("qualityLabel").trim()
                    .ifBlank { VideoUrlAnalyzer.inferQualityLabel(url, width, height) }
                var sizeBytes = fmt.optString("contentLength").toLongOrNull() ?: -1L
                val verifiedSize = verifyFullyDownloadable(url, sizeBytes, userAgent, httpClient)
                if (verifiedSize == null) continue
                sizeBytes = verifiedSize

                val bitrate = fmt.optLong("bitrate", 0L)
                val format = VideoUrlAnalyzer.inferFormat(url, rawMime.substringBefore(';'))
                val fileName = VideoUrlAnalyzer.buildSuggestedFileName(
                    pageTitle = title,
                    videoTitle = title,
                    qualityLabel = quality,
                    format = format,
                    url = url
                )
                results.add(
                    DetectedVideo(
                        id = UUID.randomUUID().toString(),
                        dedupeKey = "yt_${videoId}_prog_${fmt.optInt("itag", i)}",
                        tabId = tabId,
                        pageUrl = pageUrl,
                        url = url,
                        audioUrl = "",
                        title = title,
                        fileName = fileName,
                        mimeType = rawMime.substringBefore(';').trim().ifBlank { "video/mp4" },
                        format = format,
                        qualityLabel = quality,
                        width = width,
                        height = height,
                        durationSec = durationSec,
                        sizeBytes = sizeBytes,
                        isEstimatedSize = false,
                        bitrateBps = bitrate,
                        referer = "", // Critical: NO web Referer so googlevideo accepts Android/iOS client token!
                        userAgent = userAgent,
                        source = VideoSourceType.DOM_VIDEO,
                        isProbed = true
                    )
                )
            }
        }

        // 2. Adaptive HD H.264 MP4 streams paired with best AAC M4A audio (losslessly muxed via MediaMuxer!)
        // CRITICAL: Verify tail-byte accessibility (Range: bytes=(len-1024)-(len-1)) on BOTH audio and video!
        // YouTube enforces poToken on many adaptive streams by allowing bytes=0-0 (206) while returning 403
        // on the tail bytes and full GET. Verifying tail bytes guarantees zero HTTP 403 failures!
        val adapArr = streamingData.optJSONArray("adaptiveFormats")
        if (adapArr != null) {
            var bestAudioUrl = ""
            var bestAudioSize = 0L
            var bestAudioBitrate = -1L

            for (i in 0 until adapArr.length()) {
                val fmt = adapArr.optJSONObject(i) ?: continue
                val url = fmt.optString("url").trim()
                val mime = fmt.optString("mimeType").lowercase()
                if (url.isNotBlank() && mime.startsWith("audio/mp4")) {
                    val br = fmt.optLong("bitrate", 0L)
                    if (br > bestAudioBitrate) {
                        bestAudioBitrate = br
                        bestAudioUrl = url
                        bestAudioSize = fmt.optString("contentLength").toLongOrNull() ?: 0L
                    }
                }
            }

            val verifiedAudioSize = if (bestAudioUrl.isNotBlank()) {
                verifyFullyDownloadable(bestAudioUrl, bestAudioSize, userAgent, httpClient)
            } else null

            if (bestAudioUrl.isNotBlank() && verifiedAudioSize != null) {
                val resolvedAudioSize = verifiedAudioSize.coerceAtLeast(0L)
                val seenHeights = HashSet<Int>()
                val hdCandidates = mutableListOf<JSONObject>()
                for (i in 0 until adapArr.length()) {
                    val fmt = adapArr.optJSONObject(i) ?: continue
                    val url = fmt.optString("url").trim()
                    val mime = fmt.optString("mimeType").lowercase()
                    val h = fmt.optInt("height", 0)
                    // Prefer H.264 (avc1) MP4 for 100% MediaMuxer + Android Gallery compatibility (480p..1080p)
                    if (url.isNotBlank() && mime.startsWith("video/mp4") && mime.contains("avc1") && h in 480..1080) {
                        hdCandidates.add(fmt)
                    }
                }
                hdCandidates.sortWith(
                    compareByDescending<JSONObject> { it.optInt("height", 0) }
                        .thenByDescending { it.optLong("bitrate", 0L) }
                )

                for (fmt in hdCandidates) {
                    val h = fmt.optInt("height", 0)
                    if (seenHeights.contains(h)) continue
                    val url = fmt.optString("url").trim()
                    val rawVideoSize = fmt.optString("contentLength").toLongOrNull() ?: -1L
                    val verifiedVideoSize = verifyFullyDownloadable(url, rawVideoSize, userAgent, httpClient)
                        ?: continue
                    seenHeights.add(h)

                    val width = fmt.optInt("width", 0)
                    val quality = fmt.optString("qualityLabel").trim()
                        .ifBlank { VideoUrlAnalyzer.formatHeightToQuality(h) }
                    val combinedSize = if (verifiedVideoSize > 0L) verifiedVideoSize + resolvedAudioSize else -1L
                    val bitrate = fmt.optLong("bitrate", 0L)
                    val fileName = VideoUrlAnalyzer.buildSuggestedFileName(
                        pageTitle = title,
                        videoTitle = title,
                        qualityLabel = quality,
                        format = VideoFormat.MP4,
                        url = url
                    )
                    results.add(
                        DetectedVideo(
                            id = UUID.randomUUID().toString(),
                            dedupeKey = "yt_${videoId}_hd_${h}p",
                            tabId = tabId,
                            pageUrl = pageUrl,
                            url = url,
                            audioUrl = bestAudioUrl,
                            title = title,
                            fileName = fileName,
                            mimeType = "video/mp4",
                            format = VideoFormat.MP4,
                            qualityLabel = quality,
                            width = width,
                            height = h,
                            durationSec = durationSec,
                            sizeBytes = combinedSize,
                            isEstimatedSize = false,
                            bitrateBps = bitrate,
                            referer = "",
                            userAgent = userAgent,
                            source = VideoSourceType.DOM_VIDEO,
                            isProbed = true
                        )
                    )
                    if (seenHeights.size >= 3) break
                }
            }
        }

        return results
    }

    /**
     * Verifies that a YouTube googlevideo stream is truly downloadable end-to-end (no HTTP 403 poToken wall).
     * Returns the resolved content length (>0 or -1 if unknown) when accessible, or `null` if rejected (e.g. 403).
     */
    private fun verifyFullyDownloadable(
        url: String,
        knownSizeBytes: Long,
        userAgent: String,
        httpClient: OkHttpClient
    ): Long? {
        var resolvedSize = knownSizeBytes
        if (resolvedSize <= 0L) {
            resolvedSize = probeContentLength(url, userAgent, httpClient) ?: return null
        }

        // Probe the final 1 KB of the stream: YouTube's poToken enforcement allows the initial bytes
        // (0-0 / 0-64KB) with HTTP 206, then returns HTTP 403 on the tail bytes and on full GET.
        if (resolvedSize > 2048L) {
            val tailStart = resolvedSize - 1024L
            val tailEnd = resolvedSize - 1L
            val tailOk = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=$tailStart-$tailEnd")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    resp.isSuccessful || resp.code == 206
                }
            }.getOrDefault(false)
            return if (tailOk) resolvedSize else null
        }

        // Unknown size: verify a clean non-Range GET returns 200
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.header("Content-Length")?.toLongOrNull() ?: resolvedSize
                } else null
            }
        }.getOrNull()
    }

    private fun probeContentLength(url: String, userAgent: String, httpClient: OkHttpClient): Long? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Range", "bytes=0-0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 206) {
                    resp.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                        ?: resp.header("Content-Length")?.toLongOrNull()
                        ?: -1L
                } else null
            }
        }.getOrNull()
    }
}
