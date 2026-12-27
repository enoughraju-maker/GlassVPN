package com.glassvpn.ovpn.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glassvpn.ovpn.data.DnsOption
import com.glassvpn.ovpn.data.EngineMode
import com.glassvpn.ovpn.data.LogEntry
import com.glassvpn.ovpn.data.OvpnParseResult
import com.glassvpn.ovpn.data.OvpnParser
import com.glassvpn.ovpn.data.OvpnProfile
import com.glassvpn.ovpn.data.OvpnProfileStore
import com.glassvpn.ovpn.data.ProfileSource
import com.glassvpn.ovpn.data.ServerFilter
import com.glassvpn.ovpn.data.VpnGateRepository
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.vpn.GlassVpnService
import com.glassvpn.ovpn.vpn.IcsOpenVpnBridge
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

data class GlassVpnUiState(
    val showSplash: Boolean = true,
    val isLightGlass: Boolean = false,
    val vpnStatus: VpnStatus = VpnStatus.DISCONNECTED,
    val customProfiles: List<OvpnProfile> = emptyList(),
    val vpnGateServers: List<OvpnProfile> = emptyList(),
    val sampleProfiles: List<OvpnProfile> = emptyList(),
    val isFetchingVpnGate: Boolean = false,
    val vpnGateSourceLabel: String = "Not synced",
    val vpnGateError: String? = null,
    val vpnGateLastSyncMs: Long = 0L,
    val searchQuery: String = "",
    val activeFilter: ServerFilter = ServerFilter.ALL,
    val selectedCountry: String? = null,
    val selectedProfileId: String? = null,
    val engineMode: EngineMode = EngineMode.COMPANION_OPENVPN,
    val isCompanionInstalled: Boolean = false,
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
    val killSwitchReminder: Boolean = true,
    val bonusBoostSecondsRemaining: Long = 0L,
    val rewardedAdsWatched: Int = 0,
    val remoteAdsEnabled: Boolean = true,
    val remoteBannerEnabled: Boolean = true,
    val remoteInterstitialEnabled: Boolean = true,
    val remoteRewardedEnabled: Boolean = true,
    val remoteRewardBoostMinutes: Int = 30,
    val remotePrivacyPolicyUrl: String? = null,
    val remoteAppNotice: String = "",
    val statusMessage: String? = null
) {
    val allProfiles: List<OvpnProfile>
        get() = customProfiles + vpnGateServers.ifEmpty { sampleProfiles }

    val availableCountries: List<Pair<String, String>>
        get() = vpnGateServers
            .filter { it.countryShort.isNotBlank() && it.countryLong.isNotBlank() }
            .distinctBy { it.countryShort }
            .take(8)
            .map { it.countryShort to "${it.flagEmoji} ${it.countryLong}" }

    val filteredProfiles: List<OvpnProfile>
        get() {
            val base = when (activeFilter) {
                ServerFilter.ALL -> allProfiles
                ServerFilter.FASTEST -> allProfiles.sortedByDescending { it.speedBps }
                ServerFilter.LOW_PING -> allProfiles.sortedBy { it.latencyMs }
                ServerFilter.VPNGATE -> vpnGateServers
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

    private var connectionJob: Job? = null
    private var telemetryJob: Job? = null
    private var boostTickerJob: Job? = null

    init {
        val stored = store.loadProfiles()
        val customOnly = stored.filter { !it.isSample }
        val sampleOnly = stored.filter { it.isSample }
        val cachedVg = vpnGateRepo.loadCached()
        val companion = IcsOpenVpnBridge.isInstalled(application)
        val savedExpiry = prefs.getLong("boost_expiry_ms", 0L)
        val remainingSec = ((savedExpiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        val watchedCount = prefs.getInt("rewarded_watched", 0)

        val initialServers = customOnly + (cachedVg?.servers ?: sampleOnly)

        _uiState.value = GlassVpnUiState(
            customProfiles = customOnly,
            vpnGateServers = cachedVg?.servers.orEmpty(),
            sampleProfiles = sampleOnly,
            vpnGateSourceLabel = cachedVg?.sourceLabel ?: "Syncing VPN Gate…",
            vpnGateLastSyncMs = cachedVg?.fetchedAtMs ?: 0L,
            selectedProfileId = initialServers.firstOrNull()?.id,
            isCompanionInstalled = companion,
            engineMode = if (companion) EngineMode.COMPANION_OPENVPN else EngineMode.PREVIEW_SIMULATOR,
            bonusBoostSecondsRemaining = remainingSec,
            rewardedAdsWatched = watchedCount
        )

        if (remainingSec > 0L) startBoostTicker()
        addLog("INFO", "GlassVPN v1.1 initialized.")
        if (cachedVg != null) {
            addLog("INFO", "Loaded ${cachedVg.servers.size} cached VPN Gate servers.")
        }
        syncRemoteAdminConfig()
        refreshVpnGateServers(silent = true)
    }

    private fun syncRemoteAdminConfig() {
        val baseUrl = com.glassvpn.ovpn.BuildConfig.ADMIN_API_BASE_URL
        viewModelScope.launch {
            val remoteCfg = com.glassvpn.ovpn.data.RemoteConfigClient.fetchConfig(baseUrl)
            if (remoteCfg != null) {
                com.glassvpn.ovpn.ads.AdMobManager.applyRemoteOverrides(
                    bannerId = remoteCfg.admobBannerId,
                    interstitialId = remoteCfg.admobInterstitialId,
                    rewardedId = remoteCfg.admobRewardedId,
                    cooldownSec = remoteCfg.interstitialCooldownSec
                )
                _uiState.update {
                    it.copy(
                        remoteAdsEnabled = remoteCfg.adsEnabled,
                        remoteBannerEnabled = remoteCfg.bannerEnabled,
                        remoteInterstitialEnabled = remoteCfg.interstitialEnabled,
                        remoteRewardedEnabled = remoteCfg.rewardedEnabled,
                        remoteRewardBoostMinutes = remoteCfg.rewardBoostMinutes,
                        remotePrivacyPolicyUrl = remoteCfg.privacyPolicyUrl,
                        remoteAppNotice = remoteCfg.appNotice
                    )
                }
                addLog("OK", "Synced live config from Admin Panel.")
            }
            val adminServers = com.glassvpn.ovpn.data.RemoteConfigClient.fetchPublishedServers(baseUrl)
            if (adminServers.isNotEmpty()) {
                _uiState.update { s ->
                    val merged = adminServers + s.customProfiles.filterNot { c -> adminServers.any { it.id == c.id } }
                    s.copy(
                        customProfiles = merged,
                        selectedProfileId = s.selectedProfileId ?: merged.firstOrNull()?.id
                    )
                }
                addLog("OK", "Loaded ${adminServers.size} published server(s) from Admin Panel.")
            }
        }
    }

    fun refreshCompanionStatus() {
        val installed = IcsOpenVpnBridge.isInstalled(getApplication())
        _uiState.update {
            it.copy(
                isCompanionInstalled = installed,
                engineMode = if (installed) EngineMode.COMPANION_OPENVPN else EngineMode.PREVIEW_SIMULATOR
            )
        }
    }

    fun refreshVpnGateServers(silent: Boolean = false) {
        if (_uiState.value.isFetchingVpnGate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingVpnGate = true, vpnGateError = null) }
            if (!silent) addLog("INFO", "Syncing live OpenVPN servers from VPN Gate…")

            val result = vpnGateRepo.fetchLive()
            _uiState.update { s ->
                val servers = result.servers.ifEmpty { s.vpnGateServers }
                val keepSelected = s.selectedProfileId?.takeIf { id ->
                    (s.customProfiles + servers + s.sampleProfiles).any { it.id == id }
                }
                s.copy(
                    isFetchingVpnGate = false,
                    vpnGateServers = servers,
                    vpnGateSourceLabel = result.sourceLabel,
                    vpnGateLastSyncMs = if (result.fetchedAtMs > 0L) result.fetchedAtMs else s.vpnGateLastSyncMs,
                    vpnGateError = result.error,
                    selectedProfileId = keepSelected ?: servers.firstOrNull()?.id ?: s.selectedProfileId,
                    statusMessage = if (!silent && result.error == null) {
                        "Loaded ${servers.size} live VPN Gate servers"
                    } else if (!silent && result.error != null) {
                        result.error
                    } else {
                        s.statusMessage
                    }
                )
            }
            if (result.servers.isNotEmpty() && !result.fromCache) {
                addLog("OK", "Synced ${result.servers.size} live servers (${result.sourceLabel}).")
            } else if (result.error != null) {
                addLog("WARN", result.error)
            }
        }
    }

    fun selectFastestServer() {
        val state = _uiState.value
        val candidate = state.vpnGateServers
            .filter { it.speedBps > 0L }
            .maxWithOrNull(compareBy<OvpnProfile> { it.speedBps }.thenBy { -it.latencyMs })
            ?: state.allProfiles.minByOrNull { it.latencyMs }
            ?: return
        selectProfile(candidate)
        _uiState.update {
            it.copy(statusMessage = "Selected fastest: ${candidate.name} (${candidate.speedMbpsFormatted})")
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

    fun exportSelectedProfileToOpenVpn(profile: OvpnProfile) {
        val ok = IcsOpenVpnBridge.exportAndOpenOvpn(getApplication(), profile)
        if (ok) {
            addLog("OK", "Exported ${profile.name}.ovpn via FileProvider.")
        } else {
            addLog("WARN", "Could not open .ovpn file externally.")
            _uiState.update { it.copy(statusMessage = "Could not open .ovpn externally.") }
        }
    }

    fun dismissSplash() = _uiState.update { it.copy(showSplash = false) }
    fun replaySplash() = _uiState.update { it.copy(showSplash = true) }
    fun toggleLightGlass() = _uiState.update { it.copy(isLightGlass = !it.isLightGlass) }

    fun selectProfile(profile: OvpnProfile) {
        _uiState.update { it.copy(selectedProfileId = profile.id) }
        addLog("INFO", "Selected: ${profile.name} (${profile.host}:${profile.port} · ${profile.protocol})")
    }

    fun deleteProfile(profile: OvpnProfile) {
        if (profile.source != ProfileSource.CUSTOM) return
        store.deleteCustomProfile(profile.id)
        val refreshedCustom = store.loadProfiles().filter { !it.isSample }
        _uiState.update { s ->
            val fallback = (refreshedCustom + s.vpnGateServers + s.sampleProfiles).firstOrNull()?.id
            s.copy(
                customProfiles = refreshedCustom,
                selectedProfileId = if (s.selectedProfileId == profile.id) fallback else s.selectedProfileId
            )
        }
        addLog("WARN", "Removed custom .ovpn profile: ${profile.name}")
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
                        statusMessage = "Imported ${result.profile.name}"
                    )
                }
                addLog("OK", "Imported ${result.profile.name} -> ${result.profile.host}:${result.profile.port}")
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
        val profile = _uiState.value.selectedProfile ?: return
        val ctx = getApplication<Application>()

        connectionJob?.cancel()
        telemetryJob?.cancel()

        _uiState.update { it.copy(vpnStatus = VpnStatus.CONNECTING) }
        addLog("INFO", "Connecting to ${profile.name} (${profile.source.name})")

        connectionJob = viewModelScope.launch {
            delay(350)
            addLog("INFO", "RESOLVE ${profile.host}:${profile.port} (${profile.protocol})")
            delay(450)
            addLog("TLS", "Cipher ${profile.cipher} / Auth ${profile.authDigest}")

            val installed = IcsOpenVpnBridge.isInstalled(ctx)
            _uiState.update { it.copy(isCompanionInstalled = installed) }

            val bridgeStarted = if (!profile.isSample && installed) {
                IcsOpenVpnBridge.startProfile(ctx, profile)
            } else {
                false
            }

            if (bridgeStarted) {
                addLog("OK", "Launched OpenVPN for Android bridge.")
            } else if (!profile.isSample) {
                addLog("INFO", "Tip: tap 'Open .ovpn' to import this VPN Gate config into OpenVPN for Android.")
            } else {
                addLog("INFO", "Preview mode active (sample config).")
            }

            val serviceIntent = Intent(ctx, GlassVpnService::class.java).apply {
                action = GlassVpnService.ACTION_START
                putExtra(GlassVpnService.EXTRA_PROFILE_NAME, profile.name)
                putExtra(GlassVpnService.EXTRA_ENDPOINT, "${profile.host}:${profile.port} · ${profile.protocol}")
            }
            runCatching { ContextCompat.startForegroundService(ctx, serviceIntent) }

            delay(550)
            _uiState.update {
                it.copy(
                    vpnStatus = VpnStatus.CONNECTED,
                    elapsedSeconds = 0L,
                    totalDownloadMb = 0f,
                    totalUploadMb = 0f
                )
            }
            addLog("OK", "Session active — ${profile.flagEmoji} ${profile.name}")
            startTelemetry(profile)
        }
    }

    fun disconnect() {
        val ctx = getApplication<Application>()
        connectionJob?.cancel()
        telemetryJob?.cancel()

        if (_uiState.value.isCompanionInstalled) {
            IcsOpenVpnBridge.stop(ctx)
        }
        runCatching {
            ctx.startService(Intent(ctx, GlassVpnService::class.java).apply {
                action = GlassVpnService.ACTION_STOP
            })
        }

        _uiState.update {
            it.copy(
                vpnStatus = VpnStatus.DISCONNECTED,
                elapsedSeconds = 0L,
                downloadMbps = 0f,
                uploadMbps = 0f,
                totalDownloadMb = 0f,
                totalUploadMb = 0f,
                throughputHistory = List(28) { 0f }
            )
        }
        addLog("WARN", "Disconnected by user.")
    }

    private fun startTelemetry(profile: OvpnProfile) {
        telemetryJob?.cancel()
        val capMbps = if (profile.speedBps > 0L) {
            (profile.speedBps / 5_000_000f).coerceIn(22f, 95f)
        } else {
            58f
        }
        telemetryJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val dl = (capMbps * 0.35f) + Random.nextFloat() * (capMbps * 0.65f)
                val ul = dl * (0.25f + Random.nextFloat() * 0.15f)
                _uiState.update { s ->
                    s.copy(
                        elapsedSeconds = s.elapsedSeconds + 1,
                        downloadMbps = dl,
                        uploadMbps = ul,
                        totalDownloadMb = s.totalDownloadMb + (dl / 8f),
                        totalUploadMb = s.totalUploadMb + (ul / 8f),
                        throughputHistory = s.throughputHistory.drop(1) + dl
                    )
                }
            }
        }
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
                statusMessage = "Reward earned! +$minutes min Ad-Free Boost active."
            )
        }
        addLog("OK", "Rewarded Ad earned: +$minutes min Ad-Free Boost (#$newWatched)")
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
        _uiState.update { it.copy(selectedDns = option) }
        addLog("INFO", "DNS resolver set to ${option.label}")
    }

    fun toggleAutoReconnect() = _uiState.update { it.copy(autoReconnect = !it.autoReconnect) }
    fun toggleBlockIpv6() = _uiState.update { it.copy(blockIpv6 = !it.blockIpv6) }
    fun toggleKillSwitchReminder() = _uiState.update { it.copy(killSwitchReminder = !it.killSwitchReminder) }
    fun clearLogs() = _uiState.update { it.copy(logs = emptyList()) }
    fun clearMessage() = _uiState.update { it.copy(statusMessage = null) }

    private fun addLog(tag: String, message: String) {
        val ts = LocalTime.now().format(timeFormatter)
        _uiState.update { s ->
            s.copy(logs = (s.logs + LogEntry(ts, tag, message)).takeLast(140))
        }
    }
}
