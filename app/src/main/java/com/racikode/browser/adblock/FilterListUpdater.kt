package com.racikode.browser.adblock

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads and caches remote Brave/uBlock/EasyList filter updates into app internal files
 * and triggers atomic compilation in [AdBlockEngine].
 */
class FilterListUpdater(
    private val context: Context,
    private val adBlockEngine: AdBlockEngine
) {
    private val prefs = context.getSharedPreferences("racikode_filter_lists", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "adblock_cache").apply { mkdirs() }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val defaultLists = listOf(
        FilterListSubscription(
            id = "easylist",
            name = "EasyList Core",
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
            id = "peterlowe",
            name = "Peter Lowe's Ad & Tracking List",
            description = "Lightweight curated ad & tracker hosts",
            url = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=adblockplus&showintro=0&mimetype=plaintext"
        ),
        FilterListSubscription(
            id = "abpindo",
            name = "ABPindo (Indonesia & SEA)",
            description = "Indonesian & regional publisher ad filters",
            url = "https://raw.githubusercontent.com/ABPindo/indonesianadblockrules/master/subscriptions/abpindo.txt"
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
            }
        } finally {
            _isUpdatingAll.value = false
        }
        updatedCount
    }

    private fun fetchAndSave(sub: FilterListSubscription): Result<Int> = runCatching {
        val request = Request.Builder()
            .url(sub.url)
            .header("User-Agent", "RacikodeBrowser/1.0")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string() ?: error("Empty response")
            val lines = body.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("!") && !it.startsWith("[") }
                .take(35_000) // keep mobile memory & compile latency snappy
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
