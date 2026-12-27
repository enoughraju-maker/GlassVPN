package com.glassvpn.ovpn

import com.glassvpn.ovpn.data.ProfileSource
import com.glassvpn.ovpn.data.VpnGateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class VpnGateParserTest {

    @Test
    fun parsesVpnGateCsvFeedAndDecodesBase64Ovpn() {
        val ovpn = """
            dev tun
            proto tcp
            remote 219.100.37.179 443
            cipher AES-128-CBC
            data-ciphers AES-128-CBC
            auth SHA1
            <ca>
            DUMMY_CA
            </ca>
        """.trimIndent()
        val encoded = Base64.getEncoder().encodeToString(ovpn.toByteArray(Charsets.UTF_8))

        val csv = """
            *vpn_servers
            #HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64
            public-vpn-187,219.100.37.179,2956001,24,490890836,Japan,JP,107,5523125783,21245889,1052795,2weeks,Univ Tsukuba,,$encoded
            *
        """.trimIndent()

        val servers = VpnGateParser.parseCsv(csv)
        assertEquals(1, servers.size)
        val s = servers.first()
        assertEquals(ProfileSource.VPNGATE, s.source)
        assertEquals("Japan · public-vpn-187", s.name)
        assertEquals("🇯🇵", s.flagEmoji)
        assertEquals("219.100.37.179", s.ipAddress)
        assertEquals(443, s.port)
        assertEquals("TCP", s.protocol)
        assertEquals(24, s.latencyMs)
        assertEquals(107, s.sessions)
        assertEquals("AES-128-CBC", s.cipher)
        assertTrue(s.hasCa)
    }

    @Test
    fun convertsCountryCodesToFlagEmojis() {
        assertEquals("🇮🇳", VpnGateParser.countryCodeToFlag("IN"))
        assertEquals("🇯🇵", VpnGateParser.countryCodeToFlag("jp"))
        assertEquals("🇺🇸", VpnGateParser.countryCodeToFlag("US"))
        assertEquals("🌐", VpnGateParser.countryCodeToFlag("invalid"))
    }

    @Test
    fun balancesCountriesAndMergesFeeds() {
        val ovpn = "dev tun\nproto tcp\nremote 1.2.3.4 443\ncipher AES-128-CBC\nauth SHA1\n<ca>\nCA\n</ca>"
        val b64 = Base64.getEncoder().encodeToString(ovpn.toByteArray(Charsets.UTF_8))
        val csvA = """
            *vpn_servers
            #Header
            jp1,10.0.0.1,900,10,100000,Japan,JP,10,100,100,100,2weeks,op,,$b64
            jp2,10.0.0.2,800,12,100000,Japan,JP,10,100,100,100,2weeks,op,,$b64
            jp3,10.0.0.3,700,14,100000,Japan,JP,10,100,100,100,2weeks,op,,$b64
            *
        """.trimIndent()
        val csvB = """
            *vpn_servers
            #Header
            us1,10.0.0.4,500,30,100000,United States,US,5,100,100,100,2weeks,op,,$b64
            jp1,10.0.0.1,950,10,100000,Japan,JP,10,100,100,100,2weeks,op,,$b64
            *
        """.trimIndent()

        val merged = VpnGateParser.mergeRawCsvs(listOf(csvA, csvB))
        val servers = VpnGateParser.parseCsv(merged, maxServers = 2)
        assertEquals(2, servers.size)
        // Round-robin should pick 1 JP + 1 US instead of 2 JP servers
        assertEquals(setOf("JP", "US"), servers.map { it.countryShort }.toSet())
        assertEquals(950L, servers.first { it.countryShort == "JP" }.score)
    }
}
