package com.racikode.browser.browser

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler

enum class TabGroupMode {
    NORMAL,
    PRIVATE
}

enum class SafariBarLayout(
    val id: String,
    val displayName: String,
    val description: String
) {
    COMPACT("compact", "Compact", "iOS 26 floating Liquid Glass pill"),
    BOTTOM("bottom", "Bottom", "Floating pill with bottom toolbar"),
    TOP("top", "Top", "Address bar at top, controls at bottom");

    companion object {
        fun fromId(id: String?): SafariBarLayout {
            return entries.firstOrNull { it.id == id } ?: COMPACT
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
}
