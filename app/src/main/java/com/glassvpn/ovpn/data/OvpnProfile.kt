package com.glassvpn.ovpn.data

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class ProfileSource {
    VPNGATE,
    CUSTOM,
    SAMPLE
}

enum class ServerFilter(val label: String) {
    ALL("All"),
    FASTEST("Fastest"),
    LOW_PING("Low Ping"),
    VPNGATE("VPN Gate"),
    CUSTOM("My .ovpn")
}

enum class EngineMode(val label: String) {
    COMPANION_OPENVPN("OpenVPN for Android Bridge"),
    PREVIEW_SIMULATOR("Ready (Open .ovpn via OpenVPN app)")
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
    val source: ProfileSource = if (isSample) ProfileSource.SAMPLE else ProfileSource.CUSTOM,
    val countryShort: String = "",
    val countryLong: String = "",
    val ipAddress: String = "",
    val speedBps: Long = 0L,
    val sessions: Int = 0,
    val score: Long = 0L,
    val uptimeMs: Long = 0L,
    val operator: String = "",
    val latencyMs: Int = 45,
    val addedAt: Long = System.currentTimeMillis()
) {
    val speedMbpsFormatted: String
        get() = if (speedBps > 0L) {
            "%.1f Mbps".format(speedBps / 1_000_000.0)
        } else {
            "—"
        }

    val uptimeFormatted: String
        get() {
            if (uptimeMs <= 0L) return "—"
            val totalHours = uptimeMs / 3_600_000L
            val days = totalHours / 24
            val hours = totalHours % 24
            return if (days > 0) "${days}d ${hours}h" else "${hours}h"
        }
}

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
