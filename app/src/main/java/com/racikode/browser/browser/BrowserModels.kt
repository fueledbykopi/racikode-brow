package com.racikode.browser.browser

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler

enum class ToolbarAction(
    val id: String,
    val label: String,
    val description: String
) {
    BACK("back", "Back", "Kembali ke halaman sebelumnya"),
    FORWARD("forward", "Forward", "Maju ke halaman berikutnya"),
    HOME("home", "Home", "Buka Start Page"),
    NEW_TAB("new_tab", "New Tab", "Buat tab baru di grup aktif"),
    TABS("tabs", "Tabs", "Buka daftar tab & Tab Groups"),
    PRIVATE_SWITCH("private_switch", "Private", "Pindah cepat Normal ↔ Private"),
    BOOKMARKS("bookmarks", "Bookmarks", "Buka Bookmarks & History"),
    DOWNLOADS("downloads", "Downloads", "Buka Download Manager"),
    SHIELDS("shields", "Shields", "Status & pengaturan Ad Blocker"),
    EYE_CARE("eye_care", "Eye Care", "Mode Eye Care & Screen Dimmer"),
    DARK_MODE("dark_mode", "Dark Web", "Toggle Force Dark Mode situs"),
    RELOAD("reload", "Reload", "Muat ulang / hentikan halaman"),
    READER("reader", "Reader", "Mode baca artikel bersih"),
    SETTINGS("settings", "Settings", "Buka pengaturan browser"),
    MORE("more", "Menu", "Buka menu cepat (•••)");

    companion object {
        // Clean 6-icon toolbar with Home: <  >  Home  Tabs  Bookmarks  •••
        val DefaultActions = listOf(
            BACK,
            FORWARD,
            HOME,
            TABS,
            BOOKMARKS,
            MORE
        )

        val CompactPreset = listOf(BACK, HOME, TABS, MORE)
        val PowerUserPreset = listOf(BACK, HOME, TABS, EYE_CARE, BOOKMARKS, MORE)
        val PrivacyPreset = listOf(BACK, HOME, SHIELDS, PRIVATE_SWITCH, TABS, MORE)
        val ClassicSafariPreset = listOf(BACK, FORWARD, HOME, TABS, BOOKMARKS, MORE)

        fun fromId(id: String): ToolbarAction? = entries.firstOrNull { it.id == id }

        fun parseList(raw: String?): List<ToolbarAction> {
            if (raw.isNullOrBlank()) return DefaultActions
            val parsed = raw.split(',')
                .map { it.trim() }
                .filter { it != "share" }
                .mapNotNull { fromId(it) }
                .distinct()
            return if (parsed.size >= 2) parsed else DefaultActions
        }

        fun serializeList(actions: List<ToolbarAction>): String {
            return actions.distinct().joinToString(",") { it.id }
        }
    }
}

enum class EyeCarePreset(
    val label: String,
    val warmth: Float,
    val dimmer: Float
) {
    READING("Reading", 0.25f, 0.08f),
    EVENING("Evening", 0.45f, 0.24f),
    DEEP_NIGHT("Deep Night", 0.65f, 0.52f)
}

enum class TabGroupMode {
    NORMAL,
    PRIVATE
}

enum class SafariBarLayout(
    val id: String,
    val displayName: String,
    val description: String
) {
    SLIM_TOP("slim_top", "Minimalis Atas", "Bar langsing bersih di atas saja, 0% nutupin bawah"),
    TOP("top", "Top", "Address pill at top, Safari dock at bottom"),
    COMPACT("compact", "Compact", "iOS 26 single floating Liquid Glass row"),
    BOTTOM("bottom", "Classic Safari", "Latest iOS Safari pill + 5-icon bottom bar");

    companion object {
        fun fromId(id: String?): SafariBarLayout {
            return entries.firstOrNull { it.id == id } ?: TOP
        }
    }
}

