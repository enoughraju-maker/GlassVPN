package com.glassvpn.ovpn.data

import kotlinx.coroutines.Dispatchers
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
    val appNotice: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = ""
)

/**
 * Fetches live settings (AdMob IDs, toggles, Privacy Policy URL, notices) and
 * admin-published `.ovpn` servers from the GlassVPN Admin Panel Cloud Run API.
 */
object RemoteConfigClient {

    suspend fun fetchConfig(baseUrl: String): RemoteAppConfig? = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext null
        val json = runCatching { httpGet("${baseUrl.trimEnd('/')}/api/public/config") }.getOrNull()
            ?: return@withContext null
        return@withContext runCatching {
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
                appNotice = obj.optString("appNotice", ""),
                maintenanceMode = obj.optBoolean("maintenanceMode", false),
                maintenanceMessage = obj.optString("maintenanceMessage", "")
            )
        }.getOrNull()
    }

    suspend fun fetchPublishedServers(baseUrl: String): List<OvpnProfile> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext emptyList()
        val json = runCatching { httpGet("${baseUrl.trimEnd('/')}/api/public/servers") }.getOrNull()
            ?: return@withContext emptyList()
        return@withContext runCatching {
            val root = JSONObject(json)
            val arr = root.optJSONArray("servers") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val ovpn = obj.optString("ovpnConfig", "")
                    if (ovpn.isBlank()) continue
                    val parsed = OvpnParser.parse(ovpn, obj.optString("name", "Admin Server"))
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
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "GlassVPN-Android/1.1")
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
