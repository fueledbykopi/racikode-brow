package com.racikode.browser.data

import android.content.Context
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.browser.SearchEngine
import com.racikode.browser.ui.theme.BrowserThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BrowserPreferences(
    val selectedTheme: BrowserThemeId = BrowserThemeId.IOS_LIGHT,
    val safariBarLayout: SafariBarLayout = SafariBarLayout.COMPACT,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val shieldsEnabled: Boolean = true,
    val blockTrackers: Boolean = true,
    val cosmeticFiltering: Boolean = true,
    val antiFingerprinting: Boolean = true,
    val httpsUpgrade: Boolean = true,
    val stripTrackingParams: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val forceDarkWeb: Boolean = false,
    val desktopModeDefault: Boolean = false,
    val downloadThreads: Int = 8,
    val maxConcurrentDownloads: Int = 3,
    val askBeforeDownload: Boolean = true,
    val autoHideBottomBar: Boolean = true,
    val swipeTabsEnabled: Boolean = true,
    val textZoom: Int = 100,
    val totalBlockedCount: Long = 0L,
    val totalBytesSaved: Long = 0L,
    val httpsUpgradesCount: Long = 0L
)

class PreferencesManager(context: Context) {

    private val prefs = context.getSharedPreferences("racikode_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<BrowserPreferences> = _state.asStateFlow()

    private fun load(): BrowserPreferences {
        return BrowserPreferences(
            selectedTheme = BrowserThemeId.fromId(prefs.getString("selected_theme", BrowserThemeId.IOS_LIGHT.id)),
            safariBarLayout = SafariBarLayout.fromId(prefs.getString("safari_bar_layout", SafariBarLayout.COMPACT.id)),
            searchEngine = SearchEngine.fromId(prefs.getString("search_engine", SearchEngine.GOOGLE.id)),
            shieldsEnabled = prefs.getBoolean("shields_enabled", true),
            blockTrackers = prefs.getBoolean("block_trackers", true),
            cosmeticFiltering = prefs.getBoolean("cosmetic_filtering", true),
            antiFingerprinting = prefs.getBoolean("anti_fingerprinting", true),
            httpsUpgrade = prefs.getBoolean("https_upgrade", true),
            stripTrackingParams = prefs.getBoolean("strip_tracking_params", true),
            blockThirdPartyCookies = prefs.getBoolean("block_3p_cookies", true),
            forceDarkWeb = prefs.getBoolean("force_dark_web", false),
            desktopModeDefault = prefs.getBoolean("desktop_mode_default", false),
            downloadThreads = prefs.getInt("download_threads", 8).coerceIn(1, 16),
            maxConcurrentDownloads = prefs.getInt("max_concurrent_downloads", 3).coerceIn(1, 5),
            askBeforeDownload = prefs.getBoolean("ask_before_download", true),
            autoHideBottomBar = prefs.getBoolean("auto_hide_bottom_bar", true),
            swipeTabsEnabled = prefs.getBoolean("swipe_tabs_enabled", true),
            textZoom = prefs.getInt("text_zoom", 100).coerceIn(50, 200),
            totalBlockedCount = prefs.getLong("total_blocked_count", 0L),
            totalBytesSaved = prefs.getLong("total_bytes_saved", 0L),
            httpsUpgradesCount = prefs.getLong("https_upgrades_count", 0L)
        )
    }

    fun setTheme(theme: BrowserThemeId) {
        prefs.edit().putString("selected_theme", theme.id).apply()
        _state.update { it.copy(selectedTheme = theme) }
    }

    fun setSafariBarLayout(layout: SafariBarLayout) {
        prefs.edit().putString("safari_bar_layout", layout.id).apply()
        _state.update { it.copy(safariBarLayout = layout) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString("search_engine", engine.id).apply()
        _state.update { it.copy(searchEngine = engine) }
    }

    fun setShieldsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("shields_enabled", enabled).apply()
        _state.update { it.copy(shieldsEnabled = enabled) }
    }

    fun setBlockTrackers(enabled: Boolean) {
        prefs.edit().putBoolean("block_trackers", enabled).apply()
        _state.update { it.copy(blockTrackers = enabled) }
    }

    fun setCosmeticFiltering(enabled: Boolean) {
        prefs.edit().putBoolean("cosmetic_filtering", enabled).apply()
        _state.update { it.copy(cosmeticFiltering = enabled) }
    }

    fun setAntiFingerprinting(enabled: Boolean) {
        prefs.edit().putBoolean("anti_fingerprinting", enabled).apply()
        _state.update { it.copy(antiFingerprinting = enabled) }
    }

    fun setHttpsUpgrade(enabled: Boolean) {
        prefs.edit().putBoolean("https_upgrade", enabled).apply()
        _state.update { it.copy(httpsUpgrade = enabled) }
    }

    fun setStripTrackingParams(enabled: Boolean) {
        prefs.edit().putBoolean("strip_tracking_params", enabled).apply()
        _state.update { it.copy(stripTrackingParams = enabled) }
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        prefs.edit().putBoolean("block_3p_cookies", enabled).apply()
        _state.update { it.copy(blockThirdPartyCookies = enabled) }
    }

    fun setForceDarkWeb(enabled: Boolean) {
        prefs.edit().putBoolean("force_dark_web", enabled).apply()
        _state.update { it.copy(forceDarkWeb = enabled) }
    }

    fun setDesktopModeDefault(enabled: Boolean) {
        prefs.edit().putBoolean("desktop_mode_default", enabled).apply()
        _state.update { it.copy(desktopModeDefault = enabled) }
    }

    fun setDownloadThreads(threads: Int) {
        val clamped = threads.coerceIn(1, 16)
        prefs.edit().putInt("download_threads", clamped).apply()
        _state.update { it.copy(downloadThreads = clamped) }
    }

    fun setMaxConcurrentDownloads(max: Int) {
        val clamped = max.coerceIn(1, 5)
        prefs.edit().putInt("max_concurrent_downloads", clamped).apply()
        _state.update { it.copy(maxConcurrentDownloads = clamped) }
    }

    fun setAskBeforeDownload(ask: Boolean) {
        prefs.edit().putBoolean("ask_before_download", ask).apply()
        _state.update { it.copy(askBeforeDownload = ask) }
    }

    fun setAutoHideBottomBar(enabled: Boolean) {
        prefs.edit().putBoolean("auto_hide_bottom_bar", enabled).apply()
        _state.update { it.copy(autoHideBottomBar = enabled) }
    }

    fun setSwipeTabsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("swipe_tabs_enabled", enabled).apply()
        _state.update { it.copy(swipeTabsEnabled = enabled) }
    }

    fun setTextZoom(zoom: Int) {
        val clamped = zoom.coerceIn(50, 200)
        prefs.edit().putInt("text_zoom", clamped).apply()
        _state.update { it.copy(textZoom = clamped) }
    }

    fun persistAdBlockStats(totalBlocked: Long, bytesSaved: Long, httpsUpgrades: Long) {
        prefs.edit()
            .putLong("total_blocked_count", totalBlocked)
            .putLong("total_bytes_saved", bytesSaved)
            .putLong("https_upgrades_count", httpsUpgrades)
            .apply()
        _state.update {
            it.copy(
                totalBlockedCount = totalBlocked,
                totalBytesSaved = bytesSaved,
                httpsUpgradesCount = httpsUpgrades
            )
        }
    }
}
