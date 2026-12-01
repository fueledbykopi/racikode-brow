package com.racikode.browser.browser

import android.webkit.JavascriptInterface

class MediaPlaybackBridge(
    private val tabId: String,
    private val onMediaStateChangedCallback: (
        tabId: String,
        isPlaying: Boolean,
        title: String,
        artist: String,
        positionMs: Long,
        durationMs: Long
    ) -> Unit
) {
    @JavascriptInterface
    fun onMediaStateChanged(
        isPlaying: Boolean,
        title: String?,
        artist: String?,
        positionMs: Long,
        durationMs: Long
    ) {
        onMediaStateChangedCallback(
            tabId,
            isPlaying,
            title.orEmpty().trim(),
            artist.orEmpty().trim(),
            positionMs.coerceAtLeast(0L),
            durationMs.coerceAtLeast(0L)
        )
    }
}
