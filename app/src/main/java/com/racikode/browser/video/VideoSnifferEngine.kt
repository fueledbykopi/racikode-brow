package com.racikode.browser.video

import android.webkit.CookieManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Multi-layer Webpage Video Grabber & Sniffer Engine.
 * Combines WebView network request sniffing, DOM/JS runtime scanning,
 * strict binary/content-type validation, exact & estimated video size probing,
 * and HLS (.m3u8) master-playlist variant expansion.
 */
class VideoSnifferEngine(
    private val dns: Dns = Dns.SYSTEM,
    private val baseHttpClient: OkHttpClient? = null
) {
    companion object {
        // Direct video files smaller than 120 KB are almost always error pages, init stubs, or hover previews
        private const val MIN_DIRECT_VIDEO_BYTES = 120L * 1024L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val probeSemaphore = Semaphore(4)

    private val tabVideos = ConcurrentHashMap<String, ConcurrentHashMap<String, DetectedVideo>>()
    private val tabPageBaseUrls = ConcurrentHashMap<String, String>()
    private val tabYoutubeVideoIds = ConcurrentHashMap<String, String>()
    private val tabYoutubeAudioFallbacks = ConcurrentHashMap<String, String>()
    private val probedKeys = ConcurrentHashMap<String, MutableSet<String>>()
    private val expandedMasterPlaylists = ConcurrentHashMap<String, MutableSet<String>>()

    private val _detectedVideosByTab = MutableStateFlow<Map<String, List<DetectedVideo>>>(emptyMap())
    val detectedVideosByTab: StateFlow<Map<String, List<DetectedVideo>>> = _detectedVideosByTab.asStateFlow()

    private val _scanningTabs = MutableStateFlow<Set<String>>(emptySet())
    val scanningTabs: StateFlow<Set<String>> = _scanningTabs.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        (baseHttpClient?.newBuilder() ?: OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(6, 2, TimeUnit.MINUTES))
            .dns(dns))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun trimMemory() {
        runCatching { httpClient.connectionPool.evictAll() }
    }

    fun getVideosForTab(tabId: String): List<DetectedVideo> {
        return _detectedVideosByTab.value[tabId].orEmpty()
    }

    fun onPageNavigated(tabId: String, newUrl: String) {
        val normalized = normalizePageBase(newUrl)
        val previous = tabPageBaseUrls[tabId]
        if (normalized.isEmpty()) {
            clearTab(tabId)
            return
        }
        if (previous != null && previous != normalized) {
            clearTab(tabId)
        }
        tabPageBaseUrls[tabId] = normalized
        triggerYouTubeExtractionIfApplicable(tabId, newUrl)
    }

    fun triggerYouTubeExtractionIfApplicable(tabId: String, pageUrl: String, forceRefresh: Boolean = false) {
        val ytId = YouTubeVideoExtractor.extractVideoId(pageUrl) ?: return
        val prevYtId = tabYoutubeVideoIds[tabId]
        val hasInnerTubeStreams = tabVideos[tabId]?.keys?.any { it.startsWith("yt_${ytId}_") } == true
        if (!forceRefresh && prevYtId == ytId && hasInnerTubeStreams) return
        if (prevYtId != null && prevYtId != ytId) {
            clearTab(tabId)
            tabPageBaseUrls[tabId] = normalizePageBase(pageUrl)
        }
        tabYoutubeVideoIds[tabId] = ytId
        markTabScanning(tabId, true)
        scope.launch {
            runCatching {
                val streams = YouTubeVideoExtractor.extractStreams(tabId, pageUrl, httpClient)
                if (streams.isNotEmpty() && tabYoutubeVideoIds[tabId] == ytId) {
                    val map = tabVideos.computeIfAbsent(tabId) { ConcurrentHashMap() }
                    // Replace lower-reliability sniffed fallbacks with verified InnerTube streams
                    map.keys.removeIf { !it.startsWith("yt_${ytId}_") }
                    streams.forEach { map[it.dedupeKey] = it }
                    publishTab(tabId)
                }
            }
            markTabScanning(tabId, false)
        }
    }

    fun clearTab(tabId: String) {
        tabVideos.remove(tabId)
        tabPageBaseUrls.remove(tabId)
        tabYoutubeVideoIds.remove(tabId)
        tabYoutubeAudioFallbacks.remove(tabId)
        probedKeys.remove(tabId)
        expandedMasterPlaylists.remove(tabId)
        _scanningTabs.update { it - tabId }
        _detectedVideosByTab.update { it - tabId }
    }

    fun markTabScanning(tabId: String, scanning: Boolean) {
        _scanningTabs.update { current ->
            if (scanning) current + tabId else current - tabId
        }
    }

    fun onNetworkRequest(
        tabId: String,
        pageUrl: String,
        pageTitle: String,
        requestUrl: String,
        acceptHeader: String?,
        referer: String?,
        userAgent: String?
    ) {
        if (YouTubeVideoExtractor.isYouTubeDomain(pageUrl)) {
            triggerYouTubeExtractionIfApplicable(tabId, pageUrl)
            val lowerReq = requestUrl.lowercase()
            if (!lowerReq.contains("googlevideo.com/videoplayback")) {
                return
            }
            if (lowerReq.contains("ump=1") || lowerReq.contains("sabr=1")) {
                return
            }
            val cleaned = VideoUrlAnalyzer.cleanDownloadUrl(requestUrl)
            // Capture YouTube adaptive audio track to pair automatically with live WebView video stream fallback
            if (lowerReq.contains("mime=audio") || lowerReq.contains("mime%3daudio")) {
                if (lowerReq.contains("audio/mp4") || lowerReq.contains("audio%2fmp4") || !tabYoutubeAudioFallbacks.containsKey(tabId)) {
                    tabYoutubeAudioFallbacks[tabId] = cleaned
                    tabVideos[tabId]?.values?.forEach { existing ->
                        if (existing.audioUrl.isBlank() && existing.source == VideoSourceType.NETWORK_SNIFF &&
                            existing.url.contains("googlevideo.com", ignoreCase = true)
                        ) {
                            updateCandidate(tabId, existing.dedupeKey) { it.copy(audioUrl = cleaned) }
                        }
                    }
                }
                return
            }
            val ytId = YouTubeVideoExtractor.extractVideoId(pageUrl)
            val hasInnerTube = ytId != null && tabVideos[tabId]?.keys?.any { it.startsWith("yt_${ytId}_") } == true
            if (hasInnerTube) {
                return
            }
        }

        if (!VideoUrlAnalyzer.isCandidateVideoRequest(requestUrl, acceptHeader)) return

        val cleanedUrl = VideoUrlAnalyzer.cleanDownloadUrl(requestUrl)
        val format = VideoUrlAnalyzer.inferFormat(cleanedUrl)
        val dedupeKey = VideoUrlAnalyzer.normalizeDedupeKey(cleanedUrl)
        if (expandedMasterPlaylists[tabId]?.contains(dedupeKey) == true) return

        val quality = VideoUrlAnalyzer.inferQualityLabel(cleanedUrl)
        val cleanTitle = pageTitle.trim().ifBlank { "Web Video" }
        val fileName = VideoUrlAnalyzer.buildSuggestedFileName(
            pageTitle = cleanTitle,
            videoTitle = "",
            qualityLabel = quality,
            format = format,
            url = cleanedUrl
        )
        val pairedYtAudio = if (cleanedUrl.contains("googlevideo.com", ignoreCase = true)) {
            tabYoutubeAudioFallbacks[tabId].orEmpty()
        } else ""

        val candidate = DetectedVideo(
            id = UUID.randomUUID().toString(),
            dedupeKey = dedupeKey,
            tabId = tabId,
            pageUrl = pageUrl,
            url = cleanedUrl,
            audioUrl = pairedYtAudio,
            title = cleanTitle,
            fileName = fileName,
            mimeType = format.defaultMimeType,
            format = format,
            qualityLabel = quality,
            referer = referer?.takeIf { it.isNotBlank() } ?: pageUrl,
            userAgent = userAgent.orEmpty(),
            source = VideoSourceType.NETWORK_SNIFF
        )

        val shouldProbe = upsertCandidate(tabId, candidate)
        if (shouldProbe) {
            scheduleProbe(tabId, candidate)
        }
    }

    fun onDomVideosDiscovered(
        tabId: String,
        pageUrl: String,
        pageTitle: String,
        jsonPayload: String,
        userAgent: String
    ) {
        if (YouTubeVideoExtractor.isYouTubeWatchUrl(pageUrl)) {
            triggerYouTubeExtractionIfApplicable(tabId, pageUrl)
        }
        if (jsonPayload.isBlank() || jsonPayload.trim() == "[]") {
            if (!YouTubeVideoExtractor.isYouTubeWatchUrl(pageUrl)) {
                markTabScanning(tabId, false)
            }
            return
        }
        scope.launch {
            runCatching {
                val arr = JSONArray(jsonPayload)
                val toProbe = mutableListOf<DetectedVideo>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rawUrl = obj.optString("url").trim()
                    if (rawUrl.isBlank()) continue
                    val resolvedUrl = VideoUrlAnalyzer.cleanDownloadUrl(
                        VideoUrlAnalyzer.resolveRelativeUrl(pageUrl, rawUrl)
                    )
                    if (!resolvedUrl.startsWith("http://", ignoreCase = true) &&
                        !resolvedUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        continue
                    }

                    val mimeHint = obj.optString("mimeType").trim().takeIf { it.isNotBlank() }
                    val sourceStr = obj.optString("source").trim().lowercase()
                    val pairedAudio = obj.optString("audioUrl").trim()
                        .takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                        .orEmpty()

                    // Strict validation: even DOM/meta URLs must pass candidate filter (blocks HTML embed players!)
                    val isDirectVideoTag = sourceStr == "dom" || sourceStr == "yt_live"
                    val passesFilter = VideoUrlAnalyzer.isCandidateVideoRequest(resolvedUrl, mimeHint = mimeHint)
                    if (!passesFilter && !isDirectVideoTag) continue
                    // Even for <video src=...>, reject known non-video embed/HTML URLs
                    if (isDirectVideoTag && VideoUrlAnalyzer.isRejectedContentType(mimeHint)) continue

                    val format = VideoUrlAnalyzer.inferFormat(resolvedUrl, mimeHint)
                    val dedupeKey = VideoUrlAnalyzer.normalizeDedupeKey(resolvedUrl)
                    if (expandedMasterPlaylists[tabId]?.contains(dedupeKey) == true) continue

                    val width = obj.optInt("width", 0).coerceAtLeast(0)
                    val height = obj.optInt("height", 0).coerceAtLeast(0)
                    val durationSec = obj.optLong("durationSec", 0L).coerceAtLeast(0L)
                    val posterUrl = obj.optString("poster").trim()
                        .takeIf { it.isNotBlank() }
                        ?.let { VideoUrlAnalyzer.resolveRelativeUrl(pageUrl, it) }
                        .orEmpty()
                    val videoTitle = obj.optString("title").trim()
                    val explicitQuality = obj.optString("quality").trim()
                    val quality = VideoUrlAnalyzer.inferQualityLabel(
                        url = resolvedUrl,
                        width = width,
                        height = height,
                        explicitLabel = explicitQuality
                    )
                    val effectiveTitle = videoTitle.ifBlank { pageTitle.trim().ifBlank { "Web Video" } }
                    val fileName = VideoUrlAnalyzer.buildSuggestedFileName(
                        pageTitle = pageTitle,
                        videoTitle = videoTitle,
                        qualityLabel = quality,
                        format = format,
                        url = resolvedUrl
                    )

                    val sourceType = when (sourceStr) {
                        "dom", "yt_live" -> VideoSourceType.DOM_VIDEO
                        "meta" -> VideoSourceType.META_TAG
                        "link" -> VideoSourceType.DIRECT_LINK
                        else -> VideoSourceType.NETWORK_SNIFF
                    }

                    val candidate = DetectedVideo(
                        id = UUID.randomUUID().toString(),
                        dedupeKey = dedupeKey,
                        tabId = tabId,
                        pageUrl = pageUrl,
                        url = resolvedUrl,
                        audioUrl = pairedAudio,
                        title = effectiveTitle,
                        fileName = fileName,
                        mimeType = mimeHint ?: format.defaultMimeType,
                        format = format,
                        qualityLabel = quality,
                        width = width,
                        height = height,
                        durationSec = durationSec,
                        posterUrl = posterUrl,
                        referer = pageUrl,
                        userAgent = userAgent,
                        source = sourceType
                    )

                    if (upsertCandidate(tabId, candidate)) {
                        toProbe.add(candidate)
                    }
                }
                toProbe.forEach { scheduleProbe(tabId, it) }
            }
            markTabScanning(tabId, false)
        }
    }

    fun probeTabVideos(tabId: String) {
        val current = tabVideos[tabId]?.values?.toList().orEmpty()
        current.filter { !it.isProbed || it.sizeBytes <= 0L }.forEach { video ->
            probedKeys[tabId]?.remove(video.dedupeKey)
            scheduleProbe(tabId, video)
        }
    }

    private fun upsertCandidate(tabId: String, incoming: DetectedVideo): Boolean {
        val map = tabVideos.computeIfAbsent(tabId) { ConcurrentHashMap() }
        if (map.size >= 36 && !map.containsKey(incoming.dedupeKey)) {
            val oldestKey = map.values.minByOrNull { it.detectedAt }?.dedupeKey
            if (oldestKey != null) map.remove(oldestKey)
        }

        val existing = map[incoming.dedupeKey]
        if (existing == null) {
            map[incoming.dedupeKey] = incoming
            publishTab(tabId)
            return true
        }

        val mergedWidth = maxOf(existing.width, incoming.width)
        val mergedHeight = maxOf(existing.height, incoming.height)
        val mergedDuration = if (existing.durationSec > 0L) existing.durationSec else incoming.durationSec
        val mergedPoster = existing.posterUrl.ifBlank { incoming.posterUrl }
        val mergedQuality = existing.qualityLabel.ifBlank { incoming.qualityLabel }
            .ifBlank { VideoUrlAnalyzer.inferQualityLabel(existing.url, mergedWidth, mergedHeight) }
        val mergedTitle = if (existing.title == "Web Video" && incoming.title != "Web Video") {
            incoming.title
        } else {
            existing.title
        }
        val mergedFormat = if (existing.format == VideoFormat.OTHER && incoming.format != VideoFormat.OTHER) {
            incoming.format
        } else {
            existing.format
        }
        val mergedFileName = VideoUrlAnalyzer.buildSuggestedFileName(
            pageTitle = mergedTitle,
            videoTitle = mergedTitle,
            qualityLabel = mergedQuality,
            format = mergedFormat,
            url = existing.url
        )

        val merged = existing.copy(
            title = mergedTitle,
            fileName = mergedFileName,
            format = mergedFormat,
            qualityLabel = mergedQuality,
            width = mergedWidth,
            height = mergedHeight,
            durationSec = mergedDuration,
            posterUrl = mergedPoster,
            referer = existing.referer.ifBlank { incoming.referer },
            userAgent = existing.userAgent.ifBlank { incoming.userAgent }
        )

        if (merged != existing) {
            map[incoming.dedupeKey] = merged
            publishTab(tabId)
        }
        return !merged.isProbed
    }

    private fun scheduleProbe(tabId: String, candidate: DetectedVideo) {
        val tabProbed = probedKeys.computeIfAbsent(tabId) { ConcurrentHashMap.newKeySet() }
        if (!tabProbed.add(candidate.dedupeKey)) return

        scope.launch {
            probeSemaphore.withPermit {
                runCatching {
                    if (candidate.format == VideoFormat.HLS) {
                        probeHlsPlaylist(tabId, candidate)
                    } else {
                        probeDirectVideo(tabId, candidate)
                    }
                }
            }
        }
    }

    private fun probeHlsPlaylist(tabId: String, candidate: DetectedVideo) {
        executeWithFallback(candidate.url, candidate.referer, candidate.userAgent).use { resp ->
            if (resp == null || !resp.isSuccessful) {
                if (resp != null && (resp.code == 404 || resp.code == 410)) {
                    removeCandidate(tabId, candidate.dedupeKey)
                } else {
                    updateCandidate(tabId, candidate.dedupeKey) { it.copy(isProbed = true) }
                }
                return
            }
            val body = resp.body ?: return
            val text = body.source().use { src ->
                src.request(512 * 1024L)
                src.buffer.clone().readUtf8()
            }
            if (!text.contains("#EXTM3U", ignoreCase = true)) {
                removeCandidate(tabId, candidate.dedupeKey)
                return
            }

            val variants = VideoUrlAnalyzer.parseHlsMasterPlaylist(candidate.url, text)
            if (variants.isNotEmpty()) {
                val expandedSet = expandedMasterPlaylists.computeIfAbsent(tabId) { ConcurrentHashMap.newKeySet() }
                expandedSet.add(candidate.dedupeKey)

                val map = tabVideos[tabId] ?: return
                map.remove(candidate.dedupeKey)
                val topVariants = variants.take(6)
                val createdVariants = mutableListOf<DetectedVideo>()
                topVariants.forEach { variant ->
                    val vKey = VideoUrlAnalyzer.normalizeDedupeKey(variant.url)
                    val vFileName = VideoUrlAnalyzer.buildSuggestedFileName(
                        pageTitle = candidate.title,
                        videoTitle = candidate.title,
                        qualityLabel = variant.qualityLabel,
                        format = VideoFormat.HLS,
                        url = variant.url
                    )
                    val estFromDuration = if (variant.bandwidth > 0L && candidate.durationSec > 0L) {
                        (variant.bandwidth * candidate.durationSec) / 8L
                    } else -1L
                    val existing = map[vKey]
                    val variantVideo = (existing ?: candidate).copy(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        dedupeKey = vKey,
                        url = variant.url,
                        fileName = vFileName,
                        mimeType = VideoFormat.HLS.defaultMimeType,
                        format = VideoFormat.HLS,
                        qualityLabel = variant.qualityLabel,
                        width = if (variant.width > 0) variant.width else existing?.width ?: 0,
                        height = if (variant.height > 0) variant.height else existing?.height ?: 0,
                        bitrateBps = variant.bandwidth,
                        sizeBytes = if (estFromDuration > 0L) estFromDuration else existing?.sizeBytes ?: -1L,
                        isEstimatedSize = estFromDuration > 0L,
                        source = VideoSourceType.HLS_VARIANT,
                        isProbed = false
                    )
                    map[vKey] = variantVideo
                    createdVariants.add(variantVideo)
                }
                publishTab(tabId)

                // Probe top variants in background so every HLS quality shows exact/estimated file size & duration
                createdVariants.forEach { v ->
                    scheduleProbe(tabId, v)
                }
                return
            }

            // Media playlist -> validate video track, duration, DRM, and estimate total size!
            val media = VideoUrlAnalyzer.parseHlsMediaPlaylist(candidate.url, text)
            if (media.segments.isEmpty() || media.isNonVideoTrack) {
                removeCandidate(tabId, candidate.dedupeKey)
                return
            }

            val isDrm = media.keyInfo?.isUnsupportedDrm == true
            val durationSec = media.totalDurationSec.toLong().coerceAtLeast(candidate.durationSec)

            // Calculate size: 1) exact BYTERANGE sum, 2) bandwidth * duration, 3) first-segment HEAD * count
            val exactByteRangeSum = if (media.segmentEntries.all { it.hasByteRange }) {
                media.segmentEntries.sumOf { it.byteRangeLength } + media.initMapByteRangeLength.coerceAtLeast(0L)
            } else -1L

            val estimatedBytes: Long
            val isEstimated: Boolean
            if (exactByteRangeSum > 0L) {
                estimatedBytes = exactByteRangeSum
                isEstimated = false
            } else {
                val segProbeSize = probeSingleSegmentSize(media.segments.first(), candidate.referer, candidate.userAgent)
                if (segProbeSize > 0L) {
                    estimatedBytes = segProbeSize * media.segments.size
                    isEstimated = true
                } else if (candidate.bitrateBps > 0L && durationSec > 0L) {
                    estimatedBytes = (candidate.bitrateBps * durationSec) / 8L
                    isEstimated = true
                } else {
                    estimatedBytes = candidate.sizeBytes
                    isEstimated = candidate.isEstimatedSize
                }
            }

            updateCandidate(tabId, candidate.dedupeKey) { cur ->
                cur.copy(
                    durationSec = durationSec,
                    sizeBytes = estimatedBytes,
                    isEstimatedSize = isEstimated,
                    isDrmProtected = isDrm,
                    isProbed = true
                )
            }
        }
    }

    private fun probeSingleSegmentSize(segmentUrl: String, referer: String, userAgent: String): Long {
        return runCatching {
            val req = buildRequest(segmentUrl, referer, userAgent, includeOrigin = true).head().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.header("Content-Length")?.toLongOrNull() ?: -1L
                } else -1L
            }
        }.getOrDefault(-1L)
    }

    private fun probeDirectVideo(tabId: String, candidate: DetectedVideo) {
        // Fetch first 512 bytes via Range GET: gives us BOTH exact total file size AND magic bytes!
        var totalSize = -1L
        var contentType = ""
        var sampleBytes = ByteArray(0)
        var httpCode = -1

        executeWithFallback(
            url = candidate.url,
            referer = candidate.referer,
            userAgent = candidate.userAgent,
            rangeHeader = "bytes=0-511"
        )?.use { resp ->
            httpCode = resp.code
            if (resp.isSuccessful || resp.code == 206) {
                val contentRange = resp.header("Content-Range") // bytes 0-511/45000000
                totalSize = contentRange?.substringAfterLast('/')?.toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()
                    ?: -1L
                contentType = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                sampleBytes = runCatching {
                    val src = resp.body?.source()
                    if (src != null) {
                        src.request(512L)
                        val count = minOf(src.buffer.size, 512L).toInt()
                        if (count > 0) src.buffer.clone().readByteArray(count.toLong()) else ByteArray(0)
                    } else ByteArray(0)
                }.getOrDefault(ByteArray(0))
            }
        }

        // Fallback to HEAD if Range 0-511 was rejected
        if (httpCode !in 200..299 && httpCode != 206) {
            runCatching {
                val headReq = buildRequest(candidate.url, candidate.referer, candidate.userAgent, includeOrigin = false)
                    .head()
                    .build()
                httpClient.newCall(headReq).execute().use { resp ->
                    httpCode = resp.code
                    if (resp.isSuccessful) {
                        totalSize = resp.header("Content-Length")?.toLongOrNull() ?: totalSize
                        contentType = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                    }
                }
            }
        }

        // Only delete confirmed 404/410 dead links; keep live WebView videos even if background probe got 403/405
        if (httpCode == 404 || httpCode == 410) {
            removeCandidate(tabId, candidate.dedupeKey)
            return
        }
        if (httpCode !in 200..299 && httpCode != 206) {
            updateCandidate(tabId, candidate.dedupeKey) { it.copy(isProbed = true) }
            return
        }

        // Reject HTML, JSON, XML, images, audio-only, JS, CSS, VTT
        if (VideoUrlAnalyzer.isRejectedContentType(contentType)) {
            removeCandidate(tabId, candidate.dedupeKey)
            return
        }

        // Inspect actual bytes: if it's an HLS playlist (#EXTM3U), switch to HLS probe!
        if (sampleBytes.isNotEmpty()) {
            val headText = String(sampleBytes, Charsets.UTF_8).trimStart()
            if (headText.startsWith("#EXTM3U", ignoreCase = true)) {
                val asHls = candidate.copy(format = VideoFormat.HLS, mimeType = VideoFormat.HLS.defaultMimeType)
                updateCandidate(tabId, candidate.dedupeKey) { asHls }
                probeHlsPlaylist(tabId, asHls)
                return
            }
            if (VideoUrlAnalyzer.looksLikeHtmlOrErrorText(sampleBytes, sampleBytes.size)) {
                removeCandidate(tabId, candidate.dedupeKey)
                return
            }
        }

        val inferredFormat = if (contentType.isNotBlank()) {
            VideoUrlAnalyzer.inferFormat(candidate.url, contentType)
        } else {
            candidate.format
        }

        if (inferredFormat == VideoFormat.HLS && candidate.format != VideoFormat.HLS) {
            val asHls = candidate.copy(format = VideoFormat.HLS, mimeType = VideoFormat.HLS.defaultMimeType)
            updateCandidate(tabId, candidate.dedupeKey) { asHls }
            probeHlsPlaylist(tabId, asHls)
            return
        }

        // Drop tiny non-video stubs/previews/error files (< 120 KB)
        if (totalSize in 1L until MIN_DIRECT_VIDEO_BYTES) {
            removeCandidate(tabId, candidate.dedupeKey)
            return
        }

        updateCandidate(tabId, candidate.dedupeKey) { cur ->
            val updatedFileName = VideoUrlAnalyzer.buildSuggestedFileName(
                pageTitle = cur.title,
                videoTitle = cur.title,
                qualityLabel = cur.qualityLabel,
                format = inferredFormat,
                url = cur.url
            )
            cur.copy(
                format = inferredFormat,
                mimeType = contentType.ifBlank { inferredFormat.defaultMimeType },
                fileName = updatedFileName,
                sizeBytes = if (totalSize > 0L) totalSize else cur.sizeBytes,
                isEstimatedSize = false,
                isProbed = true
            )
        }
    }

    private fun executeWithFallback(
        url: String,
        referer: String,
        userAgent: String,
        rangeHeader: String? = null
    ): Response? {
        val firstResp = runCatching {
            val firstReq = buildRequest(url, referer, userAgent, includeOrigin = true).apply {
                if (!rangeHeader.isNullOrBlank()) header("Range", rangeHeader)
            }.build()
            httpClient.newCall(firstReq).execute()
        }.getOrNull()
        if (firstResp != null && firstResp.code != 403) {
            return firstResp
        }
        firstResp?.close()

        // Retry without Origin header (some video CDNs reject unexpected Origin on GET)
        return runCatching {
            val retryReq = buildRequest(url, referer, userAgent, includeOrigin = false).apply {
                if (!rangeHeader.isNullOrBlank()) header("Range", rangeHeader)
            }.build()
            httpClient.newCall(retryReq).execute()
        }.getOrNull()
    }

    private fun buildRequest(
        url: String,
        referer: String,
        userAgent: String,
        includeOrigin: Boolean
    ): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
        if (userAgent.isNotBlank()) {
            runCatching { builder.header("User-Agent", userAgent) }
        }
        val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true)
        if (!isGoogleVideo) {
            builder.header("Sec-Fetch-Dest", "video")
            builder.header("Sec-Fetch-Mode", "no-cors")
            if (referer.isNotBlank()) {
                runCatching { builder.header("Referer", referer) }
                if (includeOrigin) {
                    val origin = VideoUrlAnalyzer.extractOrigin(referer)
                    if (origin.isNotBlank()) {
                        runCatching { builder.header("Origin", origin) }
                    }
                }
            }
            val cookie = runCatching {
                val cm = CookieManager.getInstance()
                cm.getCookie(url)?.takeIf { it.isNotBlank() }
                    ?: referer.takeIf { it.isNotBlank() }?.let { cm.getCookie(it) }
            }.getOrNull()
            if (!cookie.isNullOrBlank()) {
                runCatching { builder.header("Cookie", cookie) }
            }
        }
        return builder
    }

    private fun updateCandidate(
        tabId: String,
        dedupeKey: String,
        transform: (DetectedVideo) -> DetectedVideo
    ) {
        val map = tabVideos[tabId] ?: return
        val existing = map[dedupeKey] ?: return
        map[dedupeKey] = transform(existing)
        publishTab(tabId)
    }

    private fun removeCandidate(tabId: String, dedupeKey: String) {
        val map = tabVideos[tabId] ?: return
        if (map.remove(dedupeKey) != null) {
            publishTab(tabId)
        }
    }

    private fun publishTab(tabId: String) {
        val list = tabVideos[tabId]?.values?.toList().orEmpty()
        val ranked = VideoUrlAnalyzer.rankAndRecommend(list)
        _detectedVideosByTab.update { current ->
            if (ranked.isEmpty()) current - tabId else current + (tabId to ranked)
        }
    }

    private fun normalizePageBase(url: String): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return ""
        }
        return trimmed.substringBefore('#')
    }
}
