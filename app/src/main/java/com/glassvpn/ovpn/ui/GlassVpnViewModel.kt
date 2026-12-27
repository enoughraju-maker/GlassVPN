package com.glassvpn.ovpn.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glassvpn.ovpn.BuildConfig
import com.glassvpn.ovpn.ads.AdMobManager
import com.glassvpn.ovpn.data.DnsOption
import com.glassvpn.ovpn.data.LogEntry
import com.glassvpn.ovpn.data.OvpnParseResult
import com.glassvpn.ovpn.data.OvpnParser
import com.glassvpn.ovpn.data.OvpnProfile
import com.glassvpn.ovpn.data.OvpnProfileStore
import com.glassvpn.ovpn.data.ProfileSource
import com.glassvpn.ovpn.data.RemoteConfigClient
import com.glassvpn.ovpn.data.ServerFilter
import com.glassvpn.ovpn.data.VpnGateRepository
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.vpn.EmbeddedVpnEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class GlassVpnUiState(
    val showSplash: Boolean = true,
    val isLightGlass: Boolean = false,
    val vpnStatus: VpnStatus = VpnStatus.DISCONNECTED,
    val connectionDetail: String = "Tap to connect securely",
    val customProfiles: List<OvpnProfile> = emptyList(),
    val vpnGateServers: List<OvpnProfile> = emptyList(),
    val isFetchingVpnGate: Boolean = false,
    val vpnGateSourceLabel: String = "Global",
    val vpnGateError: String? = null,
    val vpnGateLastSyncMs: Long = 0L,
    val searchQuery: String = "",
    val activeFilter: ServerFilter = ServerFilter.ALL,
    val selectedCountry: String? = null,
    val selectedProfileId: String? = null,
    val elapsedSeconds: Long = 0L,
    val downloadMbps: Float = 0f,
    val uploadMbps: Float = 0f,
    val totalDownloadMb: Float = 0f,
    val totalUploadMb: Float = 0f,
    val throughputHistory: List<Float> = List(28) { 0f },
    val logs: List<LogEntry> = emptyList(),
    val selectedDns: DnsOption = DnsOption.ALL.first(),
    val autoReconnect: Boolean = true,
    val blockIpv6: Boolean = false,
    val bonusBoostSecondsRemaining: Long = 0L,
    val rewardedAdsWatched: Int = 0,
    val remoteAdsEnabled: Boolean = true,
    val remoteBannerEnabled: Boolean = true,
    val remoteInterstitialEnabled: Boolean = true,
    val remoteRewardedEnabled: Boolean = true,
    val remoteRewardBoostMinutes: Int = 30,
    val remotePrivacyPolicyUrl: String? = null,
    val remoteSupportEmail: String = "enoughraju@gmail.com",
    val remoteAppNotice: String = "",
    val remoteMaintenanceMode: Boolean = false,
    val remoteMaintenanceMessage: String = "GlassVPN is undergoing quick maintenance. Please try again soon.",
    val remoteMinVersionCode: Int = 1,
    val statusMessage: String? = null
) {
    val allProfiles: List<OvpnProfile>
        get() = customProfiles + vpnGateServers

    val availableCountries: List<Pair<String, String>>
        get() = vpnGateServers
            .filter { it.countryShort.isNotBlank() && it.countryLong.isNotBlank() }
            .distinctBy { it.countryShort }
            .sortedBy { it.countryLong }
            .map { it.countryShort to "${it.flagEmoji} ${it.countryLong}" }

    val filteredProfiles: List<OvpnProfile>
        get() {
            val base = when (activeFilter) {
                ServerFilter.ALL -> allProfiles
                ServerFilter.FASTEST -> allProfiles.sortedByDescending { it.speedBps }
                ServerFilter.LOW_PING -> allProfiles.sortedBy { it.latencyMs }
                ServerFilter.CUSTOM -> customProfiles
            }
            val byCountry = if (selectedCountry != null) {
                base.filter { it.countryShort.equals(selectedCountry, ignoreCase = true) }
            } else {
                base
            }
            val q = searchQuery.trim().lowercase()
            return if (q.isEmpty()) {
                byCountry
            } else {
                byCountry.filter {
                    it.name.lowercase().contains(q) ||
                        it.host.lowercase().contains(q) ||
                        it.ipAddress.contains(q) ||
                        it.countryLong.lowercase().contains(q) ||
                        it.countryShort.lowercase().contains(q)
                }
            }
        }

    val selectedProfile: OvpnProfile?
        get() = allProfiles.firstOrNull { it.id == selectedProfileId } ?: allProfiles.firstOrNull()

    val isBoostActive: Boolean
        get() = bonusBoostSecondsRemaining > 0L

    val bonusRemainingFormatted: String
        get() {
            val mins = bonusBoostSecondsRemaining / 60
            val secs = bonusBoostSecondsRemaining % 60
            return "%02d:%02d".format(mins, secs)
        }
}

class GlassVpnViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("glassvpn_prefs", Application.MODE_PRIVATE)
    private val store = OvpnProfileStore(application)
    private val vpnGateRepo = VpnGateRepository(application)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _uiState = MutableStateFlow(GlassVpnUiState())
    val uiState: StateFlow<GlassVpnUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var boostTickerJob: Job? = null
    private var liveSyncJob: Job? = null
    private var lastByteTimestampMs: Long = 0L

    private val engineCallback = object : EmbeddedVpnEngine.Callback {
        override fun onStateChanged(status: VpnStatus, detail: String) {
            _uiState.update { s ->
                val wasConnected = s.vpnStatus == VpnStatus.CONNECTED
                when (status) {
                    VpnStatus.CONNECTED -> {
                        if (!wasConnected) startSessionTimer()
                        s.copy(
                            vpnStatus = status,
                            connectionDetail = detail.ifBlank { "Protected · Encrypted" }
                        )
                    }
                    VpnStatus.CONNECTING -> s.copy(
                        vpnStatus = status,
                        connectionDetail = detail.ifBlank { "Connecting…" }
                    )
                    VpnStatus.DISCONNECTED -> {
                        stopSessionTimer()
                        s.copy(
                            vpnStatus = status,
                            connectionDetail = "Tap to connect securely",
                            downloadMbps = 0f,
                            uploadMbps = 0f,
                            throughputHistory = List(28) { 0f }
                        )
                    }
                    VpnStatus.ERROR -> {
                        stopSessionTimer()
                        s.copy(
                            vpnStatus = status,
                            connectionDetail = detail.ifBlank { "Could not connect — try another location" },
                            downloadMbps = 0f,
                            uploadMbps = 0f,
                            statusMessage = detail.ifBlank { "Server unreachable. Try another location." }
                        )
                    }
                }
            }
        }

        override fun onTrafficUpdated(inBytes: Long, outBytes: Long, diffInBytes: Long, diffOutBytes: Long) {
            val now = System.currentTimeMillis()
            val dtSec = if (lastByteTimestampMs > 0L) {
                ((now - lastByteTimestampMs) / 1000f).coerceAtLeast(0.5f)
            } else {
                2f
            }
            lastByteTimestampMs = now

            val dlMbps = ((diffInBytes.coerceAtLeast(0L) * 8f) / 1_000_000f) / dtSec
            val ulMbps = ((diffOutBytes.coerceAtLeast(0L) * 8f) / 1_000_000f) / dtSec
            val totalDlMb = inBytes.coerceAtLeast(0L) / (1024f * 1024f)
            val totalUlMb = outBytes.coerceAtLeast(0L) / (1024f * 1024f)

            _uiState.update { s ->
                if (s.vpnStatus != VpnStatus.CONNECTED) return@update s
                s.copy(
                    downloadMbps = dlMbps,
                    uploadMbps = ulMbps,
                    totalDownloadMb = totalDlMb,
                    totalUploadMb = totalUlMb,
                    throughputHistory = s.throughputHistory.drop(1) + dlMbps
                )
            }
        }

        override fun onLog(tag: String, message: String) {
            addLog(tag, message)
        }
    }

    init {
        EmbeddedVpnEngine.attach(application, engineCallback)

        val customOnly = store.loadProfiles().filter { !it.isSample }
        val cachedOrSeed = vpnGateRepo.loadCached()
        val savedExpiry = prefs.getLong("boost_expiry_ms", 0L)
        val remainingSec = ((savedExpiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        val watchedCount = prefs.getInt("rewarded_watched", 0)
        val savedDnsId = prefs.getString("dns_id", DnsOption.ALL.first().id)
        val initialDns = DnsOption.ALL.firstOrNull { it.id == savedDnsId } ?: DnsOption.ALL.first()
        val savedAutoReconnect = prefs.getBoolean("auto_reconnect", true)
        val savedBlockIpv6 = prefs.getBoolean("block_ipv6", false)
        val savedLightGlass = prefs.getBoolean("light_glass", false)

        val initialServers = customOnly + cachedOrSeed?.servers.orEmpty()

        _uiState.value = GlassVpnUiState(
            isLightGlass = savedLightGlass,
            customProfiles = customOnly,
            vpnGateServers = cachedOrSeed?.servers.orEmpty(),
            vpnGateSourceLabel = cachedOrSeed?.sourceLabel ?: "Syncing…",
            vpnGateLastSyncMs = cachedOrSeed?.fetchedAtMs ?: 0L,
            selectedProfileId = initialServers.firstOrNull()?.id,
            selectedDns = initialDns,
            autoReconnect = savedAutoReconnect,
            blockIpv6 = savedBlockIpv6,
            bonusBoostSecondsRemaining = remainingSec,
            rewardedAdsWatched = watchedCount
        )

        if (remainingSec > 0L) startBoostTicker()
        addLog("INFO", "GlassVPN ${BuildConfig.VERSION_NAME} ready.")
        if (cachedOrSeed != null) {
            val countries = cachedOrSeed.servers.map { it.countryShort }.distinct().size
            addLog("OK", "Loaded ${cachedOrSeed.servers.size} servers across $countries countries.")
        }
        refreshRemoteConfig()
        refreshVpnGateServers(silent = true)
    }

    override fun onCleared() {
        stopLiveSync()
        EmbeddedVpnEngine.detach()
        super.onCleared()
    }

    fun startLiveSync() {
        if (liveSyncJob?.isActive == true) return
        val baseUrl = BuildConfig.ADMIN_API_BASE_URL
        liveSyncJob = viewModelScope.launch {
            RemoteConfigClient.observeLiveUpdates(
                baseUrl = baseUrl,
                onConfig = { cfg -> applyRemoteConfig(cfg) },
                onServers = { adminServers -> applyAdminServers(adminServers) }
            )
        }
    }

    fun stopLiveSync() {
        liveSyncJob?.cancel()
        liveSyncJob = null
    }

    fun refreshRemoteConfig() {
        val baseUrl = BuildConfig.ADMIN_API_BASE_URL
        viewModelScope.launch {
            RemoteConfigClient.fetchConfig(baseUrl)?.let { applyRemoteConfig(it) }
            applyAdminServers(RemoteConfigClient.fetchPublishedServers(baseUrl))
        }
    }

    private fun applyRemoteConfig(remoteCfg: com.glassvpn.ovpn.data.RemoteAppConfig) {
        AdMobManager.applyRemoteOverrides(
            bannerId = remoteCfg.admobBannerId,
            interstitialId = remoteCfg.admobInterstitialId,
            rewardedId = remoteCfg.admobRewardedId,
            cooldownSec = remoteCfg.interstitialCooldownSec,
            context = getApplication()
        )
        _uiState.update {
            it.copy(
                remoteAdsEnabled = remoteCfg.adsEnabled,
                remoteBannerEnabled = remoteCfg.bannerEnabled,
                remoteInterstitialEnabled = remoteCfg.interstitialEnabled,
                remoteRewardedEnabled = remoteCfg.rewardedEnabled,
                remoteRewardBoostMinutes = remoteCfg.rewardBoostMinutes,
                remotePrivacyPolicyUrl = remoteCfg.privacyPolicyUrl,
                remoteSupportEmail = remoteCfg.supportEmail ?: "enoughraju@gmail.com",
                remoteAppNotice = remoteCfg.appNotice,
                remoteMaintenanceMode = remoteCfg.maintenanceMode,
                remoteMaintenanceMessage = remoteCfg.maintenanceMessage.ifBlank {
                    "GlassVPN is undergoing quick maintenance. Please try again soon."
                },
                remoteMinVersionCode = remoteCfg.minVersionCode
            )
        }
    }

    private fun applyAdminServers(adminServers: List<OvpnProfile>) {
        val localCustom = store.loadProfiles().filter { !it.isSample }
        _uiState.update { s ->
            val merged = adminServers + localCustom.filterNot { c -> adminServers.any { it.id == c.id } }
            val keepSelected = s.selectedProfileId?.takeIf { id ->
                (merged + s.vpnGateServers).any { it.id == id }
            }
            s.copy(
                customProfiles = merged,
                selectedProfileId = keepSelected ?: merged.firstOrNull()?.id ?: s.vpnGateServers.firstOrNull()?.id
            )
        }
    }

    fun refreshVpnGateServers(silent: Boolean = false) {
        if (_uiState.value.isFetchingVpnGate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingVpnGate = true, vpnGateError = null) }
            if (!silent) addLog("INFO", "Refreshing global server list…")

            val result = vpnGateRepo.fetchLive()
            _uiState.update { s ->
                val servers = result.servers.ifEmpty { s.vpnGateServers }
                val keepSelected = s.selectedProfileId?.takeIf { id ->
                    (s.customProfiles + servers).any { it.id == id }
                }
                val countries = servers.map { it.countryShort }.filter { it.isNotBlank() }.distinct().size
                s.copy(
                    isFetchingVpnGate = false,
                    vpnGateServers = servers,
                    vpnGateSourceLabel = result.sourceLabel,
                    vpnGateLastSyncMs = if (result.fetchedAtMs > 0L) result.fetchedAtMs else s.vpnGateLastSyncMs,
                    vpnGateError = result.error,
                    selectedProfileId = keepSelected ?: servers.firstOrNull()?.id ?: s.selectedProfileId,
                    statusMessage = if (!silent && result.error == null) {
                        "Updated ${servers.size} servers across $countries countries"
                    } else if (!silent && result.error != null) {
                        result.error
                    } else {
                        s.statusMessage
                    }
                )
            }
            if (result.servers.isNotEmpty() && !result.fromCache) {
                val countries = result.servers.map { it.countryShort }.filter { it.isNotBlank() }.distinct().size
                addLog("OK", "Synced ${result.servers.size} live servers across $countries countries.")
            } else if (result.error != null) {
                addLog("WARN", result.error)
            }
        }
    }

    fun selectFastestServer() {
        val state = _uiState.value
        val candidate = state.allProfiles
            .filter { it.speedBps > 0L }
            .maxWithOrNull(compareBy<OvpnProfile> { it.score }.thenBy { it.speedBps }.thenBy { -it.latencyMs })
            ?: state.allProfiles.minByOrNull { it.latencyMs }
            ?: return
        selectProfile(candidate)
        _uiState.update {
            it.copy(statusMessage = "Best server: ${candidate.flagEmoji} ${candidate.countryLong}")
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: ServerFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun toggleCountryFilter(countryShort: String?) {
        _uiState.update {
            it.copy(selectedCountry = if (it.selectedCountry == countryShort) null else countryShort)
        }
    }

    fun dismissSplash() = _uiState.update { it.copy(showSplash = false) }

    fun toggleLightGlass() {
        val next = !_uiState.value.isLightGlass
        prefs.edit().putBoolean("light_glass", next).apply()
        _uiState.update { it.copy(isLightGlass = next) }
    }

    fun selectProfile(profile: OvpnProfile) {
        _uiState.update { it.copy(selectedProfileId = profile.id) }
        addLog("INFO", "Selected: ${profile.flagEmoji} ${profile.name}")
    }

    fun deleteProfile(profile: OvpnProfile) {
        if (profile.source != ProfileSource.CUSTOM) return
        store.deleteCustomProfile(profile.id)
        val refreshedCustom = store.loadProfiles().filter { !it.isSample }
        _uiState.update { s ->
            val fallback = (refreshedCustom + s.vpnGateServers).firstOrNull()?.id
            s.copy(
                customProfiles = refreshedCustom,
                selectedProfileId = if (s.selectedProfileId == profile.id) fallback else s.selectedProfileId
            )
        }
        addLog("WARN", "Removed imported server: ${profile.name}")
    }

    fun importOvpnConfig(rawConfig: String, profileName: String): String? {
        return when (val result = OvpnParser.parse(rawConfig, profileName)) {
            is OvpnParseResult.Failure -> {
                addLog("WARN", "Import failed: ${result.reason}")
                _uiState.update { it.copy(statusMessage = result.reason) }
                result.reason
            }
            is OvpnParseResult.Success -> {
                store.saveCustomProfile(result.profile)
                val refreshedCustom = store.loadProfiles().filter { !it.isSample }
                _uiState.update {
                    it.copy(
                        customProfiles = refreshedCustom,
                        selectedProfileId = result.profile.id,
                        statusMessage = "Added ${result.profile.name}"
                    )
                }
                addLog("OK", "Added custom server: ${result.profile.name}")
                null
            }
        }
    }

    fun toggleConnection() {
        val state = _uiState.value
        if (state.vpnStatus == VpnStatus.DISCONNECTED || state.vpnStatus == VpnStatus.ERROR) {
            connect()
        } else {
            disconnect()
        }
    }

    private fun connect() {
        val state = _uiState.value
        val profile = state.selectedProfile ?: run {
            _uiState.update { it.copy(statusMessage = "Please select a server first.") }
            return
        }
        val ctx = getApplication<Application>()

        stopSessionTimer()
        lastByteTimestampMs = 0L

        _uiState.update {
            it.copy(
                vpnStatus = VpnStatus.CONNECTING,
                connectionDetail = "Connecting to ${profile.countryLong.ifBlank { profile.name }}…",
                elapsedSeconds = 0L,
                downloadMbps = 0f,
                uploadMbps = 0f,
                totalDownloadMb = 0f,
                totalUploadMb = 0f
            )
        }
        addLog("INFO", "Connecting to ${profile.flagEmoji} ${profile.name} (${profile.protocol} ${profile.port})")

        viewModelScope.launch {
            val result = EmbeddedVpnEngine.connect(
                context = ctx,
                profile = profile,
                dnsOption = state.selectedDns,
                blockIpv6 = state.blockIpv6
            )
            result.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not start VPN tunnel."
                addLog("WARN", msg)
                _uiState.update {
                    it.copy(
                        vpnStatus = VpnStatus.ERROR,
                        connectionDetail = "Connection failed — try another location",
                        statusMessage = msg
                    )
                }
            }
        }
    }

    fun disconnect() {
        val ctx = getApplication<Application>()
        stopSessionTimer()
        EmbeddedVpnEngine.disconnect(ctx)
        _uiState.update {
            it.copy(
                vpnStatus = VpnStatus.DISCONNECTED,
                connectionDetail = "Tap to connect securely",
                elapsedSeconds = 0L,
                downloadMbps = 0f,
                uploadMbps = 0f,
                totalDownloadMb = 0f,
                totalUploadMb = 0f,
                throughputHistory = List(28) { 0f }
            )
        }
        addLog("WARN", "Disconnected.")
    }

    private fun startSessionTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _uiState.update { s ->
                    if (s.vpnStatus == VpnStatus.CONNECTED) s.copy(elapsedSeconds = s.elapsedSeconds + 1) else s
                }
            }
        }
    }

    private fun stopSessionTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun grantRewardBoost(minutes: Int = 30) {
        val addedMs = minutes * 60_000L
        val base = maxOf(System.currentTimeMillis(), prefs.getLong("boost_expiry_ms", 0L))
        val newExpiry = base + addedMs
        val newWatched = prefs.getInt("rewarded_watched", 0) + 1
        prefs.edit()
            .putLong("boost_expiry_ms", newExpiry)
            .putInt("rewarded_watched", newWatched)
            .apply()

        val remainingSec = ((newExpiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                bonusBoostSecondsRemaining = remainingSec,
                rewardedAdsWatched = newWatched,
                statusMessage = "+$minutes min Ad-Free Boost active!"
            )
        }
        addLog("OK", "Ad-Free Boost active (+$minutes min)")
        startBoostTicker()
    }

    fun logAdEvent(tag: String, message: String) {
        addLog(tag, message)
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun startBoostTicker() {
        boostTickerJob?.cancel()
        boostTickerJob = viewModelScope.launch {
            while (true) {
                val expiry = prefs.getLong("boost_expiry_ms", 0L)
                val remaining = ((expiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(bonusBoostSecondsRemaining = remaining) }
                if (remaining <= 0L) break
                delay(1000)
            }
        }
    }

    fun selectDns(option: DnsOption) {
        prefs.edit().putString("dns_id", option.id).apply()
        _uiState.update { it.copy(selectedDns = option) }
        addLog("INFO", "DNS set to ${option.label}")
    }

    fun toggleAutoReconnect() {
        val next = !_uiState.value.autoReconnect
        prefs.edit().putBoolean("auto_reconnect", next).apply()
        _uiState.update { it.copy(autoReconnect = next) }
    }

    fun toggleBlockIpv6() {
        val next = !_uiState.value.blockIpv6
        prefs.edit().putBoolean("block_ipv6", next).apply()
        _uiState.update { it.copy(blockIpv6 = next) }
    }

    fun clearLogs() = _uiState.update { it.copy(logs = emptyList()) }
    fun clearMessage() = _uiState.update { it.copy(statusMessage = null) }

    private fun addLog(tag: String, message: String) {
        val ts = LocalTime.now().format(timeFormatter)
        _uiState.update { s ->
            s.copy(logs = (s.logs + LogEntry(ts, tag, message)).takeLast(140))
        }
    }
}
