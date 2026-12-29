package com.racikode.browser.video

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class YouTubeClientProfile(
    val clientName: String,
    val clientVersion: String,
    val clientIdHeader: String,
    val userAgent: String,
    val extraClientJson: String = "",
    val preferHls: Boolean = false,
    val sendReferer: Boolean = false
)

data class VideoExtractorConfig(
    val version: String,
    val youtubeClients: List<YouTubeClientProfile>,
    val extraVideoPathPatterns: List<String> = emptyList()
)

data class ExtractorUpdaterState(
    val version: String = DEFAULT_CONFIG_VERSION,
    val lastUpdatedMs: Long = 0L,
    val isUpdating: Boolean = false,
    val lastError: String? = null,
    val customFeedUrl: String = ""
) {
    companion object {
        const val DEFAULT_CONFIG_VERSION = "2026.12.26"
    }
}

/**
 * Periodically updatable Video Grabber rules engine.
 * Keeps YouTube InnerTube client profiles and universal video site patterns up-to-date
 * via remote JSON manifests (auto-refreshed every 24h or on-demand) without needing app rebuilds!
 */
class VideoExtractorConfigUpdater(
    private val context: Context,
    private val dns: Dns = Dns.SYSTEM,
    private val baseHttpClient: OkHttpClient? = null
) {
    companion object {
        const val DEFAULT_RULES_URL =
            "https://raw.githubusercontent.com/fueledbykopi/racikode-brow/main/extractor-rules.json"

        private const val PREFS_NAME = "racikode_video_extractor"
        private const val CACHE_FILE_NAME = "video_extractor_rules.json"
        private const val STALE_WINDOW_MS = 24L * 60L * 60L * 1000L

        val DefaultConfig = VideoExtractorConfig(
            version = ExtractorUpdaterState.DEFAULT_CONFIG_VERSION,
            youtubeClients = listOf(
                YouTubeClientProfile(
                    clientName = "ANDROID_VR",
                    clientVersion = "1.65.10",
                    clientIdHeader = "28",
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                    extraClientJson = """"deviceMake":"Oculus","deviceModel":"Quest 3","androidSdkVersion":32,"osName":"Android","osVersion":"12L",""",
                    preferHls = true,
                    sendReferer = false
                ),
                YouTubeClientProfile(
                    clientName = "IOS",
                    clientVersion = "20.42.3",
                    clientIdHeader = "5",
                    userAgent = "com.google.ios.youtube/20.42.3 (iPhone16,2; U; CPU iOS 18_7 like Mac OS X;)",
                    extraClientJson = """"deviceMake":"Apple","deviceModel":"iPhone16,2","osName":"iPhone","osVersion":"18.7.0.22H18",""",
                    preferHls = true,
                    sendReferer = false
                ),
                YouTubeClientProfile(
                    clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                    clientVersion = "2.0",
                    clientIdHeader = "85",
                    userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                    extraClientJson = """"clientScreen":"EMBED",""",
                    preferHls = false,
                    sendReferer = true
                ),
                YouTubeClientProfile(
                    clientName = "TVHTML5",
                    clientVersion = "7.20260101.16.00",
                    clientIdHeader = "7",
                    userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                    extraClientJson = """"clientScreen":"WATCH",""",
                    preferHls = false,
                    sendReferer = true
                ),
                YouTubeClientProfile(
                    clientName = "MWEB",
                    clientVersion = "2.20260115.01.00",
                    clientIdHeader = "2",
                    userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36",
                    extraClientJson = """"clientScreen":"WATCH",""",
                    preferHls = false,
                    sendReferer = true
                ),
                YouTubeClientProfile(
                    clientName = "ANDROID",
                    clientVersion = "20.42.43",
                    clientIdHeader = "3",
                    userAgent = "com.google.android.youtube/20.42.43 (Linux; U; Android 15) gzip",
                    extraClientJson = """"androidSdkVersion":35,""",
                    preferHls = false,
                    sendReferer = false
                )
            ),
            extraVideoPathPatterns = listOf(
                "tiktokcdn.com/video",
                "fbcdn.net/v/",
                "cdninstagram.com/v/",
                "bilivideo.com",
                "akamaized.net/hls/",
                "cloudfront.net/"
            )
        )

        private val activeConfigRef = AtomicReference(DefaultConfig)

        fun currentConfig(): VideoExtractorConfig = activeConfigRef.get()

        fun parseConfigJson(rawJson: String): VideoExtractorConfig? {
            return runCatching {
                val root = JSONObject(rawJson)
                val version = root.optString("version").trim().ifBlank { ExtractorUpdaterState.DEFAULT_CONFIG_VERSION }
                val clientsArr = root.optJSONArray("youtubeClients") ?: JSONArray()
                val clients = mutableListOf<YouTubeClientProfile>()
                for (i in 0 until clientsArr.length()) {
                    val obj = clientsArr.optJSONObject(i) ?: continue
                    val name = obj.optString("clientName").trim()
                    val ver = obj.optString("clientVersion").trim()
                    val headerId = obj.optString("clientIdHeader").trim()
                    val ua = obj.optString("userAgent").trim()
                    if (name.isBlank() || ver.isBlank() || ua.isBlank()) continue
                    clients.add(
                        YouTubeClientProfile(
                            clientName = name,
                            clientVersion = ver,
                            clientIdHeader = headerId.ifBlank { "3" },
                            userAgent = ua,
                            extraClientJson = obj.optString("extraClientJson").trim(),
                            preferHls = obj.optBoolean("preferHls", false),
                            sendReferer = obj.optBoolean("sendReferer", false)
                        )
                    )
                }
                val patternsArr = root.optJSONArray("extraVideoPathPatterns")
                val patterns = mutableListOf<String>()
                if (patternsArr != null) {
                    for (i in 0 until patternsArr.length()) {
                        val p = patternsArr.optString(i).trim()
                        if (p.length >= 4) patterns.add(p)
                    }
                }
                if (clients.isEmpty()) return null
                VideoExtractorConfig(
                    version = version,
                    youtubeClients = clients,
                    extraVideoPathPatterns = patterns
                )
            }.getOrNull()
        }
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, CACHE_FILE_NAME)

    private val httpClient: OkHttpClient by lazy {
        (baseHttpClient?.newBuilder() ?: OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(4, 3, TimeUnit.MINUTES))
            .dns(dns))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val _state = MutableStateFlow(loadCachedOrDefault())
    val state: StateFlow<ExtractorUpdaterState> = _state.asStateFlow()

    private fun loadCachedOrDefault(): ExtractorUpdaterState {
        val customUrl = prefs.getString("custom_feed_url", "").orEmpty()
        val lastUpdated = prefs.getLong("last_updated_ms", 0L)
        if (cacheFile.exists()) {
            val parsed = runCatching { parseConfigJson(cacheFile.readText(Charsets.UTF_8)) }.getOrNull()
            if (parsed != null && parsed.version >= DefaultConfig.version) {
                activeConfigRef.set(parsed)
                VideoUrlAnalyzer.setDynamicPathPatterns(parsed.extraVideoPathPatterns)
                return ExtractorUpdaterState(
                    version = parsed.version,
                    lastUpdatedMs = lastUpdated,
                    customFeedUrl = customUrl
                )
            }
        }
        activeConfigRef.set(DefaultConfig)
        VideoUrlAnalyzer.setDynamicPathPatterns(DefaultConfig.extraVideoPathPatterns)
        return ExtractorUpdaterState(
            version = DefaultConfig.version,
            lastUpdatedMs = lastUpdated,
            customFeedUrl = customUrl
        )
    }

    fun setCustomFeedUrl(url: String) {
        val clean = url.trim()
        prefs.edit().putString("custom_feed_url", clean).apply()
        _state.update { it.copy(customFeedUrl = clean) }
    }

    suspend fun autoUpdateIfStale() {
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_updated_ms", 0L)
        if (now - last > STALE_WINDOW_MS) {
            updateNow()
        }
    }

    suspend fun updateNow(): Boolean = withContext(Dispatchers.IO) {
        if (_state.value.isUpdating) return@withContext false
        _state.update { it.copy(isUpdating = true, lastError = null) }
        val targetUrl = _state.value.customFeedUrl.ifBlank { DEFAULT_RULES_URL }

        val result = runCatching {
            val req = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "BrowserGuweh/2.0")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string() ?: error("Empty manifest")
                val parsed = parseConfigJson(body) ?: error("Invalid rules JSON")
                cacheFile.writeText(body, Charsets.UTF_8)
                activeConfigRef.set(parsed)
                VideoUrlAnalyzer.setDynamicPathPatterns(parsed.extraVideoPathPatterns)
                parsed
            }
        }

        if (result.isSuccess) {
            val parsed = result.getOrThrow()
            val now = System.currentTimeMillis()
            prefs.edit().putLong("last_updated_ms", now).apply()
            _state.update {
                it.copy(
                    version = parsed.version,
                    lastUpdatedMs = now,
                    isUpdating = false,
                    lastError = null
                )
            }
            true
        } else {
            _state.update {
                it.copy(
                    isUpdating = false,
                    lastError = result.exceptionOrNull()?.message ?: "Gagal memperbarui aturan"
                )
            }
            false
        }
    }
}
