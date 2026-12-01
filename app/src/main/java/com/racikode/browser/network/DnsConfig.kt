package com.racikode.browser.network

enum class DnsProvider(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val dohUrl: String,
    val bootstrapIp: String
) {
    SYSTEM(
        id = "system",
        displayName = "System Default",
        subtitle = "Gunakan DNS jaringan / Android Private DNS",
        dohUrl = "",
        bootstrapIp = ""
    ),
    CLOUDFLARE(
        id = "cloudflare",
        displayName = "Cloudflare (1.1.1.1)",
        subtitle = "Tercepat & anti-sensor ISP (DoH)",
        dohUrl = "https://cloudflare-dns.com/dns-query",
        bootstrapIp = "1.1.1.1"
    ),
    CLOUDFLARE_SECURITY(
        id = "cloudflare_sec",
        displayName = "Cloudflare Security (1.1.1.2)",
        subtitle = "Cepat + blokir malware & phishing",
        dohUrl = "https://security.cloudflare-dns.com/dns-query",
        bootstrapIp = "1.1.1.2"
    ),
    ADGUARD(
        id = "adguard",
        displayName = "AdGuard DNS",
        subtitle = "Blokir iklan & tracker di level DNS",
        dohUrl = "https://dns.adguard-dns.com/dns-query",
        bootstrapIp = "94.140.14.14"
    ),
    GOOGLE(
        id = "google",
        displayName = "Google Public DNS (8.8.8.8)",
        subtitle = "Stabil & global anycast latency rendah",
        dohUrl = "https://dns.google/dns-query",
        bootstrapIp = "8.8.8.8"
    ),
    QUAD9(
        id = "quad9",
        displayName = "Quad9 Security (9.9.9.9)",
        subtitle = "Privasi Swiss + proteksi threat intelligence",
        dohUrl = "https://dns.quad9.net/dns-query",
        bootstrapIp = "9.9.9.9"
    ),
    NEXTDNS(
        id = "nextdns",
        displayName = "NextDNS",
        subtitle = "DNS privasi modern & kustomisasi cepat",
        dohUrl = "https://dns.nextdns.io",
        bootstrapIp = "45.90.28.0"
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom DNS",
        subtitle = "Masukkan URL DoH (https://...) atau IP DNS (1.1.1.1)",
        dohUrl = "",
        bootstrapIp = ""
    );

    companion object {
        fun fromId(id: String?): DnsProvider {
            return entries.firstOrNull { it.id == id } ?: CLOUDFLARE
        }
    }
}

data class DnsTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val resolvedIp: String?,
    val message: String
)
