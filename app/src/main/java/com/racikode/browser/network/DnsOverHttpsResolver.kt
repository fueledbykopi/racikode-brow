package com.racikode.browser.network

import com.racikode.browser.data.BrowserPreferences
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Ultra-fast Pure-Kotlin RFC 8484 DNS-over-HTTPS (DoH) + Raw UDP DNS Resolver with TTL Caching.
 * Supports Cloudflare, AdGuard, Google, Quad9, NextDNS, and ANY Custom DoH URL or Custom DNS IP!
 */
class DnsOverHttpsResolver(
    private val preferencesProvider: () -> BrowserPreferences
) : Dns {

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    // Dedicated bootstrap HTTP/2 client for DoH queries (avoids circular DNS recursion on bootstrap host)
    private val dohHttpClient: OkHttpClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                // Direct bootstrap IPs for major DoH servers so ISP DNS can't poison DoH itself
                val pinned = BOOTSTRAP_IPS[hostname.lowercase()]
                return if (pinned != null) {
                    pinned.map { InetAddress.getByName(it) }
                } else {
                    Dns.SYSTEM.lookup(hostname)
                }
            }
        })
        .build()

    fun clearCache() {
        cache.clear()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val prefs = preferencesProvider()
        val provider = prefs.dnsProvider
        if (provider == DnsProvider.SYSTEM) {
            return Dns.SYSTEM.lookup(hostname)
        }

        val cleanHost = hostname.trim().lowercase()
        if (cleanHost == "localhost" || isIpLiteral(cleanHost)) {
            return Dns.SYSTEM.lookup(hostname)
        }

        val now = System.currentTimeMillis()
        cache[cleanHost]?.let { entry ->
            if (entry.expiresAtMs > now && entry.addresses.isNotEmpty()) {
                return entry.addresses
            }
        }

        val resolved = runCatching {
            resolveForConfig(cleanHost, provider, prefs.customDnsAddress)
        }.getOrNull()

        if (!resolved.isNullOrEmpty()) {
            cache[cleanHost] = CacheEntry(resolved, now + CACHE_TTL_MS)
            return resolved
        }

        return Dns.SYSTEM.lookup(hostname)
    }

    fun testDns(provider: DnsProvider, customAddress: String, probeHost: String = "example.com"): DnsTestResult {
        val start = System.nanoTime()
        return runCatching {
            val addrs = if (provider == DnsProvider.SYSTEM) {
                Dns.SYSTEM.lookup(probeHost)
            } else {
                resolveForConfig(probeHost, provider, customAddress)
            }
            val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            if (addrs.isNotEmpty()) {
                DnsTestResult(
                    success = true,
                    latencyMs = elapsedMs,
                    resolvedIp = addrs.first().hostAddress,
                    message = "OK • ${elapsedMs}ms (${addrs.first().hostAddress})"
                )
            } else {
                DnsTestResult(false, elapsedMs, null, "Tidak ada jawaban DNS")
            }
        }.getOrElse { err ->
            val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            DnsTestResult(false, elapsedMs, null, err.message ?: "Gagal menghubungi server DNS")
        }
    }

    fun resolveForConfig(
        hostname: String,
        provider: DnsProvider,
        customAddress: String
    ): List<InetAddress> {
        val target = when (provider) {
            DnsProvider.SYSTEM -> return Dns.SYSTEM.lookup(hostname)
            DnsProvider.CUSTOM -> customAddress.trim()
            else -> provider.dohUrl
        }
        if (target.isBlank()) throw UnknownHostException("Custom DNS kosong")

        return if (target.startsWith("https://", ignoreCase = true) || target.startsWith("http://", ignoreCase = true)) {
            queryDoH(target, hostname)
        } else {
            val serverIp = target.substringBefore(':').trim()
            if (serverIp.isBlank()) throw UnknownHostException("IP DNS tidak valid")
            queryUdpDns(serverIp, hostname)
        }
    }

    private fun queryDoH(endpointUrl: String, hostname: String): List<InetAddress> {
        val wireQuery = buildDnsAQueryPacket(hostname)
        val request = Request.Builder()
            .url(endpointUrl)
            .header("Accept", "application/dns-message")
            .post(wireQuery.toRequestBody("application/dns-message".toMediaType()))
            .build()

        dohHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw UnknownHostException("DoH HTTP ${resp.code}")
            }
            val bytes = resp.body?.bytes() ?: throw UnknownHostException("Empty DoH response")
            return parseDnsAResponsePacket(bytes)
        }
    }

    private fun queryUdpDns(dnsServerIp: String, hostname: String): List<InetAddress> {
        val wireQuery = buildDnsAQueryPacket(hostname)
        DatagramSocket().use { socket ->
            socket.soTimeout = 3500
            val serverAddr = InetAddress.getByName(dnsServerIp)
            val sendPacket = DatagramPacket(wireQuery, wireQuery.size, serverAddr, 53)
            socket.send(sendPacket)

            val buf = ByteArray(512)
            val recvPacket = DatagramPacket(buf, buf.size)
            socket.receive(recvPacket)
            return parseDnsAResponsePacket(buf.copyOf(recvPacket.length))
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L

        private val BOOTSTRAP_IPS = mapOf(
            "cloudflare-dns.com" to listOf("1.1.1.1", "1.0.0.1"),
            "security.cloudflare-dns.com" to listOf("1.1.1.2", "1.0.0.2"),
            "dns.adguard-dns.com" to listOf("94.140.14.14", "94.140.15.15"),
            "dns.google" to listOf("8.8.8.8", "8.8.4.4"),
            "dns.quad9.net" to listOf("9.9.9.9", "149.112.112.112"),
            "dns.nextdns.io" to listOf("45.90.28.0", "45.90.30.0")
        )

        fun isValidCustomDnsInput(raw: String): Boolean {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return false
            if (trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10) return true
            return isIpLiteral(trimmed.substringBefore(':'))
        }

        fun isIpLiteral(host: String): Boolean {
            return host.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$""")) || host.contains(':')
        }

        /**
         * Encodes a minimal RFC 1035 standard DNS Type A (IPv4) wire-format query packet.
         */
        fun buildDnsAQueryPacket(hostname: String): ByteArray {
            val out = ByteArrayOutputStream(64)
            // Transaction ID (0x1234), Flags (0x0100 = standard recursive query), QDCOUNT=1
            out.write(0x12); out.write(0x34)
            out.write(0x01); out.write(0x00)
            out.write(0x00); out.write(0x01)
            out.write(0x00); out.write(0x00)
            out.write(0x00); out.write(0x00)
            out.write(0x00); out.write(0x00)

            hostname.trim().trimEnd('.').split('.').forEach { label ->
                val bytes = label.toByteArray(Charsets.UTF_8)
                if (bytes.isNotEmpty() && bytes.size <= 63) {
                    out.write(bytes.size)
                    out.write(bytes)
                }
            }
            out.write(0x00) // End of QNAME
            out.write(0x00); out.write(0x01) // QTYPE = A (1)
            out.write(0x00); out.write(0x01) // QCLASS = IN (1)
            return out.toByteArray()
        }

        /**
         * Parses IPv4 Type A answer records from an RFC 1035 DNS wire-format response packet.
         */
        fun parseDnsAResponsePacket(data: ByteArray): List<InetAddress> {
            if (data.size < 12) return emptyList()
            val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
            val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
            if (anCount <= 0) return emptyList()

            var offset = 12
            // Skip Question section
            for (i in 0 until qdCount) {
                offset = skipDnsName(data, offset)
                offset += 4 // QTYPE + QCLASS
                if (offset > data.size) return emptyList()
            }

            val result = ArrayList<InetAddress>(anCount)
            for (i in 0 until anCount) {
                if (offset >= data.size) break
                offset = skipDnsName(data, offset)
                if (offset + 10 > data.size) break
                val type = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
                val rdLength = ((data[offset + 8].toInt() and 0xFF) shl 8) or (data[offset + 9].toInt() and 0xFF)
                offset += 10
                if (offset + rdLength > data.size) break
                if (type == 1 && rdLength == 4) {
                    val ipBytes = data.copyOfRange(offset, offset + 4)
                    runCatching { result.add(InetAddress.getByAddress(ipBytes)) }
                }
                offset += rdLength
            }
            return result
        }

        private fun skipDnsName(data: ByteArray, start: Int): Int {
            var pos = start
            while (pos < data.size) {
                val len = data[pos].toInt() and 0xFF
                if (len == 0) return pos + 1
                if ((len and 0xC0) == 0xC0) return pos + 2 // Compression pointer
                pos += 1 + len
            }
            return data.size
        }
    }
}