enum class ChromeUiStyle(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String
) {
    SAFARI_DYNAMIC_CAPSULE(
        id = "safari_dynamic_capsule",
        displayName = "Safari Dynamic",
        badge = "#2",
        description = "Kapsul Safari atas + tab aktif melebar (judul & ×)"
    ),
    SMOKED_GLASS_DOCK(
        id = "smoked_glass_dock",
        displayName = "Smoked Dock",
        badge = "#3",
        description = "Header kaca + dock 2 tingkat squircle ala iOS"
    ),
    IOS26_SPLIT_GLASS(
        id = "ios26_split_glass",
        displayName = "iOS 26 Islands",
        badge = "#4",
        description = "Orb kaca melayang + pulau tombol tab terpisah"
    ),
    SAFARI_SEGMENTED_PILL(
        id = "safari_segmented_pill",
        displayName = "Safari Segmented",
        badge = "#5",
        description = "Bar atas tipis + strip pil judul + tombol + biru"
    ),
    CHROME_CLASSIC(
        id = "chrome_classic",
        displayName = "Chrome Classic",
        badge = "M3",
        description = "Tampilan Material 3 Chrome klasik"
    );

    companion object {
        fun fromId(id: String?): ChromeUiStyle {
            return entries.firstOrNull { it.id == id } ?: SAFARI_DYNAMIC_CAPSULE
        }
    }
}

data class TabGroup(
    val id: String,
    val name: String,
    val isPrivate: Boolean = false,
    val isDefault: Boolean = false,
    val colorHex: Long = 0xFF007AFF,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_GROUP_ID = "default"
        const val PRIVATE_GROUP_ID = "private"

        val DefaultGroup = TabGroup(
            id = DEFAULT_GROUP_ID,
            name = "Tabs",
            isPrivate = false,
            isDefault = true,
            colorHex = 0xFF007AFF,
            createdAt = 0L
        )

        val PrivateGroup = TabGroup(
            id = PRIVATE_GROUP_ID,
            name = "Private",
            isPrivate = true,
            isDefault = false,
            colorHex = 0xFF8E8E93,
            createdAt = 1L
        )

        val PaletteColors = listOf(
            0xFF007AFFL, // iOS Blue
            0xFFAF52DEL, // iOS Purple
            0xFFFF2D55L, // iOS Pink
            0xFFFF9500L, // iOS Orange
            0xFF34C759L, // iOS Green
            0xFF5AC8FAL, // iOS Teal
            0xFFD4AF37L  // Luxury Gold
        )
    }
}

enum class SearchEngine(
    val id: String,
    val displayName: String,
    val searchUrlTemplate: String
) {
    GOOGLE("google", "Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    BRAVE("brave", "Brave Search", "https://search.brave.com/search?q=%s"),
    BING("bing", "Bing", "https://www.bing.com/search?q=%s"),
    YANDEX("yandex", "Yandex", "https://yandex.com/search/?text=%s"),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/do/search?q=%s");

    companion object {
        fun fromId(id: String?): SearchEngine {
            return entries.firstOrNull { it.id == id } ?: GOOGLE
        }
    }
}

data class BrowserTab(
    val id: String,
    val groupId: String = TabGroup.DEFAULT_GROUP_ID,
    val title: String = "Start Page",
    val url: String = "",
    val isPrivate: Boolean = false,
    val isPinned: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isReaderMode: Boolean = false,
    val textZoom: Int = 100,
    val favicon: Bitmap? = null,
    val thumbnail: Bitmap? = null,
    val isStartPage: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class FindInPageState(
    val isActive: Boolean = false,
    val query: String = "",
    val currentMatch: Int = 0,
    val totalMatches: Int = 0
)

sealed interface WebDialogRequest {
    data class JsAlert(
        val url: String,
        val message: String,
        val result: JsResult
    ) : WebDialogRequest

    data class JsConfirm(
        val url: String,
        val message: String,
        val result: JsResult
    ) : WebDialogRequest

    data class JsPrompt(
        val url: String,
        val message: String,
        val defaultValue: String,
        val result: JsPromptResult
    ) : WebDialogRequest

    data class SslWarning(
        val url: String,
        val error: SslError,
        val handler: SslErrorHandler
    ) : WebDialogRequest

    data class WebPermission(
        val origin: String,
        val resources: List<String>,
        val request: PermissionRequest
    ) : WebDialogRequest

    data class GeolocationPrompt(
        val origin: String,
        val callback: GeolocationPermissions.Callback
    ) : WebDialogRequest

    data class LinkContextMenu(
        val url: String?,
        val imageUrl: String?,
        val title: String?
    ) : WebDialogRequest

    data class ExternalAppPrompt(
        val sourceDomain: String,
        val targetUrl: String,
        val appName: String?,
        val packageName: String?,
        val fallbackUrl: String?,
        val onAllow: () -> Unit,
        val onFallback: (() -> Unit)? = null
    ) : WebDialogRequest
}
