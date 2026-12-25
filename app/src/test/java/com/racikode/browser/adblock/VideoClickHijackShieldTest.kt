package com.racikode.browser.adblock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoClickHijackShieldTest {

    @Test
    fun blocksForcedMarketplaceAndStoreRedirectsFromStreamingSites() {
        val engine = AdBlockEngine()
        val streamingPage = "https://nontonfilm.example.com/watch/123"

        assertTrue(engine.isHijackOrForcedAppRedirect("shopee://product/123", streamingPage))
        assertTrue(engine.isHijackOrForcedAppRedirect("intent://open/#Intent;package=com.shopee.id;end", streamingPage))
        assertTrue(engine.isHijackOrForcedAppRedirect("market://details?id=com.example.game", streamingPage))
        assertTrue(engine.isHijackOrForcedAppRedirect("https://shope.ee/abc123", streamingPage))
        assertTrue(engine.isHijackOrForcedAppRedirect("https://s.shopee.co.id/xyz", streamingPage))
        assertTrue(engine.isHijackOrForcedAppRedirect("https://play.google.com/store/apps/details?id=com.spam", streamingPage))
    }

    @Test
    fun allowsSameSiteNavigationAndLegitShopeeSelfLinks() {
        val engine = AdBlockEngine()
        assertFalse(engine.isHijackOrForcedAppRedirect("https://nontonfilm.example.com/episode/2", "https://nontonfilm.example.com/episode/1"))
        assertFalse(engine.isHijackOrForcedAppRedirect("https://shopee.co.id/cart", "https://shopee.co.id/product/123"))
        assertFalse(engine.isHijackOrForcedAppRedirect("https://github.com/fueledbykopi/racikode-brow", "https://google.com"))
    }
}
