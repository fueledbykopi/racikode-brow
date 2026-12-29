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

/**
 * Ultra-fast, zero-allocation 3-hash Bloom Filter backed by a compact LongArray bitset.
 * Allows checking domains & URL tokens directly on a CharSequence slice [start, end)
 * with ZERO String or HashSet heap allocations on the 95%+ non-ad fast path.
 */
class StringBloomFilter private constructor(
    private val bits: LongArray,
    private val bitMask: Int
) {
    val isEmpty: Boolean
        get() = bits.isEmpty()

    fun add(value: String) {
        if (bits.isEmpty() || value.isEmpty()) return
        val h1 = hash1(value, 0, value.length)
        val h2 = hash2(value, 0, value.length)
        setBit(h1 and bitMask)
        setBit(h2 and bitMask)
        setBit((h1 + h2 * 31) and bitMask)
    }

    fun mightContain(value: String): Boolean {
        if (bits.isEmpty()) return false
        return mightContainSlice(value, 0, value.length)
    }

    fun mightContainSlice(src: String, start: Int, end: Int): Boolean {
        if (bits.isEmpty() || end <= start) return false
        val h1 = hash1(src, start, end)
        if (!getBit(h1 and bitMask)) return false
        val h2 = hash2(src, start, end)
        if (!getBit(h2 and bitMask)) return false
        return getBit((h1 + h2 * 31) and bitMask)
    }

    private fun setBit(bitIdx: Int) {
        bits[bitIdx ushr 6] = bits[bitIdx ushr 6] or (1L shl (bitIdx and 63))
    }

    private fun getBit(bitIdx: Int): Boolean {
        return (bits[bitIdx ushr 6] and (1L shl (bitIdx and 63))) != 0L
    }

    private fun hash1(s: String, start: Int, end: Int): Int {
        var h = -0x7ee3623b // FNV-1a 32-bit offset basis
        for (i in start until end) {
            h = (h xor s[i].code) * 0x01000193
        }
        h = h xor (h ushr 16)
        return h
    }

    private fun hash2(s: String, start: Int, end: Int): Int {
        var h = 5381
        for (i in start until end) {
            h = ((h shl 5) + h) xor s[i].code
        }
        h = h xor (h ushr 13)
        return h
    }

    companion object {
        val EMPTY = StringBloomFilter(LongArray(0), 0)

        /**
         * Creates a power-of-two bitset Bloom filter.
         * @param bitCountPowerOfTwo e.g. 1 shl 20 = 1,048,576 bits (128 KB)
         */
        fun create(bitCountPowerOfTwo: Int): StringBloomFilter {
            val sizeBits = bitCountPowerOfTwo.coerceAtLeast(1024)
            return StringBloomFilter(LongArray(sizeBits ushr 6), sizeBits - 1)
        }
    }
}

data class FilterSnapshot(
    val blockedDomains: Set<String> = emptySet(),
    val exceptionDomains: Set<String> = emptySet(),
    val blockedDomainBloom: StringBloomFilter = StringBloomFilter.EMPTY,
    val exceptionByToken: Map<String, List<UrlFilterRule>> = emptyMap(),
    val exceptionTokenBloom: StringBloomFilter = StringBloomFilter.EMPTY,
    val fallbackExceptions: List<UrlFilterRule> = emptyList(),
    val blockByToken: Map<String, List<UrlFilterRule>> = emptyMap(),
    val blockTokenBloom: StringBloomFilter = StringBloomFilter.EMPTY,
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
