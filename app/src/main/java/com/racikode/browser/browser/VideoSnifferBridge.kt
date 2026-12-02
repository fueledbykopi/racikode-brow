package com.racikode.browser.browser

import android.webkit.JavascriptInterface

class VideoSnifferBridge(
    private val tabId: String,
    private val userAgentProvider: () -> String,
    private val onVideosDiscoveredCallback: (
        tabId: String,
        pageUrl: String,
        pageTitle: String,
        jsonPayload: String,
        userAgent: String
    ) -> Unit
) {
    @JavascriptInterface
    fun onVideosFound(pageUrl: String?, pageTitle: String?, jsonPayload: String?) {
        onVideosDiscoveredCallback(
            tabId,
            pageUrl.orEmpty().trim(),
            pageTitle.orEmpty().trim(),
            jsonPayload.orEmpty(),
            userAgentProvider()
        )
    }
}
