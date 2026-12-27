package com.glassvpn.ovpn.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class VpnGateFetchResult(
    val servers: List<OvpnProfile>,
    val sourceLabel: String,
    val fetchedAtMs: Long,
    val fromCache: Boolean,
    val error: String? = null
)

/**
 * Fetches live free OpenVPN configs from the official VPN Gate Academic Project API
 * (University of Tsukuba), with automatic fallback to an hourly public HTTPS mirror
 * and local offline caching inside app-private storage.
 */
class VpnGateRepository(private val context: Context) {

    companion object {
        const val PRIMARY_API_URL = "https://www.vpngate.net/api/iphone/"
        const val FALLBACK_MIRROR_URL =
            "https://raw.githubusercontent.com/GeorgeXie2333/vpngate-list-mirror/main/data/vpngate.csv"
        private const val CACHE_FILE = "vpngate_cache.csv"
        private const val PREF_LAST_SYNC = "vpngate_last_sync_ms"
        private const val PREF_SOURCE_LABEL = "vpngate_source_label"
    }

    private val prefs = context.getSharedPreferences("glassvpn_prefs", Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, CACHE_FILE)

    fun loadCached(): VpnGateFetchResult? {
        if (!cacheFile.exists()) return null
        val csv = runCatching { cacheFile.readText() }.getOrNull() ?: return null
        val servers = VpnGateParser.parseCsv(csv)
        if (servers.isEmpty()) return null
        return VpnGateFetchResult(
            servers = servers,
            sourceLabel = prefs.getString(PREF_SOURCE_LABEL, "Cached VPN Gate") ?: "Cached VPN Gate",
            fetchedAtMs = prefs.getLong(PREF_LAST_SYNC, cacheFile.lastModified()),
            fromCache = true
        )
    }

    suspend fun fetchLive(): VpnGateFetchResult = withContext(Dispatchers.IO) {
        val attempts = listOf(
            PRIMARY_API_URL to "VPN Gate Live",
            FALLBACK_MIRROR_URL to "VPN Gate Mirror"
        )

        var lastError: String? = null
        for ((url, label) in attempts) {
            try {
                val csv = httpGet(url)
                val servers = VpnGateParser.parseCsv(csv)
                if (servers.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    cacheFile.writeText(csv)
                    prefs.edit()
                        .putLong(PREF_LAST_SYNC, now)
                        .putString(PREF_SOURCE_LABEL, label)
                        .apply()
                    return@withContext VpnGateFetchResult(
                        servers = servers,
                        sourceLabel = label,
                        fetchedAtMs = now,
                        fromCache = false
                    )
                }
                lastError = "No valid OpenVPN servers returned from $label."
            } catch (ex: Exception) {
                lastError = ex.localizedMessage ?: "Network error contacting $label"
            }
        }

        val cached = loadCached()
        if (cached != null) {
            return@withContext cached.copy(
                error = "Could not refresh live list (${lastError ?: "offline"}). Showing cached servers."
            )
        }
        return@withContext VpnGateFetchResult(
            servers = emptyList(),
            sourceLabel = "Offline",
            fetchedAtMs = 0L,
            fromCache = true,
            error = lastError ?: "Unable to reach VPN Gate."
        )
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "GlassVPN-Android/1.1")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from server")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
