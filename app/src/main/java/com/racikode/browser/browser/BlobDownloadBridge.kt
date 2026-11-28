package com.racikode.browser.browser

import android.webkit.JavascriptInterface
import com.racikode.browser.download.AdvancedDownloadEngine

class BlobDownloadBridge(
    private val downloadEngine: AdvancedDownloadEngine
) {
    @JavascriptInterface
    fun saveBase64File(dataUri: String, suggestedName: String, mimeType: String) {
        downloadEngine.saveBase64Data(
            dataUri = dataUri,
            suggestedFileName = suggestedName.ifBlank { "download_file" },
            mimeType = mimeType.ifBlank { "application/octet-stream" }
        )
    }
}
