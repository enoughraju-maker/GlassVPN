package com.glassvpn.ovpn

import com.glassvpn.ovpn.data.OvpnParseResult
import com.glassvpn.ovpn.data.OvpnParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OvpnParserTest {

    @Test
    fun parsesStandardInlineOvpnConfig() {
        val sample = """
            client
            dev tun
            proto tcp-client
            remote mumbai.example.com 443
            auth-user-pass
            data-ciphers CHACHA20-POLY1305:AES-256-GCM
            auth SHA512
            redirect-gateway def1
            <ca>
            -----BEGIN CERTIFICATE-----
            DUMMY
            -----END CERTIFICATE-----
            </ca>
            <tls-crypt>
            DUMMY_KEY
            </tls-crypt>
        """.trimIndent()

        val result = OvpnParser.parse(sample, "Mumbai VPS.ovpn")
        assertTrue(result is OvpnParseResult.Success)
        val profile = (result as OvpnParseResult.Success).profile
        assertEquals("Mumbai VPS", profile.name)
        assertEquals("mumbai.example.com", profile.host)
        assertEquals(443, profile.port)
        assertEquals("TCP", profile.protocol)
        assertEquals("tun", profile.devType)
        assertEquals("CHACHA20-POLY1305", profile.cipher)
        assertEquals("SHA512", profile.authDigest)
        assertTrue(profile.requiresAuthUserPass)
        assertTrue(profile.hasCa)
        assertFalse(profile.hasCert)
        assertFalse(profile.hasKey)
        assertTrue(profile.hasTlsCrypt)
        assertTrue(profile.redirectGateway)
    }

    @Test
    fun failsWhenRemoteDirectiveMissing() {
        val result = OvpnParser.parse("client\ndev tun\nproto udp", "bad.ovpn")
        assertTrue(result is OvpnParseResult.Failure)
    }
}
