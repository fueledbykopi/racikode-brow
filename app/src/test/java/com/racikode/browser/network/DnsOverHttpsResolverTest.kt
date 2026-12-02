package com.racikode.browser.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsOverHttpsResolverTest {

    @Test
    fun buildsValidWireFormatDnsAQueryPacket() {
        val packet = DnsOverHttpsResolver.buildDnsAQueryPacket("example.com")
        // Header (12 bytes) + 1+7 ("example") + 1+3 ("com") + 1 (null) + 4 (QTYPE/QCLASS) = 29 bytes
        assertEquals(29, packet.size)
        assertEquals(0x01, packet[5].toInt() and 0xFF) // QDCOUNT = 1
        assertEquals(0x01, packet[packet.size - 3].toInt() and 0xFF) // QTYPE = A
        assertEquals(0x01, packet[packet.size - 1].toInt() and 0xFF) // QCLASS = IN
    }

    @Test
    fun parsesDnsWireFormatARecordResponse() {
        // Minimal DNS response for example.com -> 93.184.216.34
        val query = DnsOverHttpsResolver.buildDnsAQueryPacket("example.com")
        val response = query.copyOf().apply {
            this[2] = 0x81.toByte() // QR=1, RD=1
            this[3] = 0x80.toByte() // RA=1
            this[7] = 0x01.toByte() // ANCOUNT = 1
        } + byteArrayOf(
            0xC0.toByte(), 0x0C.toByte(), // Name pointer to offset 12
            0x00, 0x01, // TYPE A
            0x00, 0x01, // CLASS IN
            0x00, 0x00, 0x00, 0x3C, // TTL 60s
            0x00, 0x04, // RDLENGTH 4
            93.toByte(), 184.toByte(), 216.toByte(), 34.toByte()
        )
        val ips = DnsOverHttpsResolver.parseDnsAResponsePacket(response)
        assertEquals(1, ips.size)
        assertEquals("93.184.216.34", ips.first().hostAddress)
    }

    @Test
    fun validatesCustomDnsInputs() {
        assertTrue(DnsOverHttpsResolver.isValidCustomDnsInput("https://dns.nextdns.io/abc123"))
        assertTrue(DnsOverHttpsResolver.isValidCustomDnsInput("1.1.1.1"))
        assertTrue(DnsOverHttpsResolver.isValidCustomDnsInput("94.140.14.14"))
        assertFalse(DnsOverHttpsResolver.isValidCustomDnsInput(""))
        assertFalse(DnsOverHttpsResolver.isValidCustomDnsInput("not-a-valid-dns"))
    }

    @Test
    fun defaultsToGoogleDns() {
        assertEquals(DnsProvider.GOOGLE, DnsProvider.fromId(null))
        assertEquals(DnsProvider.GOOGLE, DnsProvider.fromId("unknown_provider"))
    }
}
