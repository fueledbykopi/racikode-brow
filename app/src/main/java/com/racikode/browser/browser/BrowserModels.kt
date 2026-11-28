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
    val title: String = "Start Page",
    val url: String = "",
    val isPrivate: Boolean = false,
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
