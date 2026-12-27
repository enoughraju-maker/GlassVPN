package com.glassvpn.ovpn.data

import java.util.UUID

sealed class OvpnParseResult {
    data class Success(val profile: OvpnProfile) : OvpnParseResult()
    data class Failure(val reason: String) : OvpnParseResult()
}

/**
 * Parses standard OpenVPN (.ovpn) client configuration files, including inline
 * PEM certificate blocks (<ca>, <cert>, <key>, <tls-auth>, <tls-crypt>, <tls-crypt-v2>).
 */
object OvpnParser {

    private val CA_REGEX = Regex("<ca>([\\s\\S]*?)</ca>", RegexOption.IGNORE_CASE)
    private val CERT_REGEX = Regex("<cert>([\\s\\S]*?)</cert>", RegexOption.IGNORE_CASE)
    private val KEY_REGEX = Regex("<key>([\\s\\S]*?)</key>", RegexOption.IGNORE_CASE)
    private val TLS_AUTH_REGEX = Regex("<tls-auth>([\\s\\S]*?)</tls-auth>", RegexOption.IGNORE_CASE)
    private val TLS_CRYPT_REGEX = Regex("<tls-crypt(-v2)?>([\\s\\S]*?)</tls-crypt(-v2)?>", RegexOption.IGNORE_CASE)

    fun parse(
        rawConfig: String,
        fallbackName: String = "Imported Profile",
        isSample: Boolean = false
    ): OvpnParseResult {
        val trimmed = rawConfig.trim()
        if (trimmed.isEmpty()) {
            return OvpnParseResult.Failure("The .ovpn file is empty.")
        }

        var host: String? = null
        var port = 1194
        var protocol = "UDP"
        var devType = "tun"
        var cipher = "AES-256-GCM"
        var authDigest = "SHA256"
        var requiresAuth = false
        var redirectGateway = false

        val lines = trimmed.lineSequence()
        var inInlineBlock = false
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue

            if (line.startsWith("<") && !line.startsWith("</")) {
                inInlineBlock = true
                continue
            }
            if (line.startsWith("</")) {
                inInlineBlock = false
                continue
            }
            if (inInlineBlock) continue

            val parts = line.split(Regex("\\s+"))
            if (parts.isEmpty()) continue

            when (parts[0].lowercase()) {
                "remote" -> {
                    if (host == null && parts.size >= 2) {
                        host = parts[1]
                        if (parts.size >= 3) {
                            parts[2].toIntOrNull()?.let { port = it }
                        }
                        if (parts.size >= 4) {
                            protocol = normalizeProto(parts[3])
                        }
                    }
                }
                "port" -> parts.getOrNull(1)?.toIntOrNull()?.let { port = it }
                "proto" -> parts.getOrNull(1)?.let { protocol = normalizeProto(it) }
                "dev" -> parts.getOrNull(1)?.let { devType = it.lowercase() }
                "cipher" -> parts.getOrNull(1)?.let { cipher = it.uppercase() }
                "data-ciphers" -> parts.getOrNull(1)?.split(":")?.firstOrNull()?.let {
                    if (it.isNotBlank()) cipher = it.uppercase()
                }
                "auth" -> parts.getOrNull(1)?.let { authDigest = it.uppercase() }
                "auth-user-pass" -> requiresAuth = true
                "redirect-gateway" -> redirectGateway = true
            }
        }

        if (host.isNullOrBlank()) {
            return OvpnParseResult.Failure("Missing required 'remote <host> [port]' directive.")
        }

        val cleanName = fallbackName
            .removeSuffix(".ovpn")
            .removeSuffix(".conf")
            .trim()
            .ifEmpty { host }

        val profile = OvpnProfile(
            id = if (isSample) "sample-${host.hashCode()}" else UUID.randomUUID().toString(),
            name = cleanName,
            flagEmoji = inferFlag(cleanName, host),
            host = host,
            port = port,
            protocol = protocol,
            devType = devType,
            cipher = cipher,
            authDigest = authDigest,
            requiresAuthUserPass = requiresAuth,
            hasCa = CA_REGEX.containsMatchIn(trimmed),
            hasCert = CERT_REGEX.containsMatchIn(trimmed),
            hasKey = KEY_REGEX.containsMatchIn(trimmed),
            hasTlsAuth = TLS_AUTH_REGEX.containsMatchIn(trimmed),
            hasTlsCrypt = TLS_CRYPT_REGEX.containsMatchIn(trimmed),
            redirectGateway = redirectGateway,
            rawConfig = trimmed,
            isSample = isSample,
            latencyMs = (24..120).random()
        )
        return OvpnParseResult.Success(profile)
    }

    private fun normalizeProto(raw: String): String {
        val upper = raw.uppercase()
        return when {
            upper.startsWith("TCP") -> "TCP"
            upper.startsWith("UDP") -> "UDP"
            else -> upper
        }
    }

    private fun inferFlag(name: String, host: String): String {
        val hint = "$name $host".lowercase()
        return when {
            "singapore" in hint || hint.startsWith("sg") || ".sg" in hint -> "🇸🇬"
            "mumbai" in hint || "india" in hint || "in-" in hint -> "🇮🇳"
            "frankfurt" in hint || "germany" in hint || "de-" in hint -> "🇩🇪"
            "tokyo" in hint || "japan" in hint || "jp-" in hint -> "🇯🇵"
            "london" in hint || "uk-" in hint -> "🇬🇧"
            "usa" in hint || "new york" in hint || "us-" in hint -> "🇺🇸"
            "netherlands" in hint || "amsterdam" in hint || "nl-" in hint -> "🇳🇱"
            else -> "🌐"
        }
    }
}
