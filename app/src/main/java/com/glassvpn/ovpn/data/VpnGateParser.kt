package com.glassvpn.ovpn.data

import java.util.Base64

/**
 * Parses the official VPN Gate CSV API feed (https://www.vpngate.net/api/iphone/)
 * into ready-to-use [OvpnProfile] entries with decoded `.ovpn` configurations.
 *
 * Pure JVM Kotlin (no Android framework calls) so it can be unit-tested directly.
 */
object VpnGateParser {

    fun parseCsv(
        csvText: String,
        maxServers: Int = 60,
        base64Decoder: (String) -> String = { b64 ->
            String(Base64.getMimeDecoder().decode(b64), Charsets.UTF_8)
        }
    ): List<OvpnProfile> {
        val results = mutableListOf<OvpnProfile>()

        for (rawLine in csvText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("*") || line.startsWith("#")) continue

            val cols = line.split(',')
            if (cols.size < 15) continue

            val hostName = cols[0].trim()
            val ip = cols[1].trim()
            val score = cols[2].trim().toLongOrNull() ?: 0L
            val ping = cols[3].trim().toIntOrNull()?.coerceAtLeast(1) ?: 999
            val speedBps = cols[4].trim().toLongOrNull() ?: 0L
            val countryLong = cols[5].trim().ifEmpty { "Global" }
            val countryShort = cols[6].trim().uppercase()
            val sessions = cols[7].trim().toIntOrNull() ?: 0
            val uptimeMs = cols[8].trim().toLongOrNull() ?: 0L
            val operator = cols[12].trim()
            val b64Config = cols[14].trim()

            if (ip.isEmpty() || b64Config.isEmpty()) continue

            val decoded = runCatching { base64Decoder(b64Config) }.getOrNull() ?: continue
            if (decoded.isBlank() || !decoded.contains("remote", ignoreCase = true)) continue

            val displayName = "$countryLong · $hostName"
            val parsed = OvpnParser.parse(
                rawConfig = decoded,
                fallbackName = displayName,
                isSample = false
            )
            if (parsed is OvpnParseResult.Success) {
                val base = parsed.profile
                results.add(
                    base.copy(
                        id = "vg-${ip.replace('.', '-')}-${base.port}-${base.protocol.lowercase()}",
                        name = displayName,
                        flagEmoji = countryCodeToFlag(countryShort),
                        source = ProfileSource.VPNGATE,
                        isSample = false,
                        countryShort = countryShort,
                        countryLong = countryLong,
                        ipAddress = ip,
                        speedBps = speedBps,
                        sessions = sessions,
                        score = score,
                        uptimeMs = uptimeMs,
                        operator = operator,
                        latencyMs = ping
                    )
                )
            }
        }

        // Deduplicate by endpoint and prioritize best score + fastest speed
        return results
            .distinctBy { it.id }
            .sortedWith(compareByDescending<OvpnProfile> { it.score }.thenByDescending { it.speedBps })
            .take(maxServers)
    }

    /**
     * Converts a 2-letter ISO country code (e.g. "JP", "IN", "US") into its Unicode flag emoji.
     */
    fun countryCodeToFlag(code: String): String {
        val clean = code.trim().uppercase()
        if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return "🌐"
        val first = Character.toChars(0x1F1E6 + (clean[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (clean[1] - 'A'))
        return String(first) + String(second)
    }
}
