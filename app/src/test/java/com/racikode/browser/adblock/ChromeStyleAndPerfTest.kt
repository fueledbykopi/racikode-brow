package com.racikode.browser.adblock

import com.racikode.browser.browser.ChromeUiStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeStyleAndPerfTest {

    @Test
    fun chromeUiStyleRoundTripsAllFourIosOptionsAndClassic() {
        assertEquals(ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE, ChromeUiStyle.fromId(null))
        assertEquals(ChromeUiStyle.SAFARI_DYNAMIC_CAPSULE, ChromeUiStyle.fromId("unknown"))
        for (style in ChromeUiStyle.entries) {
            assertEquals(style, ChromeUiStyle.fromId(style.id))
        }
        assertTrue(ChromeUiStyle.entries.size == 5)
    }

    @Test
    fun webScriptsCachesDocStartAndOmitsFallbackWhenNotNeeded() {
        val doc1 = WebScripts.buildDocumentStartScript(
            enableShields = true,
            enableAntiFingerprint = true,
            enableVideoClickHijack = true,
            enableBackgroundMedia = true,
            preferDarkColorScheme = true
        )
        val doc2 = WebScripts.buildDocumentStartScript(
            enableShields = true,
            enableAntiFingerprint = true,
            enableVideoClickHijack = true,
            enableBackgroundMedia = true,
            preferDarkColorScheme = true
        )
        assertTrue(doc1 === doc2)
        // Verifies zero-overhead guarded JSON.parse & XHR /youtubei/v1/player ad pruning are active
        assertTrue(doc1.contains("origJsonParse"))
        assertTrue(doc1.contains("__bgIsYtPlayer"))
        assertTrue(doc1.contains("\"adPlacements\""))

        val leanPageJs = WebScripts.buildPageShieldsScript(
            cosmeticCss = "",
            enableCosmetic = true,
            enableAntiAdblock = true,
            enableAntiFingerprint = true,
            enableYoutubeAdSkip = true,
            enableVideoClickHijack = true,
            forceDarkWeb = false,
            preferNativeDark = true,
            enableBackgroundMedia = true,
            enableDnsPrefetch = true,
            includeDocumentStartFallback = false
        )
        val fullFallbackJs = WebScripts.buildPageShieldsScript(
            cosmeticCss = "",
            enableCosmetic = true,
            enableAntiAdblock = true,
            enableAntiFingerprint = true,
            enableYoutubeAdSkip = true,
            enableVideoClickHijack = true,
            forceDarkWeb = false,
            preferNativeDark = true,
            enableBackgroundMedia = true,
            enableDnsPrefetch = true,
            includeDocumentStartFallback = true
        )
        // Lean post-commit script must omit the heavy document-start fallback while keeping instant MutationObserver YT skip
        assertFalse(leanPageJs.contains("__bgYtPruner"))
        assertTrue(leanPageJs.contains("playerObs.observe"))
        assertTrue(leanPageJs.length < fullFallbackJs.length / 2)
    }

    @Test
    fun adBlockSubdomainBucketsAndDecisionCacheWorkAccurately() {
        val engine = AdBlockEngine()
        val blockedFirst = engine.shouldBlock(
            requestUrl = "https://ads.example-network.com/banner.js",
            pageUrl = "https://news.example.org/article",
            resourceType = ResourceType.SCRIPT,
            globalShieldsEnabled = true
        )
        val blockedCached = engine.shouldBlock(
            requestUrl = "https://ads.example-network.com/banner.js",
            pageUrl = "https://news.example.org/article",
            resourceType = ResourceType.SCRIPT,
            globalShieldsEnabled = true
        )
        assertTrue(blockedFirst.shouldBlock)
        assertTrue(blockedCached.shouldBlock)

        // Allowlisting must immediately invalidate the decision cache
        engine.addCustomAllowDomain("ads.example-network.com")
        val afterAllow = engine.shouldBlock(
            requestUrl = "https://ads.example-network.com/banner.js",
            pageUrl = "https://news.example.org/article",
            resourceType = ResourceType.SCRIPT,
            globalShieldsEnabled = true
        )
        assertFalse(afterAllow.shouldBlock)
    }
}
