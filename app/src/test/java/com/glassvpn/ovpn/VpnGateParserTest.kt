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
}
