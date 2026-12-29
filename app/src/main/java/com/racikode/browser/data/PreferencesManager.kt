package com.racikode.browser.data

import android.content.Context
import com.racikode.browser.browser.ChromeUiStyle
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.browser.SearchEngine
import com.racikode.browser.browser.ToolbarAction
import com.racikode.browser.network.DnsProvider
import com.racikode.browser.ui.theme.BrowserThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BlurMode(val id: String, val displayName: String, val subtitle: String) {
    REAL("real", "Real Blur", "Blur kaca live dari konten web (GPU)"),
    FAKE("fake", "Fake Blur", "Efek kaca transparan hemat RAM (0 MB)"),
    NONE("none", "Tanpa Blur", "Solid polos — paling cepat & irit RAM");

    companion object {
        fun fromId(raw: String?): BlurMode =
            entries.firstOrNull { it.id == raw } ?: FAKE
    }
}

data class BrowserPreferences(
    val selectedTheme: BrowserThemeId = BrowserThemeId.MINIMALIST,
    val syncAppIconWithTheme: Boolean = false,
    val pendingIconThemeId: String? = null,
    val safariBarLayout: SafariBarLayout = SafariBarLayout.TOP,
    val chromeUiStyle: ChromeUiStyle = ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val shieldsEnabled: Boolean = true,
    val strictAdBlock: Boolean = true,
    val blockTrackers: Boolean = true,
    val cosmeticFiltering: Boolean = true,
    val antiFingerprinting: Boolean = true,
    val httpsUpgrade: Boolean = true,
    val stripTrackingParams: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val blockVideoClickHijack: Boolean = true,
    val preferNativeWebsiteDarkMode: Boolean = true,
    val forceDarkWeb: Boolean = false,
    val hasSeenOnboarding: Boolean = false,
    val desktopModeDefault: Boolean = false,
    val backgroundMediaPlayback: Boolean = true,
    val nativeYoutubeBgAudio: Boolean = true,
    val widevineDrmEnabled: Boolean = true,
    val askBeforeOpeningApps: Boolean = true,
    val keepAliveInRam: Boolean = true,
    val blurMode: BlurMode = BlurMode.FAKE,
    val frostedBlurEnabled: Boolean = true,
    val blurIntensity: Float = 0.65f,
    val eyeCareEnabled: Boolean = false,
    val eyeCareWarmth: Float = 0.35f,
    val screenDimmerLevel: Float = 0.0f,
    val toolbarActions: List<ToolbarAction> = ToolbarAction.DefaultActions,
    val dnsProvider: DnsProvider = DnsProvider.GOOGLE,
    val customDnsAddress: String = "",
    val dohWebViewFallback: Boolean = true,
    val dnsPrefetchEnabled: Boolean = true,
    val offscreenPreRaster: Boolean = false,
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
        val legacyBlurEnabled = prefs.getBoolean("frosted_blur_enabled", true)
        val savedBlurMode = prefs.getString("blur_mode_v1", null)
        val resolvedBlurMode = if (savedBlurMode != null) {
            BlurMode.fromId(savedBlurMode)
        } else if (!legacyBlurEnabled) {
            BlurMode.NONE
        } else {
            BlurMode.FAKE
        }
        return BrowserPreferences(
            selectedTheme = BrowserThemeId.fromId(prefs.getString("selected_theme_v3", BrowserThemeId.MINIMALIST.id)),
            syncAppIconWithTheme = prefs.getBoolean("sync_app_icon_with_theme_v2", false),
            pendingIconThemeId = prefs.getString("pending_icon_theme_id", null),
            safariBarLayout = SafariBarLayout.fromId(prefs.getString("safari_bar_layout_v2", SafariBarLayout.TOP.id)),
            chromeUiStyle = ChromeUiStyle.fromId(prefs.getString("chrome_ui_style_v1", ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE.id)),
            searchEngine = SearchEngine.fromId(prefs.getString("search_engine", SearchEngine.GOOGLE.id)),
            shieldsEnabled = prefs.getBoolean("shields_enabled", true),
            strictAdBlock = prefs.getBoolean("strict_ad_block", true),
            blockTrackers = prefs.getBoolean("block_trackers", true),
            cosmeticFiltering = prefs.getBoolean("cosmetic_filtering", true),
            antiFingerprinting = prefs.getBoolean("anti_fingerprinting", true),
            httpsUpgrade = prefs.getBoolean("https_upgrade", true),
            stripTrackingParams = prefs.getBoolean("strip_tracking_params", true),
            blockThirdPartyCookies = prefs.getBoolean("block_3p_cookies", true),
            blockVideoClickHijack = prefs.getBoolean("block_video_click_hijack", true),
            preferNativeWebsiteDarkMode = prefs.getBoolean("prefer_native_website_dark_mode", true),
            forceDarkWeb = prefs.getBoolean("force_dark_web_v4", false),
            hasSeenOnboarding = prefs.getBoolean("has_seen_onboarding_v2", false),
            desktopModeDefault = prefs.getBoolean("desktop_mode_default", false),
            backgroundMediaPlayback = prefs.getBoolean("background_media_playback", true),
            nativeYoutubeBgAudio = prefs.getBoolean("native_yt_bg_audio", true),
            widevineDrmEnabled = prefs.getBoolean("widevine_drm_enabled", true),
            askBeforeOpeningApps = prefs.getBoolean("ask_before_opening_apps", true),
            keepAliveInRam = prefs.getBoolean("keep_alive_in_ram", true),
            blurMode = resolvedBlurMode,
            frostedBlurEnabled = resolvedBlurMode != BlurMode.NONE,
            blurIntensity = prefs.getFloat("blur_intensity", 0.65f).coerceIn(0f, 1f),
            eyeCareEnabled = prefs.getBoolean("eye_care_enabled", false),
            eyeCareWarmth = prefs.getFloat("eye_care_warmth", 0.35f).coerceIn(0f, 0.85f),
            screenDimmerLevel = prefs.getFloat("screen_dimmer_level", 0.0f).coerceIn(0f, 0.75f),
            toolbarActions = loadToolbarActions(),
            dnsProvider = DnsProvider.fromId(prefs.getString("dns_provider_v2", DnsProvider.GOOGLE.id)),
            customDnsAddress = prefs.getString("custom_dns_address", "").orEmpty(),
            dohWebViewFallback = prefs.getBoolean("doh_webview_fallback", true),
            dnsPrefetchEnabled = prefs.getBoolean("dns_prefetch_enabled", true),
            offscreenPreRaster = prefs.getBoolean("offscreen_pre_raster_v2", false),
            downloadThreads = prefs.getInt("download_threads", 8).coerceIn(1, 16),
            maxConcurrentDownloads = prefs.getInt("max_concurrent_downloads", 3).coerceIn(1, 5),
            askBeforeDownload = prefs.getBoolean("ask_before_download", true),
            autoHideBottomBar = prefs.getBoolean("auto_hide_bottom_bar", true),
            swipeTabsEnabled = prefs.getBoolean("swipe_tabs_enabled", true),
            textZoom = prefs.getInt("text_zoom", 100).coerceIn(75, 160),
            totalBlockedCount = prefs.getLong("total_blocked_count", 0L),
            totalBytesSaved = prefs.getLong("total_bytes_saved", 0L),
            httpsUpgradesCount = prefs.getLong("https_upgrades_count", 0L)
        )
    }

    fun setTheme(theme: BrowserThemeId) {
        prefs.edit().putString("selected_theme_v3", theme.id).apply()
        _state.update { it.copy(selectedTheme = theme) }
    }

    fun setSyncAppIconWithTheme(enabled: Boolean) {
        prefs.edit().putBoolean("sync_app_icon_with_theme_v2", enabled).apply()
        _state.update { it.copy(syncAppIconWithTheme = enabled) }
    }

    fun setBlockVideoClickHijack(enabled: Boolean) {
        prefs.edit().putBoolean("block_video_click_hijack", enabled).apply()
        _state.update { it.copy(blockVideoClickHijack = enabled) }
    }

    fun setKeepAliveInRam(enabled: Boolean) {
        prefs.edit().putBoolean("keep_alive_in_ram", enabled).apply()
        _state.update { it.copy(keepAliveInRam = enabled) }
    }

    fun setBlurMode(mode: BlurMode) {
        val enabled = mode != BlurMode.NONE
        prefs.edit()
            .putString("blur_mode_v1", mode.id)
            .putBoolean("frosted_blur_enabled", enabled)
            .apply()
        _state.update { it.copy(blurMode = mode, frostedBlurEnabled = enabled) }
    }

    fun setFrostedBlurEnabled(enabled: Boolean) {
        setBlurMode(if (enabled) BlurMode.REAL else BlurMode.NONE)
    }

    fun setBlurIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        prefs.edit().putFloat("blur_intensity", clamped).apply()
        _state.update { it.copy(blurIntensity = clamped) }
    }

    fun setPendingIconTheme(theme: BrowserThemeId?) {
        if (theme == null) {
            prefs.edit().remove("pending_icon_theme_id").apply()
        } else {
            prefs.edit().putString("pending_icon_theme_id", theme.id).apply()
        }
        _state.update { it.copy(pendingIconThemeId = theme?.id) }
    }

    fun setSafariBarLayout(layout: SafariBarLayout) {
        prefs.edit().putString("safari_bar_layout_v2", layout.id).apply()
        _state.update { it.copy(safariBarLayout = layout) }
    }

    fun setChromeUiStyle(style: ChromeUiStyle) {
        prefs.edit().putString("chrome_ui_style_v1", style.id).apply()
        _state.update { it.copy(chromeUiStyle = style) }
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
        prefs.edit().putBoolean("force_dark_web_v4", enabled).apply()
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

    fun setStrictAdBlock(enabled: Boolean) {
        prefs.edit().putBoolean("strict_ad_block", enabled).apply()
        _state.update { it.copy(strictAdBlock = enabled) }
    }

    fun setBackgroundMediaPlayback(enabled: Boolean) {
        prefs.edit().putBoolean("background_media_playback", enabled).apply()
        _state.update { it.copy(backgroundMediaPlayback = enabled) }
    }

    fun setNativeYoutubeBgAudio(enabled: Boolean) {
        prefs.edit().putBoolean("native_yt_bg_audio", enabled).apply()
        _state.update { it.copy(nativeYoutubeBgAudio = enabled) }
    }

    fun setWidevineDrmEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("widevine_drm_enabled", enabled).apply()
        _state.update { it.copy(widevineDrmEnabled = enabled) }
    }

    fun setAskBeforeOpeningApps(enabled: Boolean) {
        prefs.edit().putBoolean("ask_before_opening_apps", enabled).apply()
        _state.update { it.copy(askBeforeOpeningApps = enabled) }
    }

    fun setEyeCareEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("eye_care_enabled", enabled).apply()
        _state.update { it.copy(eyeCareEnabled = enabled) }
    }

    fun setEyeCareWarmth(warmth: Float) {
        val clamped = warmth.coerceIn(0f, 0.85f)
        prefs.edit().putFloat("eye_care_warmth", clamped).apply()
        _state.update { it.copy(eyeCareWarmth = clamped) }
    }

    fun setScreenDimmerLevel(level: Float) {
        val clamped = level.coerceIn(0f, 0.75f)
        prefs.edit().putFloat("screen_dimmer_level", clamped).apply()
        _state.update { it.copy(screenDimmerLevel = clamped) }
    }

    private fun loadToolbarActions(): List<ToolbarAction> {
        val v4 = prefs.getString("toolbar_actions_v4", null)
        if (!v4.isNullOrBlank()) {
            return ToolbarAction.parseList(v4)
        }
        val legacyV3 = prefs.getString("toolbar_actions_v3", null)
        if (!legacyV3.isNullOrBlank()) {
            val parsed = ToolbarAction.parseList(legacyV3).toMutableList()
            if (!parsed.contains(ToolbarAction.HOME) && parsed.size < 6) {
                val insertIdx = when {
                    parsed.contains(ToolbarAction.FORWARD) -> parsed.indexOf(ToolbarAction.FORWARD) + 1
                    parsed.contains(ToolbarAction.BACK) -> parsed.indexOf(ToolbarAction.BACK) + 1
                    else -> 0
                }
                parsed.add(insertIdx.coerceIn(0, parsed.size), ToolbarAction.HOME)
                return parsed.distinct()
            }
            if (parsed.contains(ToolbarAction.HOME)) return parsed
        }
        return ToolbarAction.DefaultActions
    }

    fun setPreferNativeWebsiteDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean("prefer_native_website_dark_mode", enabled).apply()
        _state.update { it.copy(preferNativeWebsiteDarkMode = enabled) }
    }

    fun setHasSeenOnboarding(seen: Boolean) {
        prefs.edit().putBoolean("has_seen_onboarding_v2", seen).apply()
        _state.update { it.copy(hasSeenOnboarding = seen) }
    }

    fun setToolbarActions(actions: List<ToolbarAction>) {
        val clean = actions.distinct().ifEmpty { ToolbarAction.DefaultActions }
        prefs.edit().putString("toolbar_actions_v4", ToolbarAction.serializeList(clean)).apply()
        _state.update { it.copy(toolbarActions = clean) }
    }

    fun setDnsProvider(provider: DnsProvider) {
        prefs.edit().putString("dns_provider_v2", provider.id).apply()
        _state.update { it.copy(dnsProvider = provider) }
    }

    fun setCustomDnsAddress(address: String) {
        val clean = address.trim()
        prefs.edit().putString("custom_dns_address", clean).apply()
        _state.update { it.copy(customDnsAddress = clean) }
    }

    fun setDohWebViewFallback(enabled: Boolean) {
        prefs.edit().putBoolean("doh_webview_fallback", enabled).apply()
        _state.update { it.copy(dohWebViewFallback = enabled) }
    }

    fun setDnsPrefetchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("dns_prefetch_enabled", enabled).apply()
        _state.update { it.copy(dnsPrefetchEnabled = enabled) }
    }

    fun setOffscreenPreRaster(enabled: Boolean) {
        prefs.edit().putBoolean("offscreen_pre_raster_v2", enabled).apply()
        _state.update { it.copy(offscreenPreRaster = enabled) }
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
