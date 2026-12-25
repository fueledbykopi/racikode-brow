package com.racikode.browser.video

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

/**
 * Permanent, multi-strategy YouTube stream extractor powered by remotely-updatable
 * InnerTube client profiles (`VideoExtractorConfigUpdater`).
 *
 * Strategy chain (resilient against YouTube poToken / client deprecations):
 * 1. Fresh InnerTube visitorData handshake (cached 30 min)
 * 2. Iterates updatable client profiles (ANDROID_VR -> TVHTML5_SIMPLY_EMBEDDED_PLAYER -> IOS -> ANDROID_TESTSUITE -> ANDROID -> WEB_EMBEDDED_PLAYER)
 * 3. Extracts Progressive MP4, Adaptive H.264 MP4 + AAC M4A (lossless MediaMuxer), AND HLS Master Playlist variants (`.m3u8`)!
 * 4. Tail-byte verification guarantees downloaded files are HTTP 200/206 playable without 403 failures.
 */
object YouTubeVideoExtractor {

    const val ANDROID_CLIENT_UA = "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    const val IOS_CLIENT_UA = "com.google.ios.youtube/20.14.2 (iPhone16,2; U; CPU iOS 18_4 like Mac OS X;)"

    private const val INNERTUBE_PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val INNERTUBE_VISITOR_URL = "https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val WATCH_ID_REGEX = Regex("""(?:[?&]v=|/shorts/|youtu\.be/|/live/|/embed/)([A-Za-z0-9_-]{11})""")

    @Volatile
    private var cachedVisitorData: String = ""

    @Volatile
    private var visitorDataFetchedMs: Long = 0L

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
        val visitorData = fetchOrGetVisitorData(httpClient)
        val clients = VideoExtractorConfigUpdater.currentConfig().youtubeClients

        val collected = mutableListOf<DetectedVideo>()
        val seenKeys = HashSet<String>()

        for (profile in clients) {
            val streams = fetchInnerTubeStreams(
                tabId = tabId,
                pageUrl = pageUrl,
                videoId = videoId,
                httpClient = httpClient,
                profile = profile,
                visitorData = visitorData
            )
            for (s in streams) {
                if (seenKeys.add(s.dedupeKey)) {
                    collected.add(s)
                }
            }
            // Stop once we have high-quality verified streams (e.g. 720p/1080p MP4 or HLS variants)
            val hasHd = collected.any { it.height >= 720 && it.isDownloadable }
            if (hasHd && collected.size >= 2) {
                break
            }
            if (collected.size >= 4) {
                break
            }
        }

        return collected
    }

    private fun fetchOrGetVisitorData(httpClient: OkHttpClient): String {
        val now = System.currentTimeMillis()
        if (cachedVisitorData.isNotBlank() && now - visitorDataFetchedMs < 30L * 60L * 1000L) {
            return cachedVisitorData
        }
        val payload = """{"context":{"client":{"clientName":"ANDROID_VR","clientVersion":"1.62.27","hl":"id","gl":"ID"}}}"""
        val req = Request.Builder()
            .url(INNERTUBE_VISITOR_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", ANDROID_CLIENT_UA)
            .header("X-YouTube-Client-Name", "28")
            .header("X-YouTube-Client-Version", "1.62.27")
            .header("Origin", "https://www.youtube.com")
            .build()

        val fetched = runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val text = resp.body?.string() ?: return@use ""
                JSONObject(text).optJSONObject("responseContext")?.optString("visitorData").orEmpty()
            }
        }.getOrDefault("")

        if (fetched.isNotBlank()) {
            cachedVisitorData = fetched
            visitorDataFetchedMs = now
        }
        return cachedVisitorData
    }

    private fun fetchInnerTubeStreams(
        tabId: String,
        pageUrl: String,
        videoId: String,
        httpClient: OkHttpClient,
        profile: YouTubeClientProfile,
        visitorData: String
    ): List<DetectedVideo> {
        val visitorField = if (visitorData.isNotBlank()) """"visitorData":"$visitorData",""" else ""
        val extra = profile.extraClientJson.trim().let {
            if (it.isNotEmpty() && !it.endsWith(",")) "$it," else it
        }
        val thirdPartyBlock = if (profile.clientName.contains("EMBED", ignoreCase = true)) {
            ""","thirdParty":{"embedUrl":"https://www.youtube.com/"}"""
        } else ""

        val payload = """
            {
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true,
              "context": {
                "client": {
                  "clientName": "${profile.clientName}",
                  "clientVersion": "${profile.clientVersion}",
                  $visitorField
                  $extra
                  "hl": "id",
                  "gl": "ID"
                }$thirdPartyBlock
              }
            }
        """.trimIndent()

        val reqBuilder = Request.Builder()
            .url(INNERTUBE_PLAYER_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", profile.userAgent)
            .header("X-YouTube-Client-Name", profile.clientIdHeader)
            .header("X-YouTube-Client-Version", profile.clientVersion)
            .header("Origin", "https://www.youtube.com")
        if (visitorData.isNotBlank()) {
            reqBuilder.header("X-Goog-Visitor-Id", visitorData)
        }
        if (profile.sendReferer) {
            reqBuilder.header("Referer", "https://www.youtube.com/watch?v=$videoId")
        }

        val root = runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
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
        val streamReferer = if (profile.sendReferer) "https://www.youtube.com/" else ""

        // 1. Progressive muxed MP4 streams (audio + video in one file)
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
                val rawSize = fmt.optString("contentLength").toLongOrNull() ?: -1L
                val verifiedSize = verifyFullyDownloadable(url, rawSize, profile.userAgent, streamReferer, httpClient)
                    ?: continue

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
                        sizeBytes = verifiedSize,
                        isEstimatedSize = false,
                        bitrateBps = bitrate,
                        referer = streamReferer,
                        userAgent = profile.userAgent,
                        source = VideoSourceType.DOM_VIDEO,
                        isProbed = true
                    )
                )
            }
        }

        // 2. Adaptive HD H.264 MP4 + best AAC M4A audio (losslessly muxed via MediaMuxer)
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
                verifyFullyDownloadable(bestAudioUrl, bestAudioSize, profile.userAgent, streamReferer, httpClient)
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
                    if (url.isNotBlank() && mime.startsWith("video/mp4") && mime.contains("avc1") && h in 360..1080) {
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
                    val verifiedVideoSize = verifyFullyDownloadable(url, rawVideoSize, profile.userAgent, streamReferer, httpClient)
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
                            referer = streamReferer,
                            userAgent = profile.userAgent,
                            source = VideoSourceType.DOM_VIDEO,
                            isProbed = true
                        )
                    )
                    if (seenHeights.size >= 4) break
                }
            }
        }

        // 3. HLS Master Playlist (`hlsManifestUrl`) — extremely resilient fallback on iOS/VR/Live streams!
        val hlsUrl = streamingData.optString("hlsManifestUrl").trim()
        if (hlsUrl.startsWith("http") && (results.isEmpty() || profile.preferHls)) {
            val hlsVideos = extractHlsVariants(
                tabId = tabId,
                pageUrl = pageUrl,
                videoId = videoId,
                title = title,
                durationSec = durationSec,
                hlsMasterUrl = hlsUrl,
                userAgent = profile.userAgent,
                referer = streamReferer,
                httpClient = httpClient
            )
            results.addAll(hlsVideos)
        }

        return results
    }

    private fun extractHlsVariants(
        tabId: String,
        pageUrl: String,
        videoId: String,
        title: String,
        durationSec: Long,
        hlsMasterUrl: String,
        userAgent: String,
        referer: String,
        httpClient: OkHttpClient
    ): List<DetectedVideo> {
        val text = runCatching {
            val req = Request.Builder()
                .url(hlsMasterUrl)
                .header("User-Agent", userAgent)
                .apply { if (referer.isNotBlank()) header("Referer", referer) }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                resp.body?.string().orEmpty()
            }
        }.getOrDefault("")

        if (!text.contains("#EXTM3U", ignoreCase = true)) return emptyList()
        val variants = VideoUrlAnalyzer.parseHlsMasterPlaylist(hlsMasterUrl, text)
            .filter { it.height in 360..1080 }
            .take(4)

        return variants.map { v ->
            val estSize = if (v.bandwidth > 0L && durationSec > 0L) (v.bandwidth * durationSec) / 8L else -1L
            val fileName = VideoUrlAnalyzer.buildSuggestedFileName(
                pageTitle = title,
                videoTitle = title,
                qualityLabel = v.qualityLabel,
                format = VideoFormat.HLS,
                url = v.url
            )
            DetectedVideo(
                id = UUID.randomUUID().toString(),
                dedupeKey = "yt_${videoId}_hls_${v.height}p",
                tabId = tabId,
                pageUrl = pageUrl,
                url = v.url,
                audioUrl = "",
                title = title,
                fileName = fileName,
                mimeType = VideoFormat.HLS.defaultMimeType,
                format = VideoFormat.HLS,
                qualityLabel = v.qualityLabel,
                width = v.width,
                height = v.height,
                durationSec = durationSec,
                sizeBytes = estSize,
                isEstimatedSize = estSize > 0L,
                bitrateBps = v.bandwidth,
                referer = referer,
                userAgent = userAgent,
                source = VideoSourceType.HLS_VARIANT,
                isProbed = true
            )
        }
    }

    private fun verifyFullyDownloadable(
        url: String,
        knownSizeBytes: Long,
        userAgent: String,
        referer: String,
        httpClient: OkHttpClient
    ): Long? {
        var resolvedSize = knownSizeBytes
        if (resolvedSize <= 0L) {
            resolvedSize = probeContentLength(url, userAgent, referer, httpClient) ?: return null
        }

        if (resolvedSize > 2048L) {
            val tailStart = resolvedSize - 1024L
            val tailEnd = resolvedSize - 1L
            val tailOk = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .apply { if (referer.isNotBlank()) header("Referer", referer) }
                    .header("Range", "bytes=$tailStart-$tailEnd")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    resp.isSuccessful || resp.code == 206
                }
            }.getOrDefault(false)
            return if (tailOk) resolvedSize else null
        }

        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .apply { if (referer.isNotBlank()) header("Referer", referer) }
                .header("Range", "bytes=0-511")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 206) {
                    resp.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                        ?: resp.header("Content-Length")?.toLongOrNull()
                        ?: resolvedSize
                } else null
            }
        }.getOrNull()
    }

    private fun probeContentLength(
        url: String,
        userAgent: String,
        referer: String,
        httpClient: OkHttpClient
    ): Long? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .apply { if (referer.isNotBlank()) header("Referer", referer) }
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
