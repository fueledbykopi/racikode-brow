package com.racikode.browser.adblock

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
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads and caches remote EasyList, EasyPrivacy, uBlock Origin, AdGuard Mobile,
 * Peter Lowe, and ABPindo filter lists automatically in the background.
 */
class FilterListUpdater(
    private val context: Context,
    private val adBlockEngine: AdBlockEngine,
    private val dns: Dns = Dns.SYSTEM
) {
    private val prefs = context.getSharedPreferences("racikode_filter_lists", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "adblock_cache").apply { mkdirs() }

    private val httpClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .dns(dns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val defaultLists = listOf(
        FilterListSubscription(
            id = "easylist",
            name = "EasyList Global",
            description = "Primary global ad-blocking filter list",
            url = "https://easylist.to/easylist/easylist.txt"
        ),
        FilterListSubscription(
            id = "easyprivacy",
            name = "EasyPrivacy",
            description = "Blocks web analytics, pixels & trackers",
            url = "https://easylist.to/easylist/easyprivacy.txt"
        ),
        FilterListSubscription(
            id = "ublock_filters",
            name = "uBlock Origin Filters",
            description = "Anti-adblock, popunders & modern web ads",
            url = "https://ublockorigin.github.io/uAssets/filters/filters.txt"
        ),
        FilterListSubscription(
            id = "ublock_privacy",
            name = "uBlock Privacy",
            description = "Strict tracking & behavioral telemetry blocker",
            url = "https://ublockorigin.github.io/uAssets/filters/privacy.txt"
        ),
        FilterListSubscription(
            id = "ublock_badware",
            name = "uBlock Badware & Redirects",
            description = "Blocks malicious redirects, clickjack & scam sites",
            url = "https://ublockorigin.github.io/uAssets/filters/badware.txt"
        ),
        FilterListSubscription(
            id = "adguard_base",
            name = "AdGuard Base Filter",
            description = "Comprehensive web & video ad blocking rules",
            url = "https://filters.adtidy.org/extension/ublock/filters/2.txt"
        ),
        FilterListSubscription(
            id = "adguard_mobile",
            name = "AdGuard Mobile Ads",
            description = "Specialized mobile web banners & interstitials",
            url = "https://filters.adtidy.org/extension/ublock/filters/11.txt"
        ),
        FilterListSubscription(
            id = "adguard_annoyances",
            name = "AdGuard Annoyances",
            description = "Removes popups, app-open banners & cookie walls",
            url = "https://filters.adtidy.org/extension/ublock/filters/14.txt"
        ),
        FilterListSubscription(
            id = "peterlowe",
            name = "Peter Lowe's Ad & Tracking List",
            description = "Curated high-precision ad & tracker hosts",
            url = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=adblockplus&showintro=0&mimetype=plaintext"
        ),
        FilterListSubscription(
            id = "abpindo",
            name = "ABPindo (Indonesia & SEA)",
            description = "Indonesian & regional publisher + streaming ad filters",
            url = "https://raw.githubusercontent.com/ABPindo/indonesianadblockrules/master/subscriptions/abpindo.txt"
        ),
        FilterListSubscription(
            id = "ublock_quick_fixes",
            name = "uBlock Quick Fixes",
            description = "Fast YouTube, streaming & anti-adblock fixes",
            url = "https://ublockorigin.github.io/uAssets/filters/quick-fixes.txt"
        ),
        FilterListSubscription(
            id = "ublock_annoyances",
            name = "uBlock Annoyances & Popups",
            description = "Blocks cookie banners, app-open nags & overlays",
            url = "https://ublockorigin.github.io/uAssets/filters/annoyances-others.txt"
        ),
        FilterListSubscription(
            id = "adguard_dns",
            name = "AdGuard DNS Superlist",
            description = "Massive global ad, telemetry & malware domain blocklist",
            url = "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt"
        ),
        FilterListSubscription(
            id = "hagezi_pro_mini",
            name = "HaGeZi Multi PRO Mini",
            description = "Ultra-broad domain shield for ads, trackers & popunders",
            url = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/pro.mini.txt"
        )
    )

    private val _subscriptions = MutableStateFlow(loadSavedSubscriptions())
    val subscriptions: StateFlow<List<FilterListSubscription>> = _subscriptions.asStateFlow()

    private val _isUpdatingAll = MutableStateFlow(false)
    val isUpdatingAll: StateFlow<Boolean> = _isUpdatingAll.asStateFlow()

    fun toggleSubscription(id: String, enabled: Boolean) {
        prefs.edit().putBoolean("enabled_$id", enabled).apply()
        val file = File(cacheDir, "$id.txt")
        if (!enabled && file.exists()) {
            file.delete()
        }
        _subscriptions.update { list ->
            list.map { if (it.id == id) it.copy(enabled = enabled) else it }
        }
        adBlockEngine.initializeFromContext(context)
    }

    /**
     * Automatically syncs full remote filter lists in background on first launch or every 48 hours.
     */
    suspend fun autoUpdateIfStale() {
        val lastGlobalSync = prefs.getLong("last_global_sync_ms", 0L)
        val staleWindowMs = 24L * 60L * 60L * 1000L
        val now = System.currentTimeMillis()
        if (now - lastGlobalSync > staleWindowMs) {
            val updated = updateAllEnabled()
            if (updated > 0) {
                prefs.edit().putLong("last_global_sync_ms", now).apply()
            }
        }
    }

    suspend fun updateAllEnabled(): Int = withContext(Dispatchers.IO) {
        if (_isUpdatingAll.value) return@withContext 0
        _isUpdatingAll.value = true
        var updatedCount = 0
        try {
            val current = _subscriptions.value
            for (sub in current) {
                if (!sub.enabled) continue
                setUpdating(sub.id, true, null)
                val result = fetchAndSave(sub)
                if (result.isSuccess) {
                    val rules = result.getOrDefault(0)
                    val now = System.currentTimeMillis()
                    prefs.edit()
                        .putLong("updated_${sub.id}", now)
                        .putInt("count_${sub.id}", rules)
                        .apply()
                    updateSubscriptionState(sub.id, now, rules, null)
                    updatedCount++
                } else {
                    updateSubscriptionState(
                        sub.id,
                        sub.lastUpdatedMs,
                        sub.ruleCount,
                        result.exceptionOrNull()?.message ?: "Update failed"
                    )
                }
            }
            if (updatedCount > 0) {
                adBlockEngine.initializeFromContext(context)
                prefs.edit().putLong("last_global_sync_ms", System.currentTimeMillis()).apply()
            }
        } finally {
            _isUpdatingAll.value = false
        }
        updatedCount
    }

    private fun fetchAndSave(sub: FilterListSubscription): Result<Int> = runCatching {
        val request = Request.Builder()
            .url(sub.url)
            .header("User-Agent", "BrowserGuweh/1.0")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string() ?: error("Empty response")
            val lines = body.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("!") && !it.startsWith("[") }
                .take(45_000)
                .toList()

            val target = File(cacheDir, "${sub.id}.txt")
            target.writeText(lines.joinToString("\n"), Charsets.UTF_8)
            lines.size
        }
    }

    private fun setUpdating(id: String, updating: Boolean, error: String?) {
        _subscriptions.update { list ->
            list.map { if (it.id == id) it.copy(isUpdating = updating, lastError = error) else it }
        }
    }

    private fun updateSubscriptionState(id: String, updatedMs: Long, count: Int, error: String?) {
        _subscriptions.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(
                        isUpdating = false,
                        lastUpdatedMs = updatedMs,
                        ruleCount = count,
                        lastError = error
                    )
                } else it
            }
        }
    }

    private fun loadSavedSubscriptions(): List<FilterListSubscription> {
        return defaultLists.map { sub ->
            sub.copy(
                enabled = prefs.getBoolean("enabled_${sub.id}", true),
                lastUpdatedMs = prefs.getLong("updated_${sub.id}", 0L),
                ruleCount = prefs.getInt("count_${sub.id}", 0)
            )
        }
    }
}
