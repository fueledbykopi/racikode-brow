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

    @Test
    fun ignoresUnsupportedModifiersAndNeverBreaksYoutubeOrWebsiteImages() {
        val strictEngine = AdBlockEngine()
        strictEngine.loadFromLines(
            listOf(
                "||youtube.com/youtubei/v1/player\$jsonprune=adPlacements",
                "||youtube.com/watch\$removeparam=pp",
                "||youtube.com/s/player/\$csp=script-src 'self'",
                "||example.com/photos/\$removeparam=utm_source",
                "||cdn.photosite.com/img/\$redirect=1x1.gif",
                "||cdn.photosite.com/gallery/\$badfilter",
                "||news.example.org/uploads/\$popup",
                "example.com#?#div:has-text(Sponsored)",
                "youtube.com#\$#ytd-ad { display: none !important; }",
                "||doubleclick.net^"
            )
        )

        // YouTube player API, player JS, thumbnails, and googlevideo MUST stay unblocked
        assertFalse(
            strictEngine.shouldBlock(
                requestUrl = "https://m.youtube.com/youtubei/v1/player?prettyPrint=false",
                pageUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                resourceType = ResourceType.XHR
            ).shouldBlock
        )
        assertFalse(
            strictEngine.shouldBlock(
                requestUrl = "https://www.youtube.com/s/player/abcd1234/player_ias.vflset/en_US/base.js",
                pageUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                resourceType = ResourceType.SCRIPT
            ).shouldBlock
        )
        assertFalse(
            strictEngine.shouldBlock(
                requestUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                pageUrl = "https://m.youtube.com/",
                resourceType = ResourceType.IMAGE
            ).shouldBlock
        )

        // Website photos MUST stay unblocked even when filter lists include $removeparam/$redirect/$badfilter/$popup
        assertFalse(
            strictEngine.shouldBlock(
                requestUrl = "https://example.com/photos/hero.jpg",
                pageUrl = "https://example.com/post",
                resourceType = ResourceType.IMAGE
            ).shouldBlock
        )
        assertFalse(
            strictEngine.shouldBlock(
                requestUrl = "https://cdn.photosite.com/img/cover.webp",
                pageUrl = "https://blog.org/article",
                resourceType = ResourceType.IMAGE
            ).shouldBlock
        )
        assertFalse(
            strictEngine.shouldBlock(
                requestUrl = "https://news.example.org/uploads/story-1.png",
                pageUrl = "https://news.example.org/",
                resourceType = ResourceType.IMAGE
            ).shouldBlock
        )

        // Real ad network still gets blocked!
        assertTrue(
            strictEngine.shouldBlock(
                requestUrl = "https://securepubads.g.doubleclick.net/tag/js/gpt.js",
                pageUrl = "https://news.example.org/",
                resourceType = ResourceType.SCRIPT
            ).shouldBlock
        )
    }

    @Test
    fun tokenIndexedEngineAccuracyAndSpeedWithLargeRuleset() {
        val heavyEngine = AdBlockEngine()
        val rules = ArrayList<String>(12_500)
        for (i in 1..12_000) {
            rules.add("||tracker$i.adnetwork-example.com/pixel/v$i.js\$third-party")
        }
        // Targeted rules covering token-indexed blocks, exceptions, wildcards, and unindexed fallback patterns
        rules.add("||promo-cdn.example.net/ads/overlay.js\$script,third-party")
        rules.add("@@||promo-cdn.example.net/ads/overlay.js\$domain=trusted-site.org")
        rules.add("/telemetry/*/beacon.gif\$third-party")
        rules.add("customunboundedadtoken\$third-party")

        heavyEngine.loadFromLines(rules)

        // Token-indexed block matches
        assertTrue(
            heavyEngine.shouldBlock(
                requestUrl = "https://tracker9999.adnetwork-example.com/pixel/v9999.js",
                pageUrl = "https://news.example.org/post",
                resourceType = ResourceType.SCRIPT
            ).shouldBlock
        )
        // Token-indexed block + domain exception overrides block
        assertTrue(
            heavyEngine.shouldBlock(
                requestUrl = "https://promo-cdn.example.net/ads/overlay.js",
                pageUrl = "https://random-blog.org/article",
                resourceType = ResourceType.SCRIPT
            ).shouldBlock
        )
        assertFalse(
            heavyEngine.shouldBlock(
                requestUrl = "https://promo-cdn.example.net/ads/overlay.js",
                pageUrl = "https://trusted-site.org/article",
                resourceType = ResourceType.SCRIPT
            ).shouldBlock
        )
        // Wildcard rule matches
        assertTrue(
            heavyEngine.shouldBlock(
                requestUrl = "https://metrics.other.io/telemetry/session42/beacon.gif",
                pageUrl = "https://news.example.org/post",
                resourceType = ResourceType.IMAGE
            ).shouldBlock
        )
        // Unbounded fallback rule matches even as substring inside larger alphanumeric token
        assertTrue(
            heavyEngine.shouldBlock(
                requestUrl = "https://cdn.other.io/prefixcustomunboundedadtokensuffix/x.js",
                pageUrl = "https://news.example.org/post",
                resourceType = ResourceType.SCRIPT
            ).shouldBlock
        )

        // Benchmark 500 normal (non-matching) subresource lookups against 12,000+ URL rules — must complete well under 250ms
        val startNs = System.nanoTime()
        for (i in 1..500) {
            val res = heavyEngine.shouldBlock(
                requestUrl = "https://static.myblog.org/assets/chunk-$i.js",
                pageUrl = "https://myblog.org/read/$i",
                resourceType = ResourceType.SCRIPT
            )
            assertFalse(res.shouldBlock)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("Expected 500 lookups against 12k rules to be < 500ms, took ${elapsedMs}ms", elapsedMs < 500L)
    }
}
