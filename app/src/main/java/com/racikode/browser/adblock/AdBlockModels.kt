package com.racikode.browser.adblock

enum class ResourceType {
    MAIN_FRAME,
    SUB_FRAME,
    SCRIPT,
    IMAGE,
    STYLESHEET,
    XHR,
    MEDIA,
    OTHER
}

data class SiteShieldSettings(
    val domain: String,
    val shieldsEnabled: Boolean = true,
    val blockTrackers: Boolean = true,
    val cosmeticFiltering: Boolean = true,
    val antiFingerprinting: Boolean = true,
    val httpsUpgrade: Boolean = true,
    val blockScripts: Boolean = false,
    val blockThirdPartyCookies: Boolean = true
)

data class BlockedRequestEntry(
    val requestUrl: String,
    val domain: String,
    val pageDomain: String,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class BlockDecision(
    val shouldBlock: Boolean,
    val reason: String = "",
    val matchedRule: String = ""
)

data class UrlFilterRule(
    val pattern: String,
    val wildcardParts: List<String> = emptyList(),
    val isException: Boolean = false,
    val isDomainAnchored: Boolean = false,
    val thirdPartyOnly: Boolean = false,
    val firstPartyOnly: Boolean = false,
    val includedDomains: Set<String> = emptySet(),
    val excludedDomains: Set<String> = emptySet(),
    val resourceTypes: Set<ResourceType> = emptySet()
)

data class FilterSnapshot(
    val blockedDomains: Set<String> = emptySet(),
    val exceptionDomains: Set<String> = emptySet(),
    val exceptionByToken: Map<String, List<UrlFilterRule>> = emptyMap(),
    val fallbackExceptions: List<UrlFilterRule> = emptyList(),
    val blockByToken: Map<String, List<UrlFilterRule>> = emptyMap(),
    val fallbackBlocks: List<UrlFilterRule> = emptyList(),
    val globalCosmeticSelectors: List<String> = emptyList(),
    val domainCosmeticSelectors: Map<String, List<String>> = emptyMap(),
    val domainCosmeticExceptions: Map<String, Set<String>> = emptyMap(),
    val totalRuleCount: Int = 0
)

data class AdBlockStats(
    val sessionBlockedCount: Long = 0L,
    val totalBlockedCount: Long = 0L,
    val estimatedBytesSaved: Long = 0L,
    val httpsUpgradesCount: Long = 0L,
    val activeRulesCount: Int = 0,
    val tabBlockedCounts: Map<String, Int> = emptyMap(),
    val recentBlockedByDomain: Map<String, List<BlockedRequestEntry>> = emptyMap()
) {
    val estimatedTimeSavedMs: Long
        get() = totalBlockedCount * 55L
}

data class FilterListSubscription(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val enabled: Boolean = true,
    val lastUpdatedMs: Long = 0L,
    val ruleCount: Int = 0,
    val isUpdating: Boolean = false,
    val lastError: String? = null
)
