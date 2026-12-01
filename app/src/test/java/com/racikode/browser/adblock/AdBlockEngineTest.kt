package com.racikode.browser.adblock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdBlockEngineTest {

    private lateinit var engine: AdBlockEngine

    @Before
    fun setup() {
        engine = AdBlockEngine()
        engine.loadFromLines(
            listOf(
                "! Sample rules",
                "||doubleclick.net^",
                "||googlesyndication.com^",
                "||popads.net^",
                "||google-analytics.com^",
                "@@||fonts.googleapis.com^",
                "/prebid.js\$third-party",
                "/ads/*/banner.js\$script,third-party",
                "0.0.0.0 taboola.com",
                "##.adsbygoogle",
                "youtube.com##ytd-ad-slot-renderer",
                "example.com#@#.adsbygoogle"
            )
        )
    }

    @Test
    fun blocksAdDomainAndSubdomains() {
        val d1 = engine.shouldBlock(
            requestUrl = "https://doubleclick.net/ad.js",
            pageUrl = "https://news.example.org/article",
            resourceType = ResourceType.SCRIPT
        )
        assertTrue(d1.shouldBlock)

        val d2 = engine.shouldBlock(
            requestUrl = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
            pageUrl = "https://news.example.org/article",
            resourceType = ResourceType.SCRIPT
        )
        assertTrue(d2.shouldBlock)

        val d3 = engine.shouldBlock(
            requestUrl = "https://cdn.taboola.com/libtrc/impl.js",
            pageUrl = "https://news.example.org/article",
            resourceType = ResourceType.SCRIPT
        )
        assertTrue(d3.shouldBlock)
    }

    @Test
    fun respectsAllowlistExceptions() {
        val allowed = engine.shouldBlock(
            requestUrl = "https://fonts.googleapis.com/css2?family=Inter",
            pageUrl = "https://example.org",
            resourceType = ResourceType.STYLESHEET
        )
        assertFalse(allowed.shouldBlock)
    }

    @Test
    fun respectsThirdPartyUrlRules() {
        val thirdParty = engine.shouldBlock(
            requestUrl = "https://cdn.other.com/assets/prebid.js",
            pageUrl = "https://publisher.org/story",
            resourceType = ResourceType.SCRIPT
        )
        assertTrue(thirdParty.shouldBlock)

        val firstParty = engine.shouldBlock(
            requestUrl = "https://publisher.org/assets/prebid.js",
            pageUrl = "https://publisher.org/story",
            resourceType = ResourceType.SCRIPT
        )
        assertFalse(firstParty.shouldBlock)
    }

    @Test
    fun buildsCosmeticCssWithSiteSpecificAndExceptions() {
        val ytCss = engine.getCosmeticCss("m.youtube.com")
        assertTrue(ytCss.contains(".adsbygoogle"))
        assertTrue(ytCss.contains("ytd-ad-slot-renderer"))

        val exceptedCss = engine.getCosmeticCss("example.com")
        assertFalse(exceptedCss.contains(".adsbygoogle"))
    }

    @Test
    fun detectsPopunderRedirectHosts() {
        assertTrue(engine.isPopupOrAdRedirect("https://serve.popads.net/pop.js", "https://site.org"))
        assertFalse(engine.isPopupOrAdRedirect("https://site.org/next-page", "https://site.org"))
    }

    @Test
    fun blocksHeuristicAdSubdomainsAndYoutubeAdEndpoints() {
        val heuristicHost = engine.shouldBlock(
            requestUrl = "https://adserver.randomnetwork.xyz/banner.js",
            pageUrl = "https://article.example.org/read",
            resourceType = ResourceType.SCRIPT
        )
        assertTrue(heuristicHost.shouldBlock)

        val ytAd = engine.shouldBlock(
            requestUrl = "https://www.youtube.com/api/stats/ads?v=123",
            pageUrl = "https://m.youtube.com/watch?v=123",
            resourceType = ResourceType.XHR
        )
        assertTrue(ytAd.shouldBlock)

        val safeCdn = engine.shouldBlock(
            requestUrl = "https://cdn.jsdelivr.net/npm/vue@3/dist/vue.global.js",
            pageUrl = "https://app.example.org",
            resourceType = ResourceType.SCRIPT
        )
        assertFalse(safeCdn.shouldBlock)
    }

    @Test
    fun supportsWildcardRulesAndResourceTypeScoping() {
        val blockedScript = engine.shouldBlock(
            requestUrl = "https://cdn.thirdparty.net/ads/promo2026/banner.js",
            pageUrl = "https://news.example.org",
            resourceType = ResourceType.SCRIPT
        )
        assertTrue(blockedScript.shouldBlock)

        val allowedImage = engine.shouldBlock(
            requestUrl = "https://cdn.thirdparty.net/ads/promo2026/banner.js",
            pageUrl = "https://news.example.org",
            resourceType = ResourceType.IMAGE
        )
        assertFalse(allowedImage.shouldBlock)
    }

    @Test
    fun protectsWidevineDrmAndStreamingHosts() {
        val widevine = engine.shouldBlock(
            requestUrl = "https://license.widevine.com/cenc/getlicense",
            pageUrl = "https://www.netflix.com/watch/123",
            resourceType = ResourceType.XHR
        )
        assertFalse(widevine.shouldBlock)

        val netflixMedia = engine.shouldBlock(
            requestUrl = "https://ipv4-c001.nflxvideo.net/range/0-100",
            pageUrl = "https://www.netflix.com/watch/123",
            resourceType = ResourceType.MEDIA
        )
        assertFalse(netflixMedia.shouldBlock)
    }
}
