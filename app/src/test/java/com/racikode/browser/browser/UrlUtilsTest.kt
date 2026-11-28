package com.racikode.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun resolvesUrlsAndSearchQueries() {
        assertEquals("https://github.com", UrlUtils.resolveInput("github.com", SearchEngine.GOOGLE))
        assertEquals("http://localhost:8080/api", UrlUtils.resolveInput("localhost:8080/api", SearchEngine.GOOGLE))
        assertEquals("https://www.google.com/search?q=safari+ios+browser", UrlUtils.resolveInput("safari ios browser", SearchEngine.GOOGLE))
        assertEquals("https://search.brave.com/search?q=android+webview", UrlUtils.resolveInput("android webview", SearchEngine.BRAVE))
    }

    @Test
    fun extractsCleanDomainsAndUpgradesHttps() {
        assertEquals("youtube.com", UrlUtils.extractDomain("https://www.youtube.com/watch?v=123"))
        assertEquals("https://example.com/news", UrlUtils.upgradeToHttps("http://example.com/news"))
        assertNull(UrlUtils.upgradeToHttps("http://192.168.1.1/admin"))
        assertNull(UrlUtils.upgradeToHttps("https://already.secure.org"))
    }

    @Test
    fun extractsIntentFallbackUrl() {
        val intentUri = "intent://open/item#Intent;scheme=app;S.browser_fallback_url=https%3A%2F%2Fexample.com%2Ffallback;end"
        assertEquals("https://example.com/fallback", UrlUtils.extractIntentFallbackUrl(intentUri))
    }
}
