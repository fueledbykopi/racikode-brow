package com.racikode.browser.adblock

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * Ultra-aggressive multi-layered Ad & Tracker Blocker engine for BrowserGuweh.
 * Combines:
 * 1. Exact + suffix domain HashSet matching (EasyList, EasyPrivacy, uBlock, AdGuard, Peter Lowe, ABPindo)
 * 2. Exception allowlisting (@@||) + safe core CDN/Auth/Payment protection
 * 3. URL pattern + $third-party/$domain rules
 * 4. Heuristic 3rd-party ad-subdomain & ad-path detection (catches rotating ad domains!)
 * 5. Popunder / redirect network blocking
 * 6. Global & site-specific cosmetic CSS rules
 */
class AdBlockEngine(
    private val initialTotalBlocked: Long = 0L,
    private val initialBytesSaved: Long = 0L,
    private val initialHttpsUpgrades: Long = 0L,
    private val onStatsPersisted: ((totalBlocked: Long, bytesSaved: Long, httpsUpgrades: Long) -> Unit)? = null
) {
    private val snapshotRef = AtomicReference(FilterSnapshot())
    private val customBlockedDomains = ConcurrentHashMap.newKeySet<String>()
    private val customAllowedDomains = ConcurrentHashMap.newKeySet<String>()
    private val cosmeticCssCache = ConcurrentHashMap<String, String>()
    // Bounded 512-entry O(1) decision cache for repeated subresource URLs on SPA sites (YouTube, Google, etc.)
    private val decisionCache = ConcurrentHashMap<String, BlockDecision>(512)

    private val indexStopTokens = hashSetOf(
        "http", "https", "www", "com", "net", "org", "html", "htm",
        "php", "jsp", "asp", "cdn", "img", "static", "assets", "api", "app", "web", "src"
    )

    private val _stats = MutableStateFlow(
        AdBlockStats(
            totalBlockedCount = initialTotalBlocked,
            estimatedBytesSaved = initialBytesSaved,
            httpsUpgradesCount = initialHttpsUpgrades
        )
    )
    val stats: StateFlow<AdBlockStats> = _stats.asStateFlow()

    private val heuristicAdSubdomainPrefixes = listOf(
        "ads.", "ad.", "adx.", "ad1.", "ad2.", "ad3.", "ad4.", "ads-", "ad-",
        "adserver.", "adserver-", "adservice.", "adsystem.", "adnetwork.", "adclick.",
        "adtrack.", "admanager.", "adserving.", "adengine.", "adtag.", "adtech.",
        "adsrv.", "adcdn.", "adimg.", "admedia.", "adframe.", "adnxs.", "adslot.",
        "cdn-ads.", "static-ads.", "mobileads.", "mads.", "nativeads.", "videoads.", "video-ads.",
        "pagead.", "pagead2.", "pubads.", "securepubads.", "s-ads.",
        "pop.", "pops.", "popunder.", "popads.", "popcash.", "pu.",
        "banner.", "banners.", "syndication.", "prebid.", "bid.", "bidding.", "rtb.", "ssp.", "dsp.",
        "vast.", "vpaid.", "pixel.", "pixels.",
        "tracker.", "trackers.", "telemetry.", "beacon.", "beacons.", "collect.",
        "metrics.", "analytics.", "clicktrack.", "sponsored.", "promo-ads.", "trk.", "trc.", "yield."
    )

    // O(1) first-char bucket index for heuristicAdSubdomainPrefixes (avoids 64 linear startsWith scans on every allowed request!)
    private val heuristicSubdomainByFirstChar: Array<Array<String>?> = Array<Array<String>?>(128) { null }.apply {
        val grouped = HashMap<Int, MutableList<String>>(24)
        for (prefix in heuristicAdSubdomainPrefixes) {
            val ch = prefix[0].code
            if (ch in 0..127) grouped.getOrPut(ch) { ArrayList(6) }.add(prefix)
        }
        grouped.forEach { (ch, list) -> this[ch] = list.toTypedArray() }
    }

    private val heuristicAdPathTokens = listOf(
        "/pagead/", "/pagead2/", "/adsbygoogle", "/pubads_impl", "/gpt.js", "/gpt/pubads",
        "/adserver/", "/adservice/", "/adsystem/", "/admanager/", "/adunit", "/adslot",
        "/ads.js", "/ad.js", "/ads.min.js", "/advert.js", "/adverts.js", "/show_ads.js", "/ad_status.js",
        "/popunder", "/popads", "/popcash", "/adframe", "/adbanner", "/ad_banner", "/ad-banner",
        "/prebid.js", "/prebid.min.js", "/pbjs.js", "/ima3.js", "/imasdk", "/abg.js", "/osd.js", "/sodar",
        "/interstitial-ad", "/interstitial.", "/banner_ads/", "/ads/banners/", "/native-ads", "/inread", "/outstream",
        "/vast.xml", "/vmap.xml", "/preroll", "/midroll", "/adbreak", "/ad_break",
        "youtube.com/pagead/", "youtube.com/ptracking", "youtube.com/pcs/activeview",
        "youtube.com/api/stats/ads", "youtube.com/get_midroll_", "youtube.com/api/stats/qoe?adformat=",
        "youtube.com/get_video_info?adformat=", "/youtubei/v1/log_event", "/youtubei/v1/ad_",
        "/pagead/interaction", "/fbevents.js", "/gtm.js?id=", "/gtag/js?id=", "/analytics.js",
        "/j/collect", "/g/collect", "/outbrain", "/taboola", "mgid.com/",
        "/adsterra", "/exoclick", "/propellerads", "/clickadu", "/hilltopads", "/monetag",
        "/juicyads", "/trafficjunky", "/revcontent", "/adskeeper", "/bidgear",
        "/pop.js", "/pops.js", "/pu.js", "/popunder.js", "/clicktrack", "/sponsored-content"
    )

    // Pre-indexed Bloom-gated map for heuristicAdPathTokens (replaces 75 linear URL contains() scans on every allowed request!)
    private val heuristicTokenBloom: StringBloomFilter
    private val heuristicByKeyword: Map<String, List<String>>
    private val heuristicShortFallback: List<String>

    init {
        val map = HashMap<String, MutableList<String>>(64)
        val fallback = ArrayList<String>(4)
        val bloom = StringBloomFilter.create(1 shl 14) // 2 KB bitset
        for (pattern in heuristicAdPathTokens) {
            var bestKw = ""
            var start = -1
            for (i in 0..pattern.length) {
                val c = if (i < pattern.length) pattern[i] else '/'
                val isWord = (c in 'a'..'z') || (c in '0'..'9')
                if (isWord) {
                    if (start < 0) start = i
                } else if (start >= 0) {
                    val segLen = i - start
                    if (segLen >= 3 && segLen > bestKw.length) {
                        val candidate = pattern.substring(start, i)
                        if (candidate != "com" && candidate != "xml" && candidate != "min" && candidate != "api") {
                            bestKw = candidate
                        }
                    }
                    start = -1
                }
            }
            if (bestKw.length >= 3) {
                map.getOrPut(bestKw) { ArrayList(2) }.add(pattern)
                bloom.add(bestKw)
            } else {
                fallback.add(pattern)
            }
        }
        heuristicTokenBloom = bloom
        heuristicByKeyword = map
        heuristicShortFallback = fallback
    }

    private val safeCoreDomains = hashSetOf(
        "accounts.google.com", "apis.google.com", "fonts.googleapis.com",
        "fonts.gstatic.com", "www.gstatic.com", "gstatic.com",
        "challenges.cloudflare.com", "hcaptcha.com", "js.hcaptcha.com",
        "github.com", "githubusercontent.com", "githubassets.com",
        "cdn.jsdelivr.net", "cdnjs.cloudflare.com", "unpkg.com",
        "stripe.com", "js.stripe.com", "paypal.com", "midtrans.com", "xendit.co",
        // Essential streaming & Widevine DRM license/media hosts
        "widevine.com", "license.widevine.com", "proxy.uat.widevine.com",
        "nflxvideo.net", "nflxso.net", "nflxext.com", "nflximg.net",
        "scdn.co", "spotify.com", "audio-ak-spotify-com.akamaized.net",
        "ytimg.com", "ggpht.com", "googlevideo.com", "googleusercontent.com",
        "yt3.ggpht.com", "i.ytimg.com", "s.ytimg.com"
    )

    private fun isProtectedYouTubePlaybackRequest(reqHost: String, lowerUrl: String): Boolean {
        if (reqHost != "youtube.com" && !reqHost.endsWith(".youtube.com") && reqHost != "youtu.be") {
            return false
        }
        // Explicitly allow YouTube ad endpoints to be blocked normally
        if (lowerUrl.contains("/pagead/") ||
            lowerUrl.contains("/ptracking") ||
            lowerUrl.contains("/pcs/activeview") ||
            lowerUrl.contains("/api/stats/ads") ||
            lowerUrl.contains("/get_midroll_") ||
            lowerUrl.contains("/youtubei/v1/ad_") ||
            lowerUrl.contains("/youtubei/v1/log_event") ||
            lowerUrl.contains("adformat=")
        ) {
            return false
        }
        return lowerUrl.contains("/youtubei/v1/player") ||
            lowerUrl.contains("/youtubei/v1/next") ||
            lowerUrl.contains("/youtubei/v1/browse") ||
            lowerUrl.contains("/youtubei/v1/search") ||
            lowerUrl.contains("/youtubei/v1/guide") ||
            lowerUrl.contains("/youtubei/v1/reel/") ||
            lowerUrl.contains("/s/player/") ||
            lowerUrl.contains("/s/desktop/") ||
            lowerUrl.contains("/s/m/") ||
            lowerUrl.contains("/s/kids/") ||
            lowerUrl.contains("/api/timedtext") ||
            lowerUrl.contains("/watch") ||
            lowerUrl.contains("/shorts/")
    }

    /**
     * Fast synchronous bootstrap (<5ms) loading only built-in core assets so Application.onCreate()
     * never blocks the Main UI Thread reading hundreds of thousands of cached lines.
     */
    fun initializeCoreAssetsOnly(context: Context) {
        val lines = ArrayList<String>(1200)
        readCoreAssetLines(context, lines)
        compileLines(lines)
    }

    fun initializeFromContext(context: Context) {
        val cacheDir = File(context.filesDir, "adblock_cache")
        val txtFiles = if (cacheDir.exists()) {
            cacheDir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
                ?.sortedBy { it.name }
                .orEmpty()
        } else emptyList()

        val fingerprint = computeCacheFingerprint(txtFiles)
        val binCacheFile = File(context.filesDir, "adblock_snapshot_v2.bin")
        if (binCacheFile.exists()) {
            val loaded = loadSnapshotFromBinaryCache(binCacheFile, fingerprint)
            if (loaded != null) {
                snapshotRef.set(loaded)
                cosmeticCssCache.clear()
                decisionCache.clear()
                _stats.update { it.copy(activeRulesCount = loaded.totalRuleCount) }
                return
            }
        }

        val lines = ArrayList<String>(4000)
        readCoreAssetLines(context, lines)
        for (file in txtFiles) {
            runCatching {
                file.inputStream().use { stream -> readLinesInto(stream, lines) }
            }
        }
        val compiled = compileLines(lines)
        saveSnapshotToBinaryCache(binCacheFile, fingerprint, compiled)
    }

    private fun computeCacheFingerprint(files: List<File>): Long {
        var hash = 0x4247_2401L
        for (f in files) {
            hash = hash * 31L + f.name.hashCode().toLong()
            hash = hash * 31L + f.length()
            hash = hash * 31L + f.lastModified()
        }
        return hash
    }

    private fun saveSnapshotToBinaryCache(file: File, fingerprint: Long, snap: FilterSnapshot) {
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            java.io.DataOutputStream(java.io.BufferedOutputStream(tmp.outputStream(), 32768)).use { out ->
                out.writeInt(0x42474144) // Magic "BGAD"
                out.writeInt(2) // Format version 2
                out.writeLong(fingerprint)
                out.writeInt(snap.totalRuleCount)

                out.writeInt(snap.blockedDomains.size)
                for (d in snap.blockedDomains) out.writeUTF(d)

                out.writeInt(snap.exceptionDomains.size)
                for (d in snap.exceptionDomains) out.writeUTF(d)

                writeTokenRuleMap(out, snap.exceptionByToken)
                writeRuleList(out, snap.fallbackExceptions)
                writeTokenRuleMap(out, snap.blockByToken)
                writeRuleList(out, snap.fallbackBlocks)

                out.writeInt(snap.globalCosmeticSelectors.size)
                for (sel in snap.globalCosmeticSelectors) out.writeUTF(sel)

                out.writeInt(snap.domainCosmeticSelectors.size)
                for ((dom, sels) in snap.domainCosmeticSelectors) {
                    out.writeUTF(dom)
                    out.writeInt(sels.size)
                    for (s in sels) out.writeUTF(s)
                }

                out.writeInt(snap.domainCosmeticExceptions.size)
                for ((dom, sels) in snap.domainCosmeticExceptions) {
                    out.writeUTF(dom)
                    out.writeInt(sels.size)
                    for (s in sels) out.writeUTF(s)
                }
            }
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    private fun loadSnapshotFromBinaryCache(file: File, expectedFingerprint: Long): FilterSnapshot? {
        return runCatching {
            java.io.DataInputStream(java.io.BufferedInputStream(file.inputStream(), 32768)).use { inp ->
                if (inp.readInt() != 0x42474144) return null
                if (inp.readInt() != 2) return null
                if (inp.readLong() != expectedFingerprint) return null
                val totalRuleCount = inp.readInt()

                val blockedCount = inp.readInt()
                val blockedDomains = HashSet<String>((blockedCount * 4) / 3 + 16)
                val domainBloom = StringBloomFilter.create(1 shl 20) // 128 KB bitset
                repeat(blockedCount) {
                    val d = inp.readUTF()
                    blockedDomains.add(d)
                    domainBloom.add(d)
                }

                val excCount = inp.readInt()
                val exceptionDomains = HashSet<String>((excCount * 4) / 3 + 16)
                repeat(excCount) { exceptionDomains.add(inp.readUTF()) }

                val excTokenBloom = StringBloomFilter.create(1 shl 16) // 8 KB bitset
                val exceptionByToken = readTokenRuleMap(inp, excTokenBloom)
                val fallbackExceptions = readRuleList(inp)
                val tokenBloom = StringBloomFilter.create(1 shl 19) // 64 KB bitset
                val blockByToken = readTokenRuleMap(inp, tokenBloom)
                val fallbackBlocks = readRuleList(inp)

                val globalCosCount = inp.readInt()
                val globalCos = ArrayList<String>(globalCosCount)
                repeat(globalCosCount) { globalCos.add(inp.readUTF()) }

                val domCosCount = inp.readInt()
                val domCos = HashMap<String, List<String>>(domCosCount * 4 / 3 + 16)
                repeat(domCosCount) {
                    val dom = inp.readUTF()
                    val n = inp.readInt()
                    val list = ArrayList<String>(n)
                    repeat(n) { list.add(inp.readUTF()) }
                    domCos[dom] = list
                }

                val domExcCount = inp.readInt()
                val domExc = HashMap<String, Set<String>>(domExcCount * 4 / 3 + 16)
                repeat(domExcCount) {
                    val dom = inp.readUTF()
                    val n = inp.readInt()
                    val set = HashSet<String>(n * 4 / 3 + 4)
                    repeat(n) { set.add(inp.readUTF()) }
                    domExc[dom] = set
                }

                FilterSnapshot(
                    blockedDomains = blockedDomains,
                    exceptionDomains = exceptionDomains,
                    blockedDomainBloom = domainBloom,
                    exceptionByToken = exceptionByToken,
                    exceptionTokenBloom = if (exceptionByToken.isNotEmpty()) excTokenBloom else StringBloomFilter.EMPTY,
                    fallbackExceptions = fallbackExceptions,
                    blockByToken = blockByToken,
                    blockTokenBloom = tokenBloom,
                    fallbackBlocks = fallbackBlocks,
                    globalCosmeticSelectors = globalCos,
                    domainCosmeticSelectors = domCos,
                    domainCosmeticExceptions = domExc,
                    totalRuleCount = totalRuleCount
                )
            }
        }.getOrNull()
    }

    private fun writeTokenRuleMap(out: java.io.DataOutputStream, map: Map<String, List<UrlFilterRule>>) {
        out.writeInt(map.size)
        for ((token, rules) in map) {
            out.writeUTF(token)
            writeRuleList(out, rules)
        }
    }

    private fun readTokenRuleMap(
        inp: java.io.DataInputStream,
        bloom: StringBloomFilter?
    ): Map<String, List<UrlFilterRule>> {
        val size = inp.readInt()
        val map = HashMap<String, List<UrlFilterRule>>(size * 4 / 3 + 16)
        repeat(size) {
            val token = inp.readUTF()
            bloom?.add(token)
            map[token] = readRuleList(inp)
        }
        return map
    }

    private fun writeRuleList(out: java.io.DataOutputStream, rules: List<UrlFilterRule>) {
        out.writeInt(rules.size)
        for (r in rules) {
            out.writeUTF(r.pattern)
            out.writeInt(r.wildcardParts.size)
            for (p in r.wildcardParts) out.writeUTF(p)
            var flags = 0
            if (r.isException) flags = flags or 1
            if (r.isDomainAnchored) flags = flags or 2
            if (r.thirdPartyOnly) flags = flags or 4
            if (r.firstPartyOnly) flags = flags or 8
            out.writeByte(flags)
            out.writeInt(r.includedDomains.size)
            for (d in r.includedDomains) out.writeUTF(d)
            out.writeInt(r.excludedDomains.size)
            for (d in r.excludedDomains) out.writeUTF(d)
            var rtMask = 0
            for (rt in r.resourceTypes) rtMask = rtMask or (1 shl rt.ordinal)
            out.writeInt(rtMask)
        }
    }

    private fun readRuleList(inp: java.io.DataInputStream): List<UrlFilterRule> {
        val size = inp.readInt()
        if (size == 0) return emptyList()
        val list = ArrayList<UrlFilterRule>(size)
        val allTypes = ResourceType.entries
        repeat(size) {
            val pattern = inp.readUTF()
            val wpCount = inp.readInt()
            val wp = if (wpCount == 0) emptyList() else ArrayList<String>(wpCount).apply {
                repeat(wpCount) { add(inp.readUTF()) }
            }
            val flags = inp.readByte().toInt()
            val incCount = inp.readInt()
            val inc = if (incCount == 0) emptySet() else HashSet<String>(incCount * 4 / 3 + 2).apply {
                repeat(incCount) { add(inp.readUTF()) }
            }
            val excCount = inp.readInt()
            val exc = if (excCount == 0) emptySet() else HashSet<String>(excCount * 4 / 3 + 2).apply {
                repeat(excCount) { add(inp.readUTF()) }
            }
            val rtMask = inp.readInt()
            val rts = if (rtMask == 0) emptySet() else HashSet<ResourceType>(4).apply {
                for (rt in allTypes) {
                    if ((rtMask and (1 shl rt.ordinal)) != 0) add(rt)
                }
            }
            list.add(
                UrlFilterRule(
                    pattern = pattern,
                    wildcardParts = wp,
                    isException = (flags and 1) != 0,
                    isDomainAnchored = (flags and 2) != 0,
                    thirdPartyOnly = (flags and 4) != 0,
                    firstPartyOnly = (flags and 8) != 0,
                    includedDomains = inc,
                    excludedDomains = exc,
                    resourceTypes = rts
                )
            )
        }
        return list
    }

    private fun readCoreAssetLines(context: Context, out: MutableList<String>) {
        val assetFiles = listOf(
            "adblock/easylist_core.txt",
            "adblock/easyprivacy_core.txt",
            "adblock/annoyances_cosmetic.txt"
        )
        for (assetPath in assetFiles) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    readLinesInto(stream, out)
                }
            }
        }
    }

    fun loadFromLines(lines: List<String>) {
        compileLines(lines)
    }

    fun setCustomRules(blockedDomains: Set<String>, allowedDomains: Set<String>) {
        customBlockedDomains.clear()
        customBlockedDomains.addAll(blockedDomains.map { normalizeHost(it) }.filter { it.isNotEmpty() })
        customAllowedDomains.clear()
        customAllowedDomains.addAll(allowedDomains.map { normalizeHost(it) }.filter { it.isNotEmpty() })
        decisionCache.clear()
    }

    fun addCustomAllowDomain(domain: String) {
        val norm = normalizeHost(domain)
        if (norm.isNotEmpty()) {
            customBlockedDomains.remove(norm)
            customAllowedDomains.add(norm)
            decisionCache.clear()
        }
    }

    fun removeCustomAllowDomain(domain: String) {
        customAllowedDomains.remove(normalizeHost(domain))
        decisionCache.clear()
    }

    fun addCustomBlockDomain(domain: String) {
        val norm = normalizeHost(domain)
        if (norm.isNotEmpty()) {
            customAllowedDomains.remove(norm)
            customBlockedDomains.add(norm)
            decisionCache.clear()
        }
    }

    fun shouldBlock(
        requestUrl: String,
        pageUrl: String?,
        resourceType: ResourceType,
        siteSettings: SiteShieldSettings? = null,
        globalShieldsEnabled: Boolean = true,
        precomputedPageHost: String? = null
    ): BlockDecision {
        if (!globalShieldsEnabled) return BlockDecision(false)
        if (siteSettings != null && !siteSettings.shieldsEnabled) return BlockDecision(false)

        // Fast O(1) decision cache for repeated subresource URLs on SPA sites (YouTube, Google, etc.)
        val canUseCache = resourceType != ResourceType.MAIN_FRAME && requestUrl.length <= 260
        val cacheKey = if (canUseCache) {
            val trackerFlag = if (siteSettings == null || siteSettings.blockTrackers) '1' else '0'
            val scriptFlag = if (siteSettings?.blockScripts == true) '1' else '0'
            val pg = precomputedPageHost ?: pageUrl.orEmpty()
            "$trackerFlag$scriptFlag|${resourceType.ordinal}|$pg|$requestUrl"
        } else null
        if (cacheKey != null) {
            decisionCache[cacheKey]?.let { return it }
        }

        val result = evaluateShouldBlock(
            requestUrl = requestUrl,
            pageUrl = pageUrl,
            resourceType = resourceType,
            siteSettings = siteSettings,
            precomputedPageHost = precomputedPageHost
        )
        if (cacheKey != null) {
            if (decisionCache.size >= 512) {
                decisionCache.clear()
            }
            decisionCache[cacheKey] = result
        }
        return result
    }

    private fun evaluateShouldBlock(
        requestUrl: String,
        pageUrl: String?,
        resourceType: ResourceType,
        siteSettings: SiteShieldSettings?,
        precomputedPageHost: String?
    ): BlockDecision {
        val lowerUrl = requestUrl.lowercase()
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) {
            return BlockDecision(false)
        }

        val reqHost = extractHost(lowerUrl) ?: return BlockDecision(false)
        val pageHost = if (!precomputedPageHost.isNullOrEmpty()) {
            precomputedPageHost
        } else {
            pageUrl?.let { extractHost(it.lowercase()) }.orEmpty()
        }

        // Never block top-level main frame navigation unless it's a known popunder/malvertising host
        if (resourceType == ResourceType.MAIN_FRAME) {
            if (isKnownAdPopupHost(reqHost) && pageHost.isNotEmpty() && !isSameSite(reqHost, pageHost)) {
                return BlockDecision(true, "Popunder/Redirect Ad Network", reqHost)
            }
            return BlockDecision(false)
        }

        // Custom user allowlist always wins
        if (matchesDomainSet(reqHost, customAllowedDomains) || matchesDomainSet(pageHost, customAllowedDomains)) {
            return BlockDecision(false)
        }

        // Protect essential Auth / CDN / Payment / CAPTCHA / YouTube media hosts from accidental breakage
        if (matchesDomainSet(reqHost, safeCoreDomains)) {
            return BlockDecision(false)
        }

        // Never allow broken filter rules to block YouTube's core player/feed/script endpoints
        if (isProtectedYouTubePlaybackRequest(reqHost, lowerUrl)) {
            return BlockDecision(false)
        }

        // Per-site block scripts mode
        if (siteSettings?.blockScripts == true && resourceType == ResourceType.SCRIPT && !isSameSite(reqHost, pageHost)) {
            return BlockDecision(true, "Site Script Blocker", "block-scripts")
        }

        val snapshot = snapshotRef.get()

        // Built-in exception domain check
        if (matchesDomainSet(reqHost, snapshot.exceptionDomains)) {
            return BlockDecision(false)
        }

        // Custom user blocklist
        if (matchesDomainSet(reqHost, customBlockedDomains)) {
            return BlockDecision(true, "Custom Rule", reqHost)
        }

        // 1. Ultra-fast Bloom-filtered domain hash lookup (dot-boundary suffix walk, 0 alloc on miss!)
        val matchedDomain = findMatchingDomainWithBloom(reqHost, snapshot.blockedDomains, snapshot.blockedDomainBloom)
        if (matchedDomain != null) {
            if (reqHost == pageHost && !isAdSubdomain(reqHost)) {
                return BlockDecision(false)
            }
            return BlockDecision(true, "Ad/Tracker Domain", matchedDomain)
        }

        val isThirdParty = pageHost.isNotEmpty() && !isSameSite(reqHost, pageHost)

        // 2 & 3. Zero-allocation Bloom + O(1) token-indexed exception & block URL pattern rules
        val hasAnyUrlRules = snapshot.exceptionByToken.isNotEmpty() ||
            snapshot.fallbackExceptions.isNotEmpty() ||
            snapshot.blockByToken.isNotEmpty() ||
            snapshot.fallbackBlocks.isNotEmpty()

        if (hasAnyUrlRules) {
            // 2. Check exception URL rules first (fallback + Bloom-gated token buckets — ZERO alloc on miss!)
            for (rule in snapshot.fallbackExceptions) {
                if (matchesUrlRule(rule, lowerUrl, reqHost, pageHost, isThirdParty, resourceType)) {
                    return BlockDecision(false)
                }
            }
            if (snapshot.exceptionByToken.isNotEmpty()) {
                val excBloom = snapshot.exceptionTokenBloom
                var matchedException = false
                forEachUrlTokenSlice(lowerUrl) { start, end ->
                    if (!excBloom.isEmpty && !excBloom.mightContainSlice(lowerUrl, start, end)) {
                        return@forEachUrlTokenSlice true
                    }
                    val token = lowerUrl.substring(start, end)
                    val bucket = snapshot.exceptionByToken[token]
                    if (bucket != null) {
                        for (rule in bucket) {
                            if (matchesUrlRule(rule, lowerUrl, reqHost, pageHost, isThirdParty, resourceType)) {
                                matchedException = true
                                return@forEachUrlTokenSlice false
                            }
                        }
                    }
                    true
                }
                if (matchedException) return BlockDecision(false)
            }

            // 3. Compiled block URL pattern rules (Bloom-gated token buckets — ZERO String allocation on miss! + fallback)
            if (snapshot.blockByToken.isNotEmpty()) {
                val tokenBloom = snapshot.blockTokenBloom
                var matchedBlockRule: UrlFilterRule? = null
                forEachUrlTokenSlice(lowerUrl) { start, end ->
                    if (!tokenBloom.isEmpty && !tokenBloom.mightContainSlice(lowerUrl, start, end)) {
                        return@forEachUrlTokenSlice true
                    }
                    val token = lowerUrl.substring(start, end)
                    val bucket = snapshot.blockByToken[token]
                    if (bucket != null) {
                        for (rule in bucket) {
                            if (matchesUrlRule(rule, lowerUrl, reqHost, pageHost, isThirdParty, resourceType)) {
                                // Never break first-party website photos/videos via generic non-domain-scoped rules
                                if (!isThirdParty && (resourceType == ResourceType.IMAGE || resourceType == ResourceType.MEDIA) &&
                                    rule.includedDomains.isEmpty() && !isAdSubdomain(reqHost)
                                ) {
                                    continue
                                }
                                matchedBlockRule = rule
                                return@forEachUrlTokenSlice false
                            }
                        }
                    }
                    true
                }
                matchedBlockRule?.let { return BlockDecision(true, "Filter Pattern", it.pattern) }
            }
            for (rule in snapshot.fallbackBlocks) {
                if (matchesUrlRule(rule, lowerUrl, reqHost, pageHost, isThirdParty, resourceType)) {
                    if (!isThirdParty && (resourceType == ResourceType.IMAGE || resourceType == ResourceType.MEDIA) &&
                        rule.includedDomains.isEmpty() && !isAdSubdomain(reqHost)
                    ) {
                        continue
                    }
                    return BlockDecision(true, "Filter Pattern", rule.pattern)
                }
            }
        }

        // 4. Aggressive Heuristic Engine (Bloom-gated zero-alloc path matcher — 10x faster than 75 linear scans!)
        if (siteSettings == null || siteSettings.blockTrackers) {
            if (isAdSubdomain(reqHost) && (isThirdParty || reqHost != pageHost)) {
                return BlockDecision(true, "Heuristic Ad Host", reqHost)
            }
            var matchedHeuristic: String? = null
            forEachUrlTokenSlice(lowerUrl) { start, end ->
                if (!heuristicTokenBloom.mightContainSlice(lowerUrl, start, end)) {
                    return@forEachUrlTokenSlice true
                }
                val kw = lowerUrl.substring(start, end)
                val bucket = heuristicByKeyword[kw]
                if (bucket != null) {
                    for (token in bucket) {
                        if (lowerUrl.contains(token) &&
                            (isThirdParty || token.contains("youtube") || token.contains("pagead") || token.contains("popunder") || token.contains("adsbygoogle"))
                        ) {
                            matchedHeuristic = token
                            return@forEachUrlTokenSlice false
                        }
                    }
                }
                true
            }
            if (matchedHeuristic != null) {
                return BlockDecision(true, "Heuristic Ad Path", matchedHeuristic!!)
            }
            for (token in heuristicShortFallback) {
                if (lowerUrl.contains(token) && isThirdParty) {
                    return BlockDecision(true, "Heuristic Ad Path", token)
                }
            }
            // Block unmistakable 3rd-party tracking pixel / ad query signatures
            if (isThirdParty && (lowerUrl.contains("&adformat=") || lowerUrl.contains("?adformat=") || lowerUrl.contains("zoneid=") && lowerUrl.contains("clickid="))) {
                return BlockDecision(true, "Heuristic Ad Query", reqHost)
            }
        }

        return BlockDecision(false)
    }

    private val lastPersistMs = java.util.concurrent.atomic.AtomicLong(0L)
    private val pendingPersistBlocks = java.util.concurrent.atomic.AtomicInteger(0)

    fun isPopupOrAdRedirect(targetUrl: String, currentPageUrl: String?): Boolean {
        val lower = targetUrl.lowercase()
        val targetHost = extractHost(lower) ?: return false
        val pageHost = currentPageUrl?.let { extractHost(it.lowercase()) }.orEmpty()
        if (pageHost.isNotEmpty() && isSameSite(targetHost, pageHost)) return false

        val snapshot = snapshotRef.get()
        if (matchesDomainSet(targetHost, snapshot.exceptionDomains) || matchesDomainSet(targetHost, safeCoreDomains)) {
            return false
        }
        if (isKnownAdPopupHost(targetHost) || isAdSubdomain(targetHost)) return true
        if (findMatchingDomain(targetHost, snapshot.blockedDomains) != null) return true
        if (lower.contains("/popunder") ||
            (lower.contains("clickid=") && lower.contains("zoneid=")) ||
            lower.contains("utm_medium=pop") ||
            lower.contains("af_sub") && lower.contains("pid=")
        ) return true
        return false
    }

    /**
     * Detects aggressive streaming-site clickjacking / forced external app / marketplace hijacks
     * (e.g. tapping a video opens Shopee/Lazada/Tokopedia/Play Store/gambling popunders).
     */
    fun isHijackOrForcedAppRedirect(targetUrl: String, currentPageUrl: String?): Boolean {
        val lower = targetUrl.lowercase().trim()
        val pageHost = currentPageUrl?.let { extractHost(it.lowercase()) }.orEmpty()

        // 1. Direct marketplace / store / ad-app URI schemes triggered from unrelated sites
        val hijackSchemes = listOf(
            "market://", "shopee://", "shopeeid://", "lazada://", "tokopedia://",
            "bukalapak://", "blibli://", "tiktok://", "snssdk", "kwai://", "snackvideo://",
            "fb-messenger://", "play.google.com/store/apps"
        )
        val isFromSameAppSite = pageHost.contains("shopee.") ||
            pageHost.contains("lazada.") ||
            pageHost.contains("tokopedia.") ||
            pageHost.contains("tiktok.") ||
            pageHost.contains("play.google.com")

        if (!isFromSameAppSite) {
            if (hijackSchemes.any { lower.startsWith(it) || lower.contains(it) }) {
                return true
            }
            if (lower.startsWith("intent://")) {
                val intentHijackHints = listOf(
                    "com.shopee", "com.lazada", "com.tokopedia", "com.ss.android.ugc.trill",
                    "com.zhiliaoapp.musically", "com.android.vending", "com.bukalapak",
                    "blibli", "akula", "kredivo", "dana", "ovo", "gopay", "casino", "slot", "bet"
                )
                if (intentHijackHints.any { lower.contains(it) }) return true
            }
        }

        // 2. Affiliate / forced-app web redirectors frequently injected as invisible overlays over video players
        val targetHost = extractHost(lower) ?: return false
        if (pageHost.isNotEmpty() && isSameSite(targetHost, pageHost)) return false

        val forcedRedirectHosts = listOf(
            "shope.ee", "s.shopee.co.id", "s.shopee.com", "shp.ee", "invl.io", "invol.co",
            "c.lazada.co.id", "s.lazada.co.id", "tokopedia.link", "vt.tiktok.com",
            "go.skimresources.com", "go.redirectingat.com", "app.adjust.com", "app.appsflyer.com",
            "onelink.me", "sng.link", "t.myvisualiq.net", "click.linksynergy.com",
            "ad.doubleclick.net", "googleads.g.doubleclick.net", "play.google.com"
        )
        if (!isFromSameAppSite && forcedRedirectHosts.any { targetHost == it || targetHost.endsWith(".$it") }) {
            if (targetHost == "play.google.com" && !lower.contains("/store/apps")) return false
            return true
        }

        return isPopupOrAdRedirect(targetUrl, currentPageUrl)
    }

    fun getCosmeticCss(pageHostRaw: String?): String {
        val host = normalizeHost(pageHostRaw.orEmpty())
        cosmeticCssCache[host]?.let { return it }

        val snapshot = snapshotRef.get()
        val exceptions = if (host.isNotEmpty()) snapshot.domainCosmeticExceptions[host].orEmpty() else emptySet()

        val selectors = LinkedHashSet<String>(snapshot.globalCosmeticSelectors.size + 32)
        for (sel in snapshot.globalCosmeticSelectors) {
            if (!exceptions.contains(sel)) selectors.add(sel)
        }
        if (host.isNotEmpty()) {
            var cursor = host
            while (cursor.contains('.')) {
                snapshot.domainCosmeticSelectors[cursor]?.forEach { sel ->
                    if (!exceptions.contains(sel)) selectors.add(sel)
                }
                val dot = cursor.indexOf('.')
                if (dot < 0 || dot == cursor.length - 1) break
                cursor = cursor.substring(dot + 1)
            }
        }

        val css = if (selectors.isEmpty()) {
            ""
        } else {
            val propBlock = "{display:none!important;visibility:hidden!important;height:0!important;max-height:0!important;min-height:0!important;opacity:0!important;pointer-events:none!important;overflow:hidden!important;}"
            selectors.chunked(35).joinToString(separator = "\n") { group ->
                group.joinToString(separator = ",") + propBlock
            }
        }
        if (cosmeticCssCache.size >= 64) {
            cosmeticCssCache.clear()
        }
        cosmeticCssCache[host] = css
        return css
    }

    private val liveTabBlockedCounts = ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    private val pendingSessionBlocks = java.util.concurrent.atomic.AtomicLong(0L)
    private val pendingBytesSaved = java.util.concurrent.atomic.AtomicLong(0L)
    private val lastStatsEmitMs = java.util.concurrent.atomic.AtomicLong(0L)
    private val recentByDomainLock = Any()
    private val recentByDomainBuffer = LinkedHashMap<String, ArrayDeque<BlockedRequestEntry>>(16, 0.75f, true)

    fun recordBlocked(tabId: String, requestUrl: String, pageUrl: String?, reason: String) {
        val reqHost = extractHost(requestUrl.lowercase()) ?: "unknown"
        val pageHost = pageUrl?.let { extractHost(it.lowercase()) } ?: "global"
        val estimatedBytes = when {
            requestUrl.endsWith(".js", ignoreCase = true) -> 48_000L
            requestUrl.contains("video", ignoreCase = true) || requestUrl.contains("vast", ignoreCase = true) -> 240_000L
            else -> 22_000L
        }

        val tabCountNow = liveTabBlockedCounts
            .computeIfAbsent(tabId) { java.util.concurrent.atomic.AtomicInteger(0) }
            .incrementAndGet()
        pendingSessionBlocks.incrementAndGet()
        pendingBytesSaved.addAndGet(estimatedBytes)

        synchronized(recentByDomainLock) {
            val deque = recentByDomainBuffer.getOrPut(pageHost) { ArrayDeque(16) }
            deque.addFirst(BlockedRequestEntry(requestUrl, reqHost, pageHost, reason))
            while (deque.size > 15) deque.removeLast()
            if (recentByDomainBuffer.size > 10) {
                val oldestKey = recentByDomainBuffer.keys.firstOrNull { it != pageHost }
                if (oldestKey != null) recentByDomainBuffer.remove(oldestKey)
            }
        }

        val now = System.currentTimeMillis()
        val lastEmit = lastStatsEmitMs.get()
        // Emit immediately for first 2 blocks on a page (instant badge feedback), then throttle to 350ms!
        if (tabCountNow <= 2 || now - lastEmit >= 350L) {
            if (lastStatsEmitMs.compareAndSet(lastEmit, now) || tabCountNow <= 2) {
                flushStatsToStateFlow(now)
            }
        }
    }

    private fun flushStatsToStateFlow(now: Long = System.currentTimeMillis()) {
        val deltaBlocks = pendingSessionBlocks.getAndSet(0L)
        val deltaBytes = pendingBytesSaved.getAndSet(0L)
        if (deltaBlocks == 0L && deltaBytes == 0L) return

        val tabCountsSnapshot = HashMap<String, Int>(liveTabBlockedCounts.size + 4)
        liveTabBlockedCounts.forEach { (k, v) -> tabCountsSnapshot[k] = v.get() }
        val recentSnapshot = synchronized(recentByDomainLock) {
            recentByDomainBuffer.mapValues { (_, dq) -> dq.toList() }
        }

        var persistTotal = -1L
        var persistBytes = -1L
        var persistUpgrades = -1L

        _stats.update { current ->
            val newTotal = current.totalBlockedCount + deltaBlocks
            val newBytes = current.estimatedBytesSaved + deltaBytes
            val pendingPersist = pendingPersistBlocks.addAndGet(deltaBlocks.toInt())
            if (pendingPersist >= 15 || now - lastPersistMs.get() >= 4_000L) {
                pendingPersistBlocks.set(0)
                lastPersistMs.set(now)
                persistTotal = newTotal
                persistBytes = newBytes
                persistUpgrades = current.httpsUpgradesCount
            }
            current.copy(
                sessionBlockedCount = current.sessionBlockedCount + deltaBlocks,
                totalBlockedCount = newTotal,
                estimatedBytesSaved = newBytes,
                tabBlockedCounts = tabCountsSnapshot,
                recentBlockedByDomain = recentSnapshot
            )
        }
        if (persistTotal >= 0L) {
            onStatsPersisted?.invoke(persistTotal, persistBytes, persistUpgrades)
        }
    }

    fun recordHttpsUpgrade() {
        _stats.update { current ->
            val upgraded = current.httpsUpgradesCount + 1
            onStatsPersisted?.invoke(current.totalBlockedCount, current.estimatedBytesSaved, upgraded)
            current.copy(httpsUpgradesCount = upgraded)
        }
    }

    fun resetTabCount(tabId: String) {
        liveTabBlockedCounts.remove(tabId)
        _stats.update { current ->
            val newMap = current.tabBlockedCounts.toMutableMap()
            newMap.remove(tabId)
            current.copy(tabBlockedCounts = newMap)
        }
    }

    fun clearSessionLog() {
        synchronized(recentByDomainLock) { recentByDomainBuffer.clear() }
        _stats.update { it.copy(recentBlockedByDomain = emptyMap()) }
    }

    fun trimMemory() {
        cosmeticCssCache.clear()
        decisionCache.clear()
        clearSessionLog()
    }

    fun getTabBlockedCount(tabId: String): Int =
        liveTabBlockedCounts[tabId]?.get() ?: _stats.value.tabBlockedCounts[tabId] ?: 0

    private fun readLinesInto(stream: InputStream, out: MutableList<String>) {
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            var line: String? = reader.readLine()
            while (line != null) {
                out.add(line)
                line = reader.readLine()
            }
        }
    }

    private fun isSafeStandardCosmeticSelector(selector: String, isGlobal: Boolean): Boolean {
        if (selector.isEmpty() || selector.length > 180) return false
        if (selector.startsWith("+js(") ||
            selector.startsWith("^") ||
            selector.contains(":has-text(") ||
            selector.contains(":xpath(") ||
            selector.contains(":upward(") ||
            selector.contains(":style(") ||
            selector.contains(":contains(") ||
            selector.contains(":matches-") ||
            selector.contains(":remove(") ||
            selector.contains(":remove-attr(") ||
            selector.contains(":remove-class(") ||
            selector.contains(":min-text-length(") ||
            selector.contains(":watch-attr(") ||
            selector.contains(":others(") ||
            selector.contains(":nth-ancestor(") ||
            selector.contains(":-abp-") ||
            selector.contains(":is(") ||
            selector.contains(":has(") ||
            selector.contains('{') ||
            selector.contains('}')
        ) {
            return false
        }
        if (isGlobal) {
            val lower = selector.lowercase()
            // Never allow generic global selectors that could hide real photos, thumbnails, or video players
            if (lower == "img" || lower == "video" || lower == "picture" || lower == "figure" ||
                lower.startsWith("img[") || lower.startsWith("video[") || lower.startsWith("picture[")
            ) {
                val hasExplicitAdToken = lower.contains("adserver") || lower.contains("doubleclick") ||
                    lower.contains("googlesyndication") || lower.contains("adsbygoogle") ||
                    lower.contains("taboola") || lower.contains("outbrain") || lower.contains("mgid")
                if (!hasExplicitAdToken) return false
            }
        }
        return true
    }

    private fun compileLines(rawLines: List<String>): FilterSnapshot {
        val blockedDomains = HashSet<String>(16384)
        val exceptionDomains = HashSet<String>(512)
        val exceptionByToken = HashMap<String, MutableList<UrlFilterRule>>(256)
        val fallbackExceptions = ArrayList<UrlFilterRule>(64)
        val blockByToken = HashMap<String, MutableList<UrlFilterRule>>(2048)
        val fallbackBlocks = ArrayList<UrlFilterRule>(256)
        var urlRuleCount = 0
        val globalCosmetics = LinkedHashSet<String>(256)
        val domainCosmetics = HashMap<String, MutableList<String>>()
        val domainCosmeticExceptions = HashMap<String, MutableSet<String>>()
        var count = 0

        for (raw in rawLines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[") ||
                (line.startsWith("#") && !line.startsWith("##") && !line.startsWith("#@#"))
            ) continue

            // Skip AdGuard / uBlock extended CSS, scriptlet & HTML filtering rules completely so they NEVER leak into URL rules
            if (line.contains("#?#") ||
                line.contains("#$#") ||
                line.contains("#%#") ||
                line.contains("#@$#") ||
                line.contains("#@?#") ||
                line.contains("#@%#") ||
                line.contains("$$") ||
                line.contains("$@$")
            ) {
                continue
            }

            val cosmeticExceptionIdx = line.indexOf("#@#")
            if (cosmeticExceptionIdx >= 0) {
                val domainsPart = line.substring(0, cosmeticExceptionIdx)
                val selector = line.substring(cosmeticExceptionIdx + 3).trim()
                if (selector.isNotEmpty() && domainsPart.isNotEmpty()) {
                    domainsPart.split(',').map { normalizeHost(it) }.filter { it.isNotEmpty() && !it.startsWith("~") }.forEach { dom ->
                        domainCosmeticExceptions.getOrPut(dom) { HashSet() }.add(selector)
                    }
                    count++
                }
                continue
            }

            val cosmeticIdx = line.indexOf("##")
            if (cosmeticIdx >= 0) {
                val domainsPart = line.substring(0, cosmeticIdx)
                val selector = line.substring(cosmeticIdx + 2).trim()
                val isGlobal = domainsPart.isEmpty()
                if (isSafeStandardCosmeticSelector(selector, isGlobal)) {
                    if (isGlobal) {
                        // Keep global CSS lean (<=180 selectors) so Blink style recalc stays blazing fast on heavy SPAs
                        if (globalCosmetics.size < 180) globalCosmetics.add(selector)
                        count++
                    } else {
                        val domainTokens = domainsPart.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        // Skip negated cosmetic scopes (e.g. ~youtube.com##...) so we never accidentally hide elements on excluded sites
                        if (domainTokens.any { it.startsWith("~") }) continue
                        domainTokens.map { normalizeHost(it) }.filter { it.isNotEmpty() }.forEach { dom ->
                            val list = domainCosmetics.getOrPut(dom) { ArrayList() }
                            if (list.size < 200) list.add(selector)
                        }
                        count++
                    }
                }
                continue
            }

            if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 2) {
                    val host = normalizeHost(parts[1])
                    if (isValidDomainToken(host) && host != "localhost") {
                        blockedDomains.add(host)
                        count++
                    }
                }
                continue
            }

            val isException = line.startsWith("@@")
            val body = if (isException) line.substring(2) else line
            val dollarIdx = body.indexOf('$')
            val patternPart = (if (dollarIdx >= 0) body.substring(0, dollarIdx) else body).trim()
            val optionsPart = if (dollarIdx >= 0) body.substring(dollarIdx + 1).trim() else ""

            if (optionsPart.isEmpty() && patternPart.startsWith("||")) {
                val clean = patternPart.removePrefix("||").removeSuffix("^").trim()
                if (isValidDomainToken(clean)) {
                    if (isException) exceptionDomains.add(clean.lowercase())
                    else blockedDomains.add(clean.lowercase())
                    count++
                    continue
                }
            }

            if (patternPart.length >= 4 && urlRuleCount < 18000) {
                val isDomainAnchored = patternPart.startsWith("||")
                val cleanPattern = patternPart
                    .removePrefix("||")
                    .removePrefix("|")
                    .removeSuffix("^")
                    .removeSuffix("|")
                    .lowercase()
                if (cleanPattern.length >= 4 &&
                    cleanPattern != "http://" &&
                    cleanPattern != "https://" &&
                    !cleanPattern.startsWith("/\\") &&
                    !(cleanPattern.startsWith("/") && cleanPattern.endsWith("/") && cleanPattern.length > 6)
                ) {
                    val wildcardParts = if (cleanPattern.contains('*')) {
                        cleanPattern.split('*').filter { it.isNotEmpty() }
                    } else {
                        emptyList()
                    }
                    if (cleanPattern.contains('*') && (wildcardParts.isEmpty() || wildcardParts.sumOf { it.length } < 5)) {
                        continue
                    }
                    var thirdPartyOnly = false
                    var firstPartyOnly = false
                    var hasUnsupportedOption = false
                    var included: HashSet<String>? = null
                    var excluded: HashSet<String>? = null
                    var resTypes: HashSet<ResourceType>? = null
                    if (optionsPart.isNotEmpty()) {
                        val options = optionsPart.lowercase().split(',')
                        for (rawOpt in options) {
                            val opt = rawOpt.trim()
                            if (opt.isEmpty()) continue
                            when {
                                opt == "third-party" || opt == "3p" -> thirdPartyOnly = true
                                opt == "~third-party" || opt == "1p" -> firstPartyOnly = true
                                opt == "script" -> (resTypes ?: HashSet<ResourceType>(2).also { resTypes = it }).add(ResourceType.SCRIPT)
                                opt == "image" -> (resTypes ?: HashSet<ResourceType>(2).also { resTypes = it }).add(ResourceType.IMAGE)
                                opt == "stylesheet" || opt == "css" -> (resTypes ?: HashSet<ResourceType>(2).also { resTypes = it }).add(ResourceType.STYLESHEET)
                                opt == "xmlhttprequest" || opt == "xhr" || opt == "fetch" -> (resTypes ?: HashSet<ResourceType>(2).also { resTypes = it }).add(ResourceType.XHR)
                                opt == "subdocument" || opt == "frame" -> (resTypes ?: HashSet<ResourceType>(2).also { resTypes = it }).add(ResourceType.SUB_FRAME)
                                opt == "media" -> (resTypes ?: HashSet<ResourceType>(2).also { resTypes = it }).add(ResourceType.MEDIA)
                                opt == "important" || opt == "match-case" -> Unit
                                opt.startsWith("domain=") -> {
                                    opt.removePrefix("domain=").split('|').forEach { d ->
                                        if (d.startsWith("~")) {
                                            val cleanD = normalizeHost(d.removePrefix("~"))
                                            if (cleanD.isNotEmpty()) {
                                                (excluded ?: HashSet<String>(2).also { excluded = it }).add(cleanD)
                                            }
                                        } else {
                                            val cleanD = normalizeHost(d)
                                            if (cleanD.isNotEmpty()) {
                                                (included ?: HashSet<String>(2).also { included = it }).add(cleanD)
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    // CRITICAL: Reject rules containing modifiers we don't execute
                                    // (e.g. $removeparam, $jsonprune, $replace, $csp, $redirect, $badfilter,
                                    // $popup, $document, $generichide, $elemhide, $denyallow, $header, ~image, etc.)
                                    // Otherwise stripping those modifiers turns safe parameter/JSON rules into
                                    // destructive full-URL blocks (breaking YouTube player & website images!).
                                    hasUnsupportedOption = true
                                    break
                                }
                            }
                        }
                    }
                    if (hasUnsupportedOption) continue

                    // Prevent overly broad domain-only wildcard rules without path from accidentally matching everywhere
                    if (isDomainAnchored && !cleanPattern.contains('/') && !cleanPattern.contains('.') && !cleanPattern.contains('*')) {
                        continue
                    }

                    val rule = UrlFilterRule(
                        pattern = cleanPattern,
                        wildcardParts = wildcardParts,
                        isException = isException,
                        isDomainAnchored = isDomainAnchored,
                        thirdPartyOnly = thirdPartyOnly,
                        firstPartyOnly = firstPartyOnly,
                        includedDomains = included ?: emptySet(),
                        excludedDomains = excluded ?: emptySet(),
                        resourceTypes = resTypes ?: emptySet()
                    )
                    val indexToken = extractRuleIndexToken(rule)
                    if (isException) {
                        if (indexToken != null) {
                            exceptionByToken.getOrPut(indexToken) { ArrayList(2) }.add(rule)
                        } else {
                            fallbackExceptions.add(rule)
                        }
                    } else {
                        if (indexToken != null) {
                            blockByToken.getOrPut(indexToken) { ArrayList(4) }.add(rule)
                        } else {
                            fallbackBlocks.add(rule)
                        }
                    }
                    urlRuleCount++
                    count++
                }
            }
        }

        val domainBloom = if (blockedDomains.isNotEmpty()) {
            StringBloomFilter.create(1 shl 20).also { bf ->
                for (d in blockedDomains) bf.add(d)
            }
        } else StringBloomFilter.EMPTY

        val excTokenBloom = if (exceptionByToken.isNotEmpty()) {
            StringBloomFilter.create(1 shl 16).also { bf ->
                for (t in exceptionByToken.keys) bf.add(t)
            }
        } else StringBloomFilter.EMPTY

        val tokenBloom = if (blockByToken.isNotEmpty()) {
            StringBloomFilter.create(1 shl 19).also { bf ->
                for (t in blockByToken.keys) bf.add(t)
            }
        } else StringBloomFilter.EMPTY

        val newSnapshot = FilterSnapshot(
            blockedDomains = blockedDomains,
            exceptionDomains = exceptionDomains,
            blockedDomainBloom = domainBloom,
            exceptionByToken = exceptionByToken,
            exceptionTokenBloom = excTokenBloom,
            fallbackExceptions = fallbackExceptions,
            blockByToken = blockByToken,
            blockTokenBloom = tokenBloom,
            fallbackBlocks = fallbackBlocks,
            globalCosmeticSelectors = globalCosmetics.toList(),
            domainCosmeticSelectors = domainCosmetics,
            domainCosmeticExceptions = domainCosmeticExceptions,
            totalRuleCount = count
        )
        snapshotRef.set(newSnapshot)
        cosmeticCssCache.clear()
        decisionCache.clear()
        _stats.update { it.copy(activeRulesCount = count) }
        return newSnapshot
    }

    /**
     * Zero-allocation inline alphanumeric tokenizer for request URLs.
     * Invokes [onToken] with [start, end) slice bounds; stops early if [onToken] returns false.
     */
    private inline fun forEachUrlTokenSlice(lowerUrl: String, onToken: (start: Int, end: Int) -> Boolean) {
        val len = lowerUrl.length
        var start = -1
        for (i in 0..len) {
            val isAlnum = if (i < len) {
                val c = lowerUrl[i]
                (c in 'a'..'z') || (c in '0'..'9')
            } else {
                false
            }
            if (isAlnum) {
                if (start < 0) start = i
            } else if (start >= 0) {
                if (i - start >= 3) {
                    if (!onToken(start, i)) return
                }
                start = -1
            }
        }
    }

    /**
     * Extracts a single boundary-guaranteed index token from a UrlFilterRule so that every matching URL
     * is 100% mathematically guaranteed to contain this exact token in forEachUrlTokenSlice(lowerUrl).
     * Returns null when no strictly bounded token exists (rule is placed in fallback list).
     */
    private fun extractRuleIndexToken(rule: UrlFilterRule): String? {
        val segments = if (rule.wildcardParts.isEmpty()) listOf(rule.pattern) else rule.wildcardParts
        val hasAnchoredHost = rule.isDomainAnchored && rule.wildcardParts.isEmpty() && rule.pattern.substringBefore('/').contains('.')
        val isPureAnchoredHost = hasAnchoredHost && !rule.pattern.contains('/')

        var bestToken: String? = null
        for (segIdx in segments.indices) {
            val seg = segments[segIdx]
            val len = seg.length
            var start = -1
            for (i in 0..len) {
                val isAlnum = if (i < len) {
                    val c = seg[i]
                    (c in 'a'..'z') || (c in '0'..'9')
                } else {
                    false
                }
                if (isAlnum) {
                    if (start < 0) start = i
                } else if (start >= 0) {
                    val tokLen = i - start
                    if (tokLen >= 3) {
                        val leftBounded = start > 0 || (segIdx == 0 && hasAnchoredHost)
                        val rightBounded = i < len || (segIdx == 0 && isPureAnchoredHost)
                        if (leftBounded && rightBounded) {
                            val candidate = seg.substring(start, i)
                            if (candidate !in indexStopTokens) {
                                if (bestToken == null || candidate.length > bestToken.length) {
                                    bestToken = candidate
                                }
                            }
                        }
                    }
                    start = -1
                }
            }
        }
        return bestToken
    }

    private fun matchesUrlRule(
        rule: UrlFilterRule,
        lowerUrl: String,
        reqHost: String,
        pageHost: String,
        isThirdParty: Boolean,
        resourceType: ResourceType
    ): Boolean {
        if (rule.thirdPartyOnly && !isThirdParty) return false
        if (rule.firstPartyOnly && isThirdParty) return false
        if (rule.resourceTypes.isNotEmpty() && !rule.resourceTypes.contains(resourceType)) return false
        if (rule.includedDomains.isNotEmpty() && !matchesDomainSet(pageHost, rule.includedDomains)) return false
        if (rule.excludedDomains.isNotEmpty() && matchesDomainSet(pageHost, rule.excludedDomains)) return false

        if (rule.isDomainAnchored && rule.wildcardParts.isEmpty()) {
            val hostPart = rule.pattern.substringBefore('/')
            if (hostPart.contains('.') && !(reqHost == hostPart || reqHost.endsWith(".$hostPart"))) {
                return false
            }
        }

        if (rule.wildcardParts.isEmpty()) {
            return lowerUrl.contains(rule.pattern)
        }
        var searchIdx = 0
        for (part in rule.wildcardParts) {
            val found = lowerUrl.indexOf(part, searchIdx)
            if (found < 0) return false
            searchIdx = found + part.length
        }
        return true
    }

    /**
     * Zero-allocation dot-boundary suffix walk gated by [bloom].
     * Non-matching hosts never allocate a single substring or touch the HashSet.
     */
    private fun findMatchingDomainWithBloom(
        host: String,
        domainSet: Set<String>,
        bloom: StringBloomFilter
    ): String? {
        if (host.isEmpty() || domainSet.isEmpty()) return null
        val len = host.length
        var start = 0
        while (start < len) {
            if (bloom.isEmpty || bloom.mightContainSlice(host, start, len)) {
                val sub = if (start == 0) host else host.substring(start)
                if (domainSet.contains(sub)) return sub
            }
            val dot = host.indexOf('.', start)
            if (dot < 0 || dot >= len - 1) break
            start = dot + 1
        }
        return null
    }

    private fun findMatchingDomain(host: String, domainSet: Set<String>): String? {
        if (host.isEmpty() || domainSet.isEmpty()) return null
        var cursor = host
        while (cursor.isNotEmpty()) {
            if (domainSet.contains(cursor)) return cursor
            val dot = cursor.indexOf('.')
            if (dot < 0 || dot == cursor.length - 1) break
            cursor = cursor.substring(dot + 1)
        }
        return null
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        return findMatchingDomain(host, domainSet) != null
    }

    private val popupRootDomains = hashSetOf(
        "popads.net", "popcash.net", "propellerads.com", "propellerclick.com", "propeller-tracking.com",
        "adsterra.com", "effectivegatecpm.com", "highperformanceformat.com",
        "profitabledisplaynetwork.com", "profitablecpmrate.com", "highcpmrevenuegate.com",
        "clickadu.com", "hilltopads.net", "hilltopads.com", "exoclick.com", "exosrv.com",
        "exdynsrv.com", "realsrv.com", "trafficjunky.net", "juicyads.com", "admaven.com", "ad-maven.com",
        "monetag.com", "onclickalgo.com", "onclickmax.com", "onclkds.com", "propush.me",
        "galaksion.com", "alwingulla.com", "thaudray.com", "glizauvo.net",
        "dolohen.com", "clickaine.com", "rollerads.com", "mybid.io",
        "adcash.com", "adspyglass.com", "popmyads.com", "adpop.me", "evadav.com", "notix.io",
        "richpush.co", "pushame.com", "plugrush.com", "zeroredirect1.com", "acscdn.com",
        "bidgear.com", "adskeeper.com", "adskeeper.co.uk", "mgid.com", "revcontent.com",
        "dable.io", "innity.com", "innity.net", "adbro.me", "cpmstar.com", "a-ads.com",
        "coinzilla.com", "bitmedia.io", "shorte.st", "adf.ly", "ouo.io", "shrinkme.io", "bc.vc"
    )

    private fun isKnownAdPopupHost(host: String): Boolean {
        return findMatchingDomain(host, popupRootDomains) != null
    }

    private fun isAdSubdomain(host: String): Boolean {
        if (host.isEmpty()) return false
        val ch = host[0].code
        if (ch !in 0..127) return false
        val bucket = heuristicSubdomainByFirstChar[ch] ?: return false
        for (i in bucket.indices) {
            if (host.startsWith(bucket[i])) return true
        }
        return false
    }

    private fun isSameSite(hostA: String, hostB: String): Boolean {
        if (hostA == hostB) return true
        val regA = baseDomain(hostA)
        val regB = baseDomain(hostB)
        return regA.isNotEmpty() && regA == regB
    }

    private fun baseDomain(host: String): String {
        val lastDot = host.lastIndexOf('.')
        if (lastDot <= 0) return host
        val prevDot = host.lastIndexOf('.', lastDot - 1)
        if (prevDot < 0) return host
        val lastLen = host.length - lastDot - 1
        val secondLastLen = lastDot - prevDot - 1
        val isTwoPartTld = lastLen == 2 && (secondLastLen == 2 || secondLastLen == 3) &&
            (host.regionMatches(prevDot + 1, "co", 0, 2) ||
                host.regionMatches(prevDot + 1, "com", 0, 3) ||
                host.regionMatches(prevDot + 1, "org", 0, 3) ||
                host.regionMatches(prevDot + 1, "net", 0, 3) ||
                host.regionMatches(prevDot + 1, "ac", 0, 2) ||
                host.regionMatches(prevDot + 1, "go", 0, 2))
        if (isTwoPartTld) {
            val thirdDot = host.lastIndexOf('.', prevDot - 1)
            return if (thirdDot >= 0) host.substring(thirdDot + 1) else host
        }
        return host.substring(prevDot + 1)
    }

    /**
     * Pure index-based host extractor — avoids java.net.URI allocation on every WebView request.
     * Expects an already-lowercased URL string.
     */
    private fun extractHost(lowerUrl: String): String? {
        val len = lowerUrl.length
        if (len == 0) return null
        val schemeEnd = lowerUrl.indexOf("://")
        var start = if (schemeEnd >= 0) schemeEnd + 3 else 0
        if (start >= len) return null
        var end = len
        for (i in start until len) {
            val c = lowerUrl[i]
            if (c == '/' || c == '?' || c == '#') {
                end = i
                break
            }
        }
        // Handle optional userinfo@host
        val atIdx = lowerUrl.indexOf('@', start)
        if (atIdx in start until end) start = atIdx + 1
        // Strip port :8080 (ignore IPv6 brackets)
        if (start < end && lowerUrl[start] != '[') {
            val colonIdx = lowerUrl.indexOf(':', start)
            if (colonIdx in start until end) end = colonIdx
        }
        // Strip leading www.
        if (end - start > 4 && lowerUrl.startsWith("www.", start)) {
            start += 4
        }
        if (end <= start) return null
        val dotIdx = lowerUrl.indexOf('.', start)
        if (dotIdx < 0 || dotIdx >= end) return null
        return lowerUrl.substring(start, end)
    }

    private fun normalizeHost(raw: String): String {
        return raw.trim().lowercase().removePrefix("www.").substringBefore('/').substringBefore(':')
    }

    private fun isValidDomainToken(token: String): Boolean {
        if (token.isEmpty() || token.contains('/') || token.contains('*') || token.contains('?')) return false
        return token.contains('.') && !token.startsWith('.') && !token.endsWith('.')
    }
}
