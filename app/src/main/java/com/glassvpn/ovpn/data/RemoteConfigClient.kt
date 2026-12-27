package com.glassvpn.ovpn.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RemoteAppConfig(
    val adsEnabled: Boolean = true,
    val bannerEnabled: Boolean = true,
    val interstitialEnabled: Boolean = true,
    val rewardedEnabled: Boolean = true,
    val admobBannerId: String? = null,
    val admobInterstitialId: String? = null,
    val admobRewardedId: String? = null,
    val rewardBoostMinutes: Int = 30,
    val interstitialCooldownSec: Int = 60,
    val privacyPolicyUrl: String? = null,
    val supportEmail: String? = null,
    val appNotice: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val minVersionCode: Int = 1
)

/**
 * Fetches live settings (AdMob IDs, toggles, Privacy Policy URL, support email,
 * maintenance mode, notices) and admin-published servers from the GlassVPN Admin Panel,
 * including a real-time Server-Sent Events (/api/public/stream) subscription so admin
 * changes reflect in the app within ~1 second.
 */
object RemoteConfigClient {

    suspend fun fetchConfig(baseUrl: String): RemoteAppConfig? = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext null
        val json = runCatching { httpGet("${baseUrl.trimEnd('/')}/api/public/config") }.getOrNull()
            ?: return@withContext null
        return@withContext parseConfigJson(json)
    }

    suspend fun fetchPublishedServers(baseUrl: String): List<OvpnProfile> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext emptyList()
        val json = runCatching { httpGet("${baseUrl.trimEnd('/')}/api/public/servers") }.getOrNull()
            ?: return@withContext emptyList()
        return@withContext parseServersJson(json)
    }

    /**
     * Opens a persistent SSE stream to `/api/public/stream` and invokes callbacks instantly
     * whenever the Admin Panel updates config or published servers. Reconnects automatically.
     */
    suspend fun observeLiveUpdates(
        baseUrl: String,
        onConfig: (RemoteAppConfig) -> Unit,
        onServers: (List<OvpnProfile>) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext
        val streamUrl = "${baseUrl.trimEnd('/')}/api/public/stream"
        var backoffMs = 2_000L

        while (currentCoroutineContext().isActive) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 45_000
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "GlassVPN-Android/1.2.1")
                }
                if (conn.responseCode in 200..299) {
                    backoffMs = 2_000L
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        var currentEvent = ""
                        val dataBuffer = StringBuilder()
                        while (currentCoroutineContext().isActive) {
                            val line = reader.readLine() ?: break
                            when {
                                line.startsWith(":") -> Unit // keep-alive comment
                                line.startsWith("event:") -> {
                                    currentEvent = line.removePrefix("event:").trim()
                                }
                                line.startsWith("data:") -> {
                                    if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                                    dataBuffer.append(line.removePrefix("data:").trim())
                                }
                                line.isEmpty() -> {
                                    if (dataBuffer.isNotEmpty()) {
                                        val payload = dataBuffer.toString()
                                        dataBuffer.setLength(0)
                                        when (currentEvent) {
                                            "config" -> parseConfigJson(payload)?.let(onConfig)
                                            "servers" -> onServers(parseServersJson(payload))
                                        }
                                        currentEvent = ""
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Reconnect silently with backoff
            } finally {
                runCatching { conn?.disconnect() }
            }
            if (!currentCoroutineContext().isActive) break
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
        }
    }

    private fun parseConfigJson(json: String): RemoteAppConfig? = runCatching {
        val obj = JSONObject(json)
        RemoteAppConfig(
            adsEnabled = obj.optBoolean("adsEnabled", true),
            bannerEnabled = obj.optBoolean("bannerEnabled", true),
            interstitialEnabled = obj.optBoolean("interstitialEnabled", true),
            rewardedEnabled = obj.optBoolean("rewardedEnabled", true),
            admobBannerId = obj.optString("admobBannerId").ifBlank { null },
            admobInterstitialId = obj.optString("admobInterstitialId").ifBlank { null },
            admobRewardedId = obj.optString("admobRewardedId").ifBlank { null },
            rewardBoostMinutes = obj.optInt("rewardBoostMinutes", 30).coerceIn(1, 240),
            interstitialCooldownSec = obj.optInt("interstitialCooldownSec", 60).coerceIn(0, 3600),
            privacyPolicyUrl = obj.optString("privacyPolicyUrl").ifBlank { null },
            supportEmail = obj.optString("supportEmail").ifBlank { null },
            appNotice = obj.optString("appNotice", ""),
            maintenanceMode = obj.optBoolean("maintenanceMode", false),
            maintenanceMessage = obj.optString("maintenanceMessage", ""),
            minVersionCode = obj.optInt("minVersionCode", 1).coerceAtLeast(1)
        )
    }.getOrNull()

    private fun parseServersJson(json: String): List<OvpnProfile> = runCatching {
        val root = JSONObject(json)
        val arr = root.optJSONArray("servers") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val ovpn = obj.optString("ovpnConfig", "")
                if (ovpn.isBlank()) continue
                val parsed = OvpnParser.parse(ovpn, obj.optString("name", "Server"))
                if (parsed is OvpnParseResult.Success) {
                    val countryShort = obj.optString("countryShort", "")
                    add(
                        parsed.profile.copy(
                            id = "adm-${obj.optString("id", i.toString())}",
                            name = obj.optString("name", parsed.profile.name),
                            flagEmoji = VpnGateParser.countryCodeToFlag(countryShort),
                            source = if (obj.optString("source") == "VPNGATE") ProfileSource.VPNGATE else ProfileSource.CUSTOM,
                            countryShort = countryShort,
                            countryLong = obj.optString("countryLong", ""),
                            ipAddress = obj.optString("ipAddress", ""),
                            speedBps = obj.optLong("speedBps", 0L),
                            latencyMs = obj.optInt("pingMs", parsed.profile.latencyMs).coerceAtLeast(1)
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "GlassVPN-Android/1.2.1")
        }
        return try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
