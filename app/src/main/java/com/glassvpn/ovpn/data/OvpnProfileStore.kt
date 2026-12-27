package com.glassvpn.ovpn.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persists imported .ovpn configs inside app-private storage (filesDir/profiles)
 * so no broad external storage permissions are required.
 */
class OvpnProfileStore(private val context: Context) {

    private val profilesDir = File(context.filesDir, "profiles").apply { mkdirs() }
    private val indexFile = File(profilesDir, "index.json")

    fun loadProfiles(): List<OvpnProfile> {
        val custom = readCustomProfiles()
        return if (custom.isEmpty()) sampleProfiles() else custom + sampleProfiles()
    }

    fun saveCustomProfile(profile: OvpnProfile) {
        val ovpnFile = File(profilesDir, "${profile.id}.ovpn")
        ovpnFile.writeText(profile.rawConfig)

        val current = readCustomProfiles().filterNot { it.id == profile.id }.toMutableList()
        current.add(0, profile)
        writeIndex(current)
    }

    fun deleteCustomProfile(id: String) {
        File(profilesDir, "$id.ovpn").delete()
        val remaining = readCustomProfiles().filterNot { it.id == id }
        writeIndex(remaining)
    }

    fun getOvpnFile(profile: OvpnProfile): File {
        val file = File(profilesDir, "${profile.id}.ovpn")
        if (!file.exists()) {
            file.writeText(profile.rawConfig)
        }
        return file
    }

    private fun readCustomProfiles(): List<OvpnProfile> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.getString("id")
                    val configFile = File(profilesDir, "$id.ovpn")
                    if (!configFile.exists()) continue
                    add(
                        OvpnProfile(
                            id = id,
                            name = obj.getString("name"),
                            flagEmoji = obj.optString("flagEmoji", "🌐"),
                            host = obj.getString("host"),
                            port = obj.getInt("port"),
                            protocol = obj.getString("protocol"),
                            devType = obj.optString("devType", "tun"),
                            cipher = obj.optString("cipher", "AES-256-GCM"),
                            authDigest = obj.optString("authDigest", "SHA256"),
                            requiresAuthUserPass = obj.optBoolean("requiresAuthUserPass", false),
                            hasCa = obj.optBoolean("hasCa", false),
                            hasCert = obj.optBoolean("hasCert", false),
                            hasKey = obj.optBoolean("hasKey", false),
                            hasTlsAuth = obj.optBoolean("hasTlsAuth", false),
                            hasTlsCrypt = obj.optBoolean("hasTlsCrypt", false),
                            redirectGateway = obj.optBoolean("redirectGateway", false),
                            rawConfig = configFile.readText(),
                            isSample = false,
                            latencyMs = obj.optInt("latencyMs", 45),
                            addedAt = obj.optLong("addedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(profiles: List<OvpnProfile>) {
        val array = JSONArray()
        profiles.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("flagEmoji", p.flagEmoji)
                    put("host", p.host)
                    put("port", p.port)
                    put("protocol", p.protocol)
                    put("devType", p.devType)
                    put("cipher", p.cipher)
                    put("authDigest", p.authDigest)
                    put("requiresAuthUserPass", p.requiresAuthUserPass)
                    put("hasCa", p.hasCa)
                    put("hasCert", p.hasCert)
                    put("hasKey", p.hasKey)
                    put("hasTlsAuth", p.hasTlsAuth)
                    put("hasTlsCrypt", p.hasTlsCrypt)
                    put("redirectGateway", p.redirectGateway)
                    put("latencyMs", p.latencyMs)
                    put("addedAt", p.addedAt)
                }
            )
        }
        indexFile.writeText(array.toString(2))
    }

    private fun sampleProfiles(): List<OvpnProfile> = listOf(
        OvpnProfile(
            id = "sample-sg",
            name = "Singapore Core (Sample)",
            flagEmoji = "🇸🇬",
            host = "sg1.example.com",
            port = 1194,
            protocol = "UDP",
            devType = "tun",
            cipher = "AES-256-GCM",
            authDigest = "SHA256",
            requiresAuthUserPass = false,
            hasCa = true,
            hasCert = true,
            hasKey = true,
            hasTlsAuth = false,
            hasTlsCrypt = true,
            redirectGateway = true,
            isSample = true,
            latencyMs = 42,
            rawConfig = """
                # Sample template — import your real .ovpn file to connect
                client
                dev tun
                proto udp
                remote sg1.example.com 1194
                resolv-retry infinite
                nobind
                data-ciphers AES-256-GCM:CHACHA20-POLY1305
                auth SHA256
                redirect-gateway def1
                <ca>
                # Paste your server CA certificate here
                </ca>
                <cert>
                # Paste your client certificate here
                </cert>
                <key>
                # Paste your client private key here
                </key>
                <tls-crypt>
                # Paste your tls-crypt static key here
                </tls-crypt>
            """.trimIndent()
        ),
        OvpnProfile(
            id = "sample-in",
            name = "Mumbai Edge (Sample)",
            flagEmoji = "🇮🇳",
            host = "in-bom.example.com",
            port = 443,
            protocol = "TCP",
            devType = "tun",
            cipher = "CHACHA20-POLY1305",
            authDigest = "SHA256",
            requiresAuthUserPass = true,
            hasCa = true,
            hasCert = false,
            hasKey = false,
            hasTlsAuth = true,
            hasTlsCrypt = false,
            redirectGateway = true,
            isSample = true,
            latencyMs = 28,
            rawConfig = """
                # Sample template — import your real .ovpn file to connect
                client
                dev tun
                proto tcp-client
                remote in-bom.example.com 443
                auth-user-pass
                data-ciphers CHACHA20-POLY1305
                auth SHA256
                redirect-gateway def1
                <ca>
                # Paste your server CA certificate here
                </ca>
                <tls-auth>
                # Paste your tls-auth static key here
                </tls-auth>
            """.trimIndent()
        ),
        OvpnProfile(
            id = "sample-de",
            name = "Frankfurt Privacy (Sample)",
            flagEmoji = "🇩🇪",
            host = "de-fra.example.com",
            port = 1194,
            protocol = "UDP",
            devType = "tun",
            cipher = "AES-256-GCM",
            authDigest = "SHA512",
            requiresAuthUserPass = false,
            hasCa = true,
            hasCert = true,
            hasKey = true,
            hasTlsAuth = false,
            hasTlsCrypt = true,
            redirectGateway = true,
            isSample = true,
            latencyMs = 118,
            rawConfig = """
                # Sample template — import your real .ovpn file to connect
                client
                dev tun
                proto udp
                remote de-fra.example.com 1194
                cipher AES-256-GCM
                auth SHA512
                redirect-gateway def1
                <ca>
                # Paste your server CA certificate here
                </ca>
                <cert>
                # Paste your client certificate here
                </cert>
                <key>
                # Paste your client private key here
                </key>
                <tls-crypt>
                # Paste your tls-crypt static key here
                </tls-crypt>
            """.trimIndent()
        )
    )
}
