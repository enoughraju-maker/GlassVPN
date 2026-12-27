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
 * Fetches live servers from both the official VPN Gate feed and its public HTTPS mirror,
 * merges them for maximum country diversity, caches locally, and falls back to the bundled
 * multi-country seed snapshot so servers are ready instantly even on first launch.
 */
class VpnGateRepository(private val context: Context) {

    companion object {
        const val PRIMARY_API_URL = "https://www.vpngate.net/api/iphone/"
        const val FALLBACK_MIRROR_URL =
            "https://raw.githubusercontent.com/GeorgeXie2333/vpngate-list-mirror/main/data/vpngate.csv"
        private const val CACHE_FILE = "vpngate_cache.csv"
        private const val SEED_ASSET = "vpngate_seed.csv"
        private const val PREF_LAST_SYNC = "vpngate_last_sync_ms"
        private const val PREF_SOURCE_LABEL = "vpngate_source_label"
    }

    private val prefs = context.getSharedPreferences("glassvpn_prefs", Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, CACHE_FILE)

    fun loadCached(): VpnGateFetchResult? {
        if (cacheFile.exists()) {
            val csv = runCatching { cacheFile.readText() }.getOrNull()
            if (!csv.isNullOrBlank()) {
                val servers = VpnGateParser.parseCsv(csv)
                if (servers.isNotEmpty()) {
                    return VpnGateFetchResult(
                        servers = servers,
                        sourceLabel = prefs.getString(PREF_SOURCE_LABEL, "Global Servers") ?: "Global Servers",
                        fetchedAtMs = prefs.getLong(PREF_LAST_SYNC, cacheFile.lastModified()),
                        fromCache = true
                    )
                }
            }
        }
        return loadBundledSeed()
    }

    private fun loadBundledSeed(): VpnGateFetchResult? {
        val csv = runCatching {
            context.assets.open(SEED_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return null
        val servers = VpnGateParser.parseCsv(csv)
        if (servers.isEmpty()) return null
        return VpnGateFetchResult(
            servers = servers,
            sourceLabel = "Preloaded",
            fetchedAtMs = 0L,
            fromCache = true
        )
    }

    suspend fun fetchLive(): VpnGateFetchResult = withContext(Dispatchers.IO) {
        val attempts = listOf(
            PRIMARY_API_URL to "Live",
            FALLBACK_MIRROR_URL to "Mirror"
        )

        val payloads = mutableListOf<String>()
        var gotPrimary = false
        var lastError: String? = null

        for ((url, label) in attempts) {
            try {
                val csv = httpGet(url)
                if (csv.isNotBlank() && csv.contains(",")) {
                    payloads.add(csv)
                    if (label == "Live") gotPrimary = true
                }
            } catch (ex: Exception) {
                lastError = ex.localizedMessage ?: "Network error contacting $label"
            }
        }

        if (payloads.isNotEmpty()) {
            val merged = if (payloads.size > 1) VpnGateParser.mergeRawCsvs(payloads) else payloads.first()
            val servers = VpnGateParser.parseCsv(merged)
            if (servers.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val label = when {
                    gotPrimary && payloads.size > 1 -> "Live · Global"
                    gotPrimary -> "Live"
                    else -> "Cloud Sync"
                }
                cacheFile.writeText(merged)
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
        }

        val cached = loadCached()
        if (cached != null) {
            return@withContext cached.copy(
                error = "Could not refresh servers right now. Showing saved locations."
            )
        }
        return@withContext VpnGateFetchResult(
            servers = emptyList(),
            sourceLabel = "Offline",
            fetchedAtMs = 0L,
            fromCache = true,
            error = lastError ?: "Unable to reach server list."
        )
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 16_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "GlassVPN-Android/1.2")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
