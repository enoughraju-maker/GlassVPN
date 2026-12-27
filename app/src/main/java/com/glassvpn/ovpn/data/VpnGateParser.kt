package com.glassvpn.ovpn.data

import java.util.Base64

/**
 * Parses VPN Gate CSV feeds (https://www.vpngate.net/api/iphone/ and mirrors)
 * into ready-to-connect [OvpnProfile] entries with balanced multi-country selection.
 *
 * Pure JVM Kotlin (no Android framework calls) so it can be unit-tested directly.
 */
object VpnGateParser {

    fun parseCsv(
        csvText: String,
        maxServers: Int = 120,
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

            val cleanCountry = countryLong.replace("Republic of", "").replace("Korea ", "South Korea").trim().ifEmpty { countryLong }
            val displayName = "$cleanCountry · $hostName"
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
                        countryLong = cleanCountry,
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

        val unique = results
            .distinctBy { it.id }
            .sortedWith(compareByDescending<OvpnProfile> { it.score }.thenByDescending { it.speedBps })

        return balanceByCountry(unique, maxServers)
    }

    /**
     * Merges multiple raw VPN Gate CSV payloads, deduplicating by IP address and keeping
     * the higher-score entry when a server appears in more than one feed.
     */
    fun mergeRawCsvs(csvPayloads: List<String>): String {
        val byIp = LinkedHashMap<String, Pair<Long, String>>()
        for (csv in csvPayloads) {
            for (rawLine in csv.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("*") || line.startsWith("#")) continue
                val cols = line.split(',')
                if (cols.size < 15) continue
                val ip = cols[1].trim()
                if (ip.isEmpty() || cols[14].trim().isEmpty()) continue
                val score = cols[2].trim().toLongOrNull() ?: 0L
                val existing = byIp[ip]
                if (existing == null || score > existing.first) {
                    byIp[ip] = score to line
                }
            }
        }
        return buildString {
            appendLine("*vpn_servers")
            appendLine("#HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64")
            for ((_, line) in byIp.values) {
                appendLine(line)
            }
            appendLine("*")
        }
    }

    /**
     * Round-robin selection across countries so smaller countries (e.g. US, RO, SA, TH, IT, VN)
     * are always represented right alongside high-volume countries (JP, KR).
     */
    private fun balanceByCountry(sortedProfiles: List<OvpnProfile>, maxServers: Int): List<OvpnProfile> {
        if (sortedProfiles.size <= 1) return sortedProfiles.take(maxServers)

        val buckets = LinkedHashMap<String, ArrayDeque<OvpnProfile>>()
        for (profile in sortedProfiles) {
            val key = profile.countryShort.ifBlank { "GLOBAL" }
            buckets.getOrPut(key) { ArrayDeque() }.addLast(profile)
        }

        val balanced = mutableListOf<OvpnProfile>()
        val activeKeys = buckets.keys.toMutableList()
        while (balanced.size < maxServers && activeKeys.isNotEmpty()) {
            val iter = activeKeys.iterator()
            while (iter.hasNext() && balanced.size < maxServers) {
                val key = iter.next()
                val queue = buckets[key]
                if (queue == null || queue.isEmpty()) {
                    iter.remove()
                } else {
                    balanced.add(queue.removeFirst())
                    if (queue.isEmpty()) iter.remove()
                }
            }
        }
        return balanced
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
