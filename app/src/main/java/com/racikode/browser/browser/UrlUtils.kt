package com.racikode.browser.browser

import java.net.URI
import java.net.URLEncoder

object UrlUtils {

    private val ipOrLocalhostRegex = Regex("""^(localhost|\d{1,3}(\.\d{1,3}){3})(:\d+)?(/.*)?$""", RegexOption.IGNORE_CASE)
    private val domainLikeRegex = Regex("""^[a-z0-9.-]+\.[a-z]{2,}(:\d+)?(/.*)?$""", RegexOption.IGNORE_CASE)

    fun resolveInput(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("about:") ||
            lower.startsWith("file://") ||
            lower.startsWith("javascript:")
        ) {
            return trimmed
        }

        if (!trimmed.contains(' ') && (ipOrLocalhostRegex.matches(trimmed) || domainLikeRegex.matches(trimmed))) {
            val scheme = if (ipOrLocalhostRegex.matches(trimmed)) "http" else "https"
            return "$scheme://$trimmed"
        }

        val encoded = runCatching { URLEncoder.encode(trimmed, "UTF-8") }.getOrDefault(trimmed)
        return searchEngine.searchUrlTemplate.replace("%s", encoded)
    }

    fun extractDomain(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return runCatching {
            URI(url).host?.lowercase()?.removePrefix("www.") ?: ""
        }.getOrElse {
            url.substringAfter("://", url)
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore(':')
                .lowercase()
                .removePrefix("www.")
        }
    }

    fun formatDisplayHost(url: String?): String {
        if (url.isNullOrBlank()) return "Search or enter website"
        val lower = url.lowercase()
        if (lower.startsWith("about:")) return url
        val host = extractDomain(url)
        return host.ifEmpty { url }
    }

    fun upgradeToHttps(url: String): String? {
        if (!url.startsWith("http://", ignoreCase = true)) return null
        val host = extractDomain(url)
        if (host.isEmpty() || host == "localhost" || host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))) {
            return null
        }
        return "https://" + url.substring(7)
    }

    fun extractIntentFallbackUrl(intentUri: String): String? {
        if (!intentUri.startsWith("intent://", ignoreCase = true)) return null
        val marker = "S.browser_fallback_url="
        val idx = intentUri.indexOf(marker)
        if (idx < 0) return null
        val start = idx + marker.length
        val end = intentUri.indexOf(';', start).let { if (it < 0) intentUri.length else it }
        val encoded = intentUri.substring(start, end)
        return runCatching { java.net.URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
    }

    fun monogramForTitle(title: String?, url: String?): String {
        val host = extractDomain(url)
        val source = host.ifBlank { title.orEmpty() }.trim()
        return source.firstOrNull()?.uppercaseChar()?.toString() ?: "B"
    }
}
