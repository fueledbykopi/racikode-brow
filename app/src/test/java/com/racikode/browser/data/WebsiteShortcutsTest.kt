package com.racikode.browser.data

import com.racikode.browser.adblock.AdBlockEngine
import com.racikode.browser.adblock.ResourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsiteShortcutsTest {

    @Test
    fun defaultShortcutsMatchRequestedChromeCleanSet() {
        val defaults = BrowserDatabase.DefaultShortcuts
        assertEquals(3, defaults.size)
        assertEquals("Gemini AI", defaults[0].title)
        assertTrue(defaults[0].url.contains("gemini.google.com"))
        assertEquals("YouTube", defaults[1].title)
        assertTrue(defaults[1].url.contains("youtube.com"))
        assertEquals("Google", defaults[2].title)
        assertTrue(defaults[2].url.contains("google.com"))
    }

    @Test
    fun bloomGatedExceptionAndHeuristicAdBlockStayAccurate() {
        val engine = AdBlockEngine()
        engine.loadFromLines(
            listOf(
                "||promo-tracker.example^",
                "@@/safe-promo-widget.js\$script",
                "/promo-widget.js\$script"
            )
        )
        // Exception rule still allows matching script via exceptionTokenBloom
        val allowed = engine.shouldBlock(
            requestUrl = "https://cdn.site.org/safe-promo-widget.js",
            pageUrl = "https://site.org/",
            resourceType = ResourceType.SCRIPT,
            precomputedPageHost = "site.org"
        )
        assertFalse(allowed.shouldBlock)

        // Bloom-indexed heuristic path still blocks unmistakable 3rd-party ad scripts
        val blockedHeuristic = engine.shouldBlock(
            requestUrl = "https://thirdparty.net/pagead/show_ads.js",
            pageUrl = "https://news.example/",
            resourceType = ResourceType.SCRIPT,
            precomputedPageHost = "news.example"
        )
        assertTrue(blockedHeuristic.shouldBlock)

        // Short fallback heuristic (/ad.js) still blocks 3rd-party ad script
        val blockedShort = engine.shouldBlock(
            requestUrl = "https://cdn-other.net/static/ad.js",
            pageUrl = "https://news.example/",
            resourceType = ResourceType.SCRIPT,
            precomputedPageHost = "news.example"
        )
        assertTrue(blockedShort.shouldBlock)
    }
}
