package com.glassvpn.ovpn.data

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class EngineMode(val label: String) {
    COMPANION_OPENVPN("OpenVPN for Android Bridge"),
    PREVIEW_SIMULATOR("UI Preview Simulator")
}

data class OvpnProfile(
    val id: String,
    val name: String,
    val flagEmoji: String,
    val host: String,
    val port: Int,
    val protocol: String,
    val devType: String,
    val cipher: String,
    val authDigest: String,
    val requiresAuthUserPass: Boolean,
    val hasCa: Boolean,
    val hasCert: Boolean,
    val hasKey: Boolean,
    val hasTlsAuth: Boolean,
    val hasTlsCrypt: Boolean,
    val redirectGateway: Boolean,
    val rawConfig: String,
    val isSample: Boolean = false,
    val latencyMs: Int = 45,
    val addedAt: Long = System.currentTimeMillis()
)

data class LogEntry(
    val timestamp: String,
    val tag: String,
    val message: String
)

data class DnsOption(
    val id: String,
    val label: String,
    val address: String?
) {
    companion object {
        val ALL = listOf(
            DnsOption("cloudflare", "1.1.1.1", "1.1.1.1"),
            DnsOption("quad9", "9.9.9.9", "9.9.9.9"),
            DnsOption("pushed", "Pushed", null)
        )
    }
}
