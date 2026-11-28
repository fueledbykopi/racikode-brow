package com.racikode.browser.adblock

import java.net.URI

/**
 * Strips known ad-tech and cross-site tracking query parameters cleanly
 * while preserving functional parameters and URL fragments.
 */
object TrackingParamStripper {

    private val exactTrackingParams = hashSetOf(
        "fbclid",
        "gclid",
        "dclid",
        "gbraid",
        "wbraid",
        "msclkid",
        "twclid",
        "igshid",
        "igsh",
        "yclid",
        "ymclid",
        "mc_cid",
        "mc_eid",
        "_hsenc",
        "_hsmi",
        "hsctatracking",
        "mkt_tok",
        "oly_anon_id",
        "oly_enc_id",
        "vero_id",
        "vero_conv",
        "wickedid",
        "s_kwcid",
        "ef_id",
        "rb_clickid",
        "spm",
        "scm",
        "algo_expid",
        "si",
        "pp",
        "feature",
        "ref_src",
        "ref_url",
        "__twitter_impression",
        "guccounter",
        "guce_referrer",
        "guce_referrer_sig",
        "_openstat",
        "trk",
        "trkinfo"
    )

    private val trackingPrefixes = listOf(
        "utm_",
        "hsa_",
        "mtm_",
        "pk_",
        "piwik_",
        "matomo_"
    )

    fun strip(rawUrl: String): String {
        if (!rawUrl.contains('?')) return rawUrl
        val hashIdx = rawUrl.indexOf('#')
        val baseAndQuery = if (hashIdx >= 0) rawUrl.substring(0, hashIdx) else rawUrl
        val fragment = if (hashIdx >= 0) rawUrl.substring(hashIdx) else ""

        val qIdx = baseAndQuery.indexOf('?')
        if (qIdx < 0 || qIdx == baseAndQuery.length - 1) return rawUrl

        val base = baseAndQuery.substring(0, qIdx)
        val query = baseAndQuery.substring(qIdx + 1)
        if (query.isEmpty()) return rawUrl

        // Avoid breaking OAuth / payment callbacks on sensitive endpoints
        val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull().orEmpty()
        if (host.contains("accounts.google.") || host.contains("login.") || host.contains("oauth")) {
            return rawUrl
        }

        val keptPairs = ArrayList<String>()
        var changed = false
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eqIdx = pair.indexOf('=')
            val key = (if (eqIdx >= 0) pair.substring(0, eqIdx) else pair).lowercase()
            if (isTrackingParam(key, host)) {
                changed = true
            } else {
                keptPairs.add(pair)
            }
        }

        if (!changed) return rawUrl
        val rebuilt = if (keptPairs.isEmpty()) base else "$base?${keptPairs.joinToString("&")}"
        return "$rebuilt$fragment"
    }

    private fun isTrackingParam(key: String, host: String): Boolean {
        if (trackingPrefixes.any { key.startsWith(it) }) return true
        // Preserve YouTube 'si' only if inside embed/api, strip everywhere else
        if (key == "si" && host.contains("youtube.com")) return true
        if (key == "feature" && !host.contains("youtube.com")) return false
        if (key == "pp" && !host.contains("youtube.com")) return false
        return exactTrackingParams.contains(key)
    }
}
