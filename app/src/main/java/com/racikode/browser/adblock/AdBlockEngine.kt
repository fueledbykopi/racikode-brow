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

    private val _stats = MutableStateFlow(
        AdBlockStats(
            totalBlockedCount = initialTotalBlocked,
            estimatedBytesSaved = initialBytesSaved,
            httpsUpgradesCount = initialHttpsUpgrades
        )
    )
    val stats: StateFlow<AdBlockStats> = _stats.asStateFlow()

    private val heuristicAdSubdomainPrefixes = listOf(
        "ads.", "ad.", "adx.", "ad1.", "ad2.", "ad3.", "ad4.",
        "adserver.", "adservice.", "adsystem.", "adnetwork.", "adclick.",
        "adtrack.", "admanager.", "adserving.", "adengine.", "adtag.",
        "adsrv.", "adcdn.", "adimg.", "admedia.", "adframe.",
        "pagead.", "pagead2.", "pubads.", "securepubads.",
        "pop.", "pops.", "popunder.", "popads.", "popcash.",
        "banner.", "banners.", "syndication.", "prebid.",
        "vast.", "vpaid.", "pixel.", "pixels.",
        "tracker.", "trackers.", "telemetry.", "beacon.", "beacons.",
        "metrics.", "analytics.", "clicktrack.", "sponsored.", "promo-ads."
    )

    private val heuristicAdPathTokens = listOf(
        "/pagead/", "/adsbygoogle", "/pubads_impl", "/gpt.js",
        "/adserver/", "/adservice/", "/adsystem/", "/admanager/",
        "/ads.js", "/ad.js", "/ads.min.js", "/advert.js", "/adverts.js",
        "/popunder", "/popads", "/popcash", "/adframe", "/adbanner",
        "/prebid.js", "/prebid.min.js", "/pbjs.js",
        "/interstitial-ad", "/banner_ads/", "/ads/banners/",
        "/vast.xml", "/vmap.xml", "/preroll", "/midroll",
        "/youtube.com/pagead/", "/youtube.com/ptracking",
        "/youtube.com/api/stats/ads", "/youtube.com/get_midroll_",
        "/youtubei/v1/log_event", "/fbevents.js", "/gtm.js?id=",
        "/gtag/js?id=", "/analytics.js", "/outbrain", "/taboola",
        "/mgid.com/", "/adsterra", "/exoclick", "/propellerads",
        "/clickadu", "/hilltopads", "/monetag"
    )

    private val safeCoreDomains = hashSetOf(
        "accounts.google.com", "apis.google.com", "fonts.googleapis.com",
        "fonts.gstatic.com", "www.gstatic.com", "gstatic.com",
        "challenges.cloudflare.com", "hcaptcha.com", "js.hcaptcha.com",
        "github.com", "githubusercontent.com", "githubassets.com",
        "cdn.jsdelivr.net", "cdnjs.cloudflare.com", "unpkg.com",
        "stripe.com", "js.stripe.com", "paypal.com", "midtrans.com", "xendit.co"
    )

    fun initializeFromContext(context: Context) {
        val assetFiles = listOf(
            "adblock/easylist_core.txt",
            "adblock/easyprivacy_core.txt",
            "adblock/annoyances_cosmetic.txt"
        )
        val lines = ArrayList<String>(4000)
        for (assetPath in assetFiles) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    readLinesInto(stream, lines)
                }
            }
        }
        val cacheDir = File(context.filesDir, "adblock_cache")
        if (cacheDir.exists()) {
            cacheDir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
                ?.forEach { file ->
                    runCatching {
                        file.inputStream().use { stream -> readLinesInto(stream, lines) }
                    }
                }
        }
        compileLines(lines)
    }

    fun loadFromLines(lines: List<String>) {
        compileLines(lines)
    }

    fun setCustomRules(blockedDomains: Set<String>, allowedDomains: Set<String>) {
        customBlockedDomains.clear()
        customBlockedDomains.addAll(blockedDomains.map { normalizeHost(it) }.filter { it.isNotEmpty() })
        customAllowedDomains.clear()
        customAllowedDomains.addAll(allowedDomains.map { normalizeHost(it) }.filter { it.isNotEmpty() })
    }

    fun addCustomAllowDomain(domain: String) {
        val norm = normalizeHost(domain)
        if (norm.isNotEmpty()) {
            customBlockedDomains.remove(norm)
            customAllowedDomains.add(norm)
        }
    }

    fun removeCustomAllowDomain(domain: String) {
        customAllowedDomains.remove(normalizeHost(domain))
    }

    fun addCustomBlockDomain(domain: String) {
        val norm = normalizeHost(domain)
        if (norm.isNotEmpty()) {
            customAllowedDomains.remove(norm)
            customBlockedDomains.add(norm)
        }
    }

    fun shouldBlock(
        requestUrl: String,
        pageUrl: String?,
        resourceType: ResourceType,
        siteSettings: SiteShieldSettings? = null,
        globalShieldsEnabled: Boolean = true
    ): BlockDecision {
        if (!globalShieldsEnabled) return BlockDecision(false)
        if (siteSettings != null && !siteSettings.shieldsEnabled) return BlockDecision(false)

        val lowerUrl = requestUrl.lowercase()
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) {
            return BlockDecision(false)
        }

        val reqHost = extractHost(lowerUrl) ?: return BlockDecision(false)
        val pageHost = pageUrl?.let { extractHost(it.lowercase()) }.orEmpty()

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

        // Protect essential Auth / CDN / Payment / CAPTCHA hosts from accidental breakage
        if (matchesDomainSet(reqHost, safeCoreDomains)) {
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

        // 1. Fast domain hash lookup (dot-boundary suffix walk)
        val matchedDomain = findMatchingDomain(reqHost, snapshot.blockedDomains)
        if (matchedDomain != null) {
            if (reqHost == pageHost && !isAdSubdomain(reqHost)) {
                return BlockDecision(false)
            }
            return BlockDecision(true, "Ad/Tracker Domain", matchedDomain)
        }

        val isThirdParty = pageHost.isNotEmpty() && !isSameSite(reqHost, pageHost)

        // 2. Check exception URL rules first
        for (rule in snapshot.urlRules) {
            if (!rule.isException) continue
            if (matchesUrlRule(rule, lowerUrl, pageHost, isThirdParty)) {
                return BlockDecision(false)
            }
        }

        // 3. Compiled URL pattern rules
        for (rule in snapshot.urlRules) {
            if (rule.isException) continue
            if (matchesUrlRule(rule, lowerUrl, pageHost, isThirdParty)) {
                return BlockDecision(true, "Filter Pattern", rule.pattern)
            }
        }

        // 4. Aggressive Heuristic Engine (catches rotating ad subdomains & ad paths even before list update!)
        if (siteSettings == null || siteSettings.blockTrackers) {
            if (isAdSubdomain(reqHost) && (isThirdParty || reqHost != pageHost)) {
                return BlockDecision(true, "Heuristic Ad Host", reqHost)
            }
            for (token in heuristicAdPathTokens) {
                if (lowerUrl.contains(token)) {
                    // For first-party requests, still block unmistakable Google/YouTube/popunder ad endpoints
                    if (isThirdParty || token.contains("youtube") || token.contains("pagead") || token.contains("popunder")) {
                        return BlockDecision(true, "Heuristic Ad Path", token)
                    }
                }
            }
        }

        return BlockDecision(false)
    }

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
        if (lower.contains("/popunder") || lower.contains("clickid=") && lower.contains("zoneid=")) return true
        return false
    }

    fun getCosmeticCss(pageHostRaw: String?): String {
        val snapshot = snapshotRef.get()
        val host = normalizeHost(pageHostRaw.orEmpty())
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

        if (selectors.isEmpty()) return ""
        return selectors.joinToString(separator = ",") +
            "{display:none!important;visibility:hidden!important;height:0!important;max-height:0!important;min-height:0!important;opacity:0!important;pointer-events:none!important;overflow:hidden!important;}"
    }

    fun recordBlocked(tabId: String, requestUrl: String, pageUrl: String?, reason: String) {
        val reqHost = extractHost(requestUrl.lowercase()) ?: "unknown"
        val pageHost = pageUrl?.let { extractHost(it.lowercase()) } ?: "global"
        val estimatedBytes = when {
            requestUrl.endsWith(".js", ignoreCase = true) -> 48_000L
            requestUrl.contains("video", ignoreCase = true) || requestUrl.contains("vast", ignoreCase = true) -> 240_000L
            else -> 22_000L
        }

        _stats.update { current ->
            val newTabCounts = current.tabBlockedCounts.toMutableMap()
            newTabCounts[tabId] = (newTabCounts[tabId] ?: 0) + 1

            val newRecentMap = current.recentBlockedByDomain.toMutableMap()
            val list = newRecentMap[pageHost].orEmpty().toMutableList()
            list.add(0, BlockedRequestEntry(requestUrl, reqHost, pageHost, reason))
            if (list.size > 50) {
                list.subList(50, list.size).clear()
            }
            newRecentMap[pageHost] = list

            val newTotal = current.totalBlockedCount + 1
            val newBytes = current.estimatedBytesSaved + estimatedBytes
            onStatsPersisted?.invoke(newTotal, newBytes, current.httpsUpgradesCount)

            current.copy(
                sessionBlockedCount = current.sessionBlockedCount + 1,
                totalBlockedCount = newTotal,
                estimatedBytesSaved = newBytes,
                tabBlockedCounts = newTabCounts,
                recentBlockedByDomain = newRecentMap
            )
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
        _stats.update { current ->
            val newMap = current.tabBlockedCounts.toMutableMap()
            newMap.remove(tabId)
            current.copy(tabBlockedCounts = newMap)
        }
    }

    fun clearSessionLog() {
        _stats.update { it.copy(recentBlockedByDomain = emptyMap()) }
    }

    fun getTabBlockedCount(tabId: String): Int = _stats.value.tabBlockedCounts[tabId] ?: 0

    private fun readLinesInto(stream: InputStream, out: MutableList<String>) {
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            var line: String? = reader.readLine()
            while (line != null) {
                out.add(line)
                line = reader.readLine()
            }
        }
    }

    private fun compileLines(rawLines: List<String>) {
        val blockedDomains = HashSet<String>(16384)
        val exceptionDomains = HashSet<String>(512)
        val urlRules = ArrayList<UrlFilterRule>(1024)
        val globalCosmetics = LinkedHashSet<String>(256)
        val domainCosmetics = HashMap<String, MutableList<String>>()
        val domainCosmeticExceptions = HashMap<String, MutableSet<String>>()
        var count = 0

        for (raw in rawLines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) continue

            val cosmeticExceptionIdx = line.indexOf("#@#")
            if (cosmeticExceptionIdx >= 0) {
                val domainsPart = line.substring(0, cosmeticExceptionIdx)
                val selector = line.substring(cosmeticExceptionIdx + 3).trim()
                if (selector.isNotEmpty() && domainsPart.isNotEmpty()) {
                    domainsPart.split(',').map { normalizeHost(it) }.filter { it.isNotEmpty() }.forEach { dom ->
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
                if (selector.isNotEmpty() &&
                    !selector.startsWith("+js(") &&
                    !selector.startsWith("^") &&
                    !selector.contains(":has-text(") &&
                    !selector.contains(":xpath(") &&
                    !selector.contains(":upward(") &&
                    !selector.contains(":style(")
                ) {
                    if (domainsPart.isEmpty()) {
                        if (globalCosmetics.size < 650) globalCosmetics.add(selector)
                    } else {
                        domainsPart.split(',').map { normalizeHost(it) }.filter { it.isNotEmpty() }.forEach { dom ->
                            val list = domainCosmetics.getOrPut(dom) { ArrayList() }
                            if (list.size < 120) list.add(selector)
                        }
                    }
                    count++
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

            if (patternPart.length >= 4 && urlRules.size < 4500) {
                val cleanPattern = patternPart
                    .removePrefix("||")
                    .removePrefix("|")
                    .removeSuffix("^")
                    .lowercase()
                if (cleanPattern.length >= 4 && !cleanPattern.startsWith("/\\") && !cleanPattern.contains('*')) {
                    val options = if (optionsPart.isEmpty()) emptyList() else optionsPart.lowercase().split(',')
                    var thirdPartyOnly = false
                    var firstPartyOnly = false
                    val included = HashSet<String>()
                    val excluded = HashSet<String>()
                    for (opt in options) {
                        when {
                            opt == "third-party" || opt == "3p" -> thirdPartyOnly = true
                            opt == "~third-party" || opt == "1p" -> firstPartyOnly = true
                            opt.startsWith("domain=") -> {
                                opt.removePrefix("domain=").split('|').forEach { d ->
                                    if (d.startsWith("~")) {
                                        val cleanD = normalizeHost(d.removePrefix("~"))
                                        if (cleanD.isNotEmpty()) excluded.add(cleanD)
                                    } else {
                                        val cleanD = normalizeHost(d)
                                        if (cleanD.isNotEmpty()) included.add(cleanD)
                                    }
                                }
                            }
                        }
                    }
                    urlRules.add(
                        UrlFilterRule(
                            pattern = cleanPattern,
                            isException = isException,
                            thirdPartyOnly = thirdPartyOnly,
                            firstPartyOnly = firstPartyOnly,
                            includedDomains = included,
                            excludedDomains = excluded
                        )
                    )
                    count++
                }
            }
        }

        val newSnapshot = FilterSnapshot(
            blockedDomains = blockedDomains,
            exceptionDomains = exceptionDomains,
            urlRules = urlRules,
            globalCosmeticSelectors = globalCosmetics.toList(),
            domainCosmeticSelectors = domainCosmetics,
            domainCosmeticExceptions = domainCosmeticExceptions,
            totalRuleCount = count
        )
        snapshotRef.set(newSnapshot)
        _stats.update { it.copy(activeRulesCount = count) }
    }

    private fun matchesUrlRule(
        rule: UrlFilterRule,
        lowerUrl: String,
        pageHost: String,
        isThirdParty: Boolean
    ): Boolean {
        if (rule.thirdPartyOnly && !isThirdParty) return false
        if (rule.firstPartyOnly && isThirdParty) return false
        if (rule.includedDomains.isNotEmpty() && !matchesDomainSet(pageHost, rule.includedDomains)) return false
        if (rule.excludedDomains.isNotEmpty() && matchesDomainSet(pageHost, rule.excludedDomains)) return false
        return lowerUrl.contains(rule.pattern)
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

    private fun isKnownAdPopupHost(host: String): Boolean {
        val popupRoots = listOf(
            "popads.net", "popcash.net", "propellerads.com", "propellerclick.com",
            "adsterra.com", "effectivegatecpm.com", "highperformanceformat.com",
            "profitabledisplaynetwork.com", "profitablecpmrate.com", "highcpmrevenuegate.com",
            "clickadu.com", "hilltopads.net", "hilltopads.com", "exoclick.com", "exosrv.com",
            "trafficjunky.net", "juicyads.com", "admaven.com", "ad-maven.com",
            "monetag.com", "onclickalgo.com", "onclickmax.com", "propush.me",
            "galaksion.com", "alwingulla.com", "thaudray.com", "glizauvo.net",
            "dolohen.com", "clickaine.com", "rollerads.com", "mybid.io"
        )
        return popupRoots.any { host == it || host.endsWith(".$it") }
    }

    private fun isAdSubdomain(host: String): Boolean {
        return heuristicAdSubdomainPrefixes.any { host.startsWith(it) }
    }

    private fun isSameSite(hostA: String, hostB: String): Boolean {
        if (hostA == hostB) return true
        val regA = baseDomain(hostA)
        val regB = baseDomain(hostB)
        return regA.isNotEmpty() && regA == regB
    }

    private fun baseDomain(host: String): String {
        val parts = host.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return host
        val last = parts.last()
        val secondLast = parts[parts.size - 2]
        val isTwoPartTld = last.length == 2 && (secondLast == "co" || secondLast == "com" || secondLast == "org" || secondLast == "net" || secondLast == "ac" || secondLast == "go")
        return if (isTwoPartTld && parts.size >= 3) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    private fun extractHost(url: String): String? {
        return runCatching {
            URI(url).host?.lowercase()?.removePrefix("www.")
        }.getOrNull() ?: run {
            val noScheme = url.substringAfter("://", url)
            val hostPort = noScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            val host = hostPort.substringBefore(':').lowercase().removePrefix("www.")
            host.takeIf { it.contains('.') }
        }
    }

    private fun normalizeHost(raw: String): String {
        return raw.trim().lowercase().removePrefix("www.").substringBefore('/').substringBefore(':')
    }

    private fun isValidDomainToken(token: String): Boolean {
        if (token.isEmpty() || token.contains('/') || token.contains('*') || token.contains('?')) return false
        return token.contains('.') && !token.startsWith('.') && !token.endsWith('.')
    }
}
