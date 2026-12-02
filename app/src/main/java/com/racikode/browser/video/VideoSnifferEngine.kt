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
import org.json.JSONArray
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Multi-layer Webpage Video Grabber & Sniffer Engine.
 * Combines WebView network request sniffing, DOM/JS runtime scanning,
 * remote HEAD/Range metadata probing, and HLS (.m3u8) master-playlist variant expansion.
 */
class VideoSnifferEngine(
    private val dns: Dns = Dns.SYSTEM
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val probeSemaphore = Semaphore(4)

    private val tabVideos = ConcurrentHashMap<String, ConcurrentHashMap<String, DetectedVideo>>()
    private val tabPageBaseUrls = ConcurrentHashMap<String, String>()
    private val probedKeys = ConcurrentHashMap<String, MutableSet<String>>()
    private val expandedMasterPlaylists = ConcurrentHashMap<String, MutableSet<String>>()

    private val _detectedVideosByTab = MutableStateFlow<Map<String, List<DetectedVideo>>>(emptyMap())
    val detectedVideosByTab: StateFlow<Map<String, List<DetectedVideo>>> = _detectedVideosByTab.asStateFlow()

    private val _scanningTabs = MutableStateFlow<Set<String>>(emptySet())
    val scanningTabs: StateFlow<Set<String>> = _scanningTabs.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(8, 3, TimeUnit.MINUTES))
            .dns(dns)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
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
    }

    fun clearTab(tabId: String) {
        tabVideos.remove(tabId)
        tabPageBaseUrls.remove(tabId)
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

    /**
     * Called from WebViewClient.shouldInterceptRequest on any non-blocked network request.
     * Fast & non-blocking: immediately filters, records candidate, and probes asynchronously.
     */
    fun onNetworkRequest(
        tabId: String,
        pageUrl: String,
        pageTitle: String,
        requestUrl: String,
        acceptHeader: String?,
        referer: String?,
        userAgent: String?
    ) {
        if (!VideoUrlAnalyzer.isCandidateVideoRequest(requestUrl, acceptHeader)) return

        val cleanedUrl = VideoUrlAnalyzer.cleanDownloadUrl(requestUrl)
        val format = VideoUrlAnalyzer.inferFormat(cleanedUrl)
        val dedupeKey = VideoUrlAnalyzer.normalizeDedupeKey(cleanedUrl)
        val expandedSet = expandedMasterPlaylists[tabId]
        if (expandedSet != null && expandedSet.contains(dedupeKey)) {
            return
        }

        val quality = VideoUrlAnalyzer.inferQualityLabel(cleanedUrl)
        val cleanTitle = pageTitle.trim().ifBlank { "Web Video" }
        val fileName = VideoUrlAnalyzer.buildSuggestedFileName(
            pageTitle = cleanTitle,
            videoTitle = "",
            qualityLabel = quality,
            format = format,
            url = cleanedUrl
        )

        val candidate = DetectedVideo(
            id = UUID.randomUUID().toString(),
            dedupeKey = dedupeKey,
            tabId = tabId,
            pageUrl = pageUrl,
            url = cleanedUrl,
            title = cleanTitle,
            fileName = fileName,
            mimeType = format.defaultMimeType,
            format = format,
            qualityLabel = quality,
            referer = referer?.takeIf { it.isNotBlank() } ?: pageUrl,
            userAgent = userAgent.orEmpty(),
            source = VideoSourceType.NETWORK_SNIFF
        )

        val addedOrUpdated = upsertCandidate(tabId, candidate)
        if (addedOrUpdated) {
            scheduleProbe(tabId, candidate)
        }
    }

    /**
     * Called from JavaScript VideoSnifferBridge with JSON array of videos discovered
     * from <video>, <source>, og:video, JSON-LD, fetch/XHR hooks, and direct links.
     */
    fun onDomVideosDiscovered(
        tabId: String,
        pageUrl: String,
        pageTitle: String,
        jsonPayload: String,
        userAgent: String
    ) {
        if (jsonPayload.isBlank()) return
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
                    val mimeHint = obj.optString("mimeType").trim().takeIf { it.isNotBlank() }
                    val sourceStr = obj.optString("source").trim().lowercase()
                    val isDomTag = sourceStr == "dom" || sourceStr == "meta"

                    if (!isDomTag && !VideoUrlAnalyzer.isCandidateVideoRequest(resolvedUrl, mimeHint = mimeHint)) {
                        continue
                    }
                    if (!resolvedUrl.startsWith("http://", ignoreCase = true) &&
                        !resolvedUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        continue
                    }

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
                        "dom" -> VideoSourceType.DOM_VIDEO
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
        current.filter { !it.isProbed }.forEach { scheduleProbe(tabId, it) }
    }

    private fun upsertCandidate(tabId: String, incoming: DetectedVideo): Boolean {
        val map = tabVideos.computeIfAbsent(tabId) { ConcurrentHashMap() }
        // Cap per-tab candidates to avoid runaway memory on infinite-scroll video feeds
        if (map.size >= 40 && !map.containsKey(incoming.dedupeKey)) {
            val oldestKey = map.values.minByOrNull { it.detectedAt }?.dedupeKey
            if (oldestKey != null) map.remove(oldestKey)
        }

        val existing = map[incoming.dedupeKey]
        if (existing == null) {
            map[incoming.dedupeKey] = incoming
            publishTab(tabId)
            return true
        }

        // Merge richer metadata (e.g., DOM poster/duration/resolution combined with network probe size)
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
        val req = buildRequest(candidate.url, candidate.referer, candidate.userAgent).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val body = resp.body ?: return
            // Read up to 512 KB of playlist text safely
            val text = body.source().use { src ->
                src.request(512 * 1024L)
                src.buffer.clone().readUtf8()
            }
            if (!text.contains("#EXTM3U", ignoreCase = true)) {
                // Not actually an M3U8 playlist — remove if it's HTML
                val ct = resp.header("Content-Type")?.lowercase().orEmpty()
                if (ct.contains("text/html") || ct.contains("application/json")) {
                    removeCandidate(tabId, candidate.dedupeKey)
                }
                return
            }

            val variants = VideoUrlAnalyzer.parseHlsMasterPlaylist(candidate.url, text)
            if (variants.isNotEmpty()) {
                // Master playlist -> expand into individual selectable quality streams!
                val expandedSet = expandedMasterPlaylists.computeIfAbsent(tabId) { ConcurrentHashMap.newKeySet() }
                expandedSet.add(candidate.dedupeKey)

                val map = tabVideos[tabId] ?: return
                map.remove(candidate.dedupeKey)
                variants.take(8).forEach { variant ->
                    val vKey = VideoUrlAnalyzer.normalizeDedupeKey(variant.url)
                    val vFileName = VideoUrlAnalyzer.buildSuggestedFileName(
                        pageTitle = candidate.title,
                        videoTitle = candidate.title,
                        qualityLabel = variant.qualityLabel,
                        format = VideoFormat.HLS,
                        url = variant.url
                    )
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
                        source = VideoSourceType.HLS_VARIANT,
                        isProbed = true
                    )
                    map[vKey] = variantVideo
                }
                publishTab(tabId)
                return
            }

            // Media playlist -> inspect duration and DRM/encryption status
            val media = VideoUrlAnalyzer.parseHlsMediaPlaylist(candidate.url, text)
            val isDrm = media.keyInfo?.isUnsupportedDrm == true
            val durationSec = media.totalDurationSec.toLong().coerceAtLeast(candidate.durationSec)
            updateCandidate(tabId, candidate.dedupeKey) { cur ->
                cur.copy(
                    durationSec = durationSec,
                    isDrmProtected = isDrm,
                    isProbed = true
                )
            }
        }
    }

    private fun probeDirectVideo(tabId: String, candidate: DetectedVideo) {
        val headReq = buildRequest(candidate.url, candidate.referer, candidate.userAgent)
            .head()
            .build()

        var contentLength = -1L
        var contentType = ""
        var probedOk = false

        runCatching {
            httpClient.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    contentType = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                    probedOk = true
                }
            }
        }

        if (!probedOk || contentLength <= 0L) {
            val rangeReq = buildRequest(candidate.url, candidate.referer, candidate.userAgent)
                .header("Range", "bytes=0-0")
                .build()
            runCatching {
                httpClient.newCall(rangeReq).execute().use { resp ->
                    if (resp.isSuccessful || resp.code == 206) {
                        val contentRange = resp.header("Content-Range")
                        contentLength = contentRange?.substringAfterLast('/')?.toLongOrNull()
                            ?: resp.header("Content-Length")?.toLongOrNull()
                            ?: contentLength
                        val ct = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                        if (ct.isNotBlank()) contentType = ct
                        probedOk = true
                    }
                }
            }
        }

        if (!probedOk) {
            updateCandidate(tabId, candidate.dedupeKey) { it.copy(isProbed = true) }
            return
        }

        val lowerCt = contentType.lowercase()
        // Drop false positives like HTML pages, JS, JSON, images, or tiny tracking beacons
        if (lowerCt.startsWith("text/html") ||
            lowerCt.startsWith("image/") ||
            lowerCt.contains("javascript") ||
            lowerCt.contains("text/css") ||
            lowerCt.startsWith("audio/") ||
            (contentLength in 1L..16_384L && !lowerCt.contains("mpegurl"))
        ) {
            removeCandidate(tabId, candidate.dedupeKey)
            return
        }

        val inferredFormat = if (contentType.isNotBlank()) {
            VideoUrlAnalyzer.inferFormat(candidate.url, contentType)
        } else {
            candidate.format
        }

        // If server actually returned an M3U8 playlist despite non-.m3u8 URL, switch to HLS probe!
        if (inferredFormat == VideoFormat.HLS && candidate.format != VideoFormat.HLS) {
            val asHls = candidate.copy(format = VideoFormat.HLS, mimeType = VideoFormat.HLS.defaultMimeType)
            updateCandidate(tabId, candidate.dedupeKey) { asHls }
            probeHlsPlaylist(tabId, asHls)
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
                sizeBytes = if (contentLength > 0L) contentLength else cur.sizeBytes,
                isProbed = true
            )
        }
    }

    private fun buildRequest(url: String, referer: String, userAgent: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
        if (userAgent.isNotBlank()) {
            builder.header("User-Agent", userAgent)
        }
        if (referer.isNotBlank()) {
            builder.header("Referer", referer)
            val origin = VideoUrlAnalyzer.extractOrigin(referer)
            if (origin.isNotBlank()) {
                builder.header("Origin", origin)
            }
        }
        val cookie = runCatching {
            val cm = CookieManager.getInstance()
            cm.getCookie(url)?.takeIf { it.isNotBlank() }
                ?: referer.takeIf { it.isNotBlank() }?.let { cm.getCookie(it) }
        }.getOrNull()
        if (!cookie.isNullOrBlank()) {
            builder.header("Cookie", cookie)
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
