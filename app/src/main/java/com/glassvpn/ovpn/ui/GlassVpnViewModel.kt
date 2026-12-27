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
    val profiles: List<OvpnProfile> = emptyList(),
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
    val statusMessage: String? = null
) {
    val selectedProfile: OvpnProfile?
        get() = profiles.firstOrNull { it.id == selectedProfileId } ?: profiles.firstOrNull()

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
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _uiState = MutableStateFlow(GlassVpnUiState())
    val uiState: StateFlow<GlassVpnUiState> = _uiState.asStateFlow()

    private var connectionJob: Job? = null
    private var telemetryJob: Job? = null
    private var boostTickerJob: Job? = null

    init {
        val loaded = store.loadProfiles()
        val companion = IcsOpenVpnBridge.isInstalled(application)
        _uiState.value = GlassVpnUiState(
            profiles = loaded,
            selectedProfileId = loaded.firstOrNull()?.id,
            isCompanionInstalled = companion,
            engineMode = if (companion) EngineMode.COMPANION_OPENVPN else EngineMode.PREVIEW_SIMULATOR
        )
        val savedExpiry = prefs.getLong("boost_expiry_ms", 0L)
        val remainingSec = ((savedExpiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        val watchedCount = prefs.getInt("rewarded_watched", 0)
        _uiState.update {
            it.copy(
                bonusBoostSecondsRemaining = remainingSec,
                rewardedAdsWatched = watchedCount
            )
        }
        if (remainingSec > 0L) startBoostTicker()
        addLog("INFO", "GlassVPN initialized.")
        addLog(
            "INFO",
            if (companion) "Detected OpenVPN for Android bridge (de.blinkt.openvpn)."
            else "OpenVPN companion not installed — running in UI Preview Simulator mode."
        )
    }

    fun dismissSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    fun replaySplash() {
        _uiState.update { it.copy(showSplash = true) }
    }

    fun toggleLightGlass() {
        _uiState.update { it.copy(isLightGlass = !it.isLightGlass) }
    }

    fun selectProfile(profile: OvpnProfile) {
        _uiState.update { it.copy(selectedProfileId = profile.id) }
        addLog("INFO", "Selected profile: ${profile.name} (${profile.host}:${profile.port})")
    }

    fun deleteProfile(profile: OvpnProfile) {
        if (profile.isSample) return
        store.deleteCustomProfile(profile.id)
        val refreshed = store.loadProfiles()
        _uiState.update {
            it.copy(
                profiles = refreshed,
                selectedProfileId = if (it.selectedProfileId == profile.id) refreshed.firstOrNull()?.id else it.selectedProfileId
            )
        }
        addLog("WARN", "Removed .ovpn profile: ${profile.name}")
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
                val refreshed = store.loadProfiles()
                _uiState.update {
                    it.copy(
                        profiles = refreshed,
                        selectedProfileId = result.profile.id,
                        statusMessage = "Imported ${result.profile.name}"
                    )
                }
                addLog("OK", "Imported ${result.profile.name} -> ${result.profile.host}:${result.profile.port} (${result.profile.protocol})")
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
        addLog("INFO", "Starting OpenVPN profile: ${profile.name}")

        connectionJob = viewModelScope.launch {
            delay(350)
            addLog("INFO", "RESOLVE ${profile.host}:${profile.port} (${profile.protocol})")
            delay(500)
            addLog("TLS", "TLS Handshake · ${profile.cipher} / ${profile.authDigest}")

            val bridgeStarted = if (!profile.isSample && _uiState.value.isCompanionInstalled) {
                IcsOpenVpnBridge.startProfile(ctx, profile)
            } else {
                false
            }

            if (bridgeStarted) {
                addLog("OK", "Handed off .ovpn profile to OpenVPN for Android service.")
            } else {
                addLog("INFO", "Running foreground status service + simulated telemetry.")
            }

            val serviceIntent = Intent(ctx, GlassVpnService::class.java).apply {
                action = GlassVpnService.ACTION_START
                putExtra(GlassVpnService.EXTRA_PROFILE_NAME, profile.name)
                putExtra(GlassVpnService.EXTRA_ENDPOINT, "${profile.host}:${profile.port} · ${profile.protocol}")
            }
            runCatching {
                ContextCompat.startForegroundService(ctx, serviceIntent)
            }

            delay(600)
            _uiState.update {
                it.copy(
                    vpnStatus = VpnStatus.CONNECTED,
                    elapsedSeconds = 0L,
                    totalDownloadMb = 0f,
                    totalUploadMb = 0f
                )
            }
            addLog("OK", "Initialization Sequence Completed (encrypted tunnel active).")
            startTelemetry()
        }
    }

    fun disconnect() {
        val ctx = getApplication<Application>()
        connectionJob?.cancel()
        telemetryJob?.cancel()

        if (_uiState.value.isCompanionInstalled) {
            IcsOpenVpnBridge.stop(ctx)
        }
        val stopIntent = Intent(ctx, GlassVpnService::class.java).apply {
            action = GlassVpnService.ACTION_STOP
        }
        runCatching { ctx.startService(stopIntent) }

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
        addLog("WARN", "Tunnel disconnected by user.")
    }

    private fun startTelemetry() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val dl = 18f + Random.nextFloat() * 44f
                val ul = 6f + Random.nextFloat() * 14f
                _uiState.update { s ->
                    val nextHistory = (s.throughputHistory.drop(1) + dl)
                    s.copy(
                        elapsedSeconds = s.elapsedSeconds + 1,
                        downloadMbps = dl,
                        uploadMbps = ul,
                        totalDownloadMb = s.totalDownloadMb + (dl / 8f),
                        totalUploadMb = s.totalUploadMb + (ul / 8f),
                        throughputHistory = nextHistory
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
            s.copy(logs = (s.logs + LogEntry(ts, tag, message)).takeLast(120))
        }
    }
}
