package com.glassvpn.ovpn.vpn

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.glassvpn.ovpn.MainActivity
import com.glassvpn.ovpn.data.DnsOption
import com.glassvpn.ovpn.data.OvpnProfile
import com.glassvpn.ovpn.data.ProfileSource
import com.glassvpn.ovpn.data.VpnStatus as AppVpnStatus
import de.blinkt.openvpn.core.ConfigParser
import de.blinkt.openvpn.core.ConnectionStatus
import de.blinkt.openvpn.core.OpenVPNService
import de.blinkt.openvpn.core.ProfileManager
import de.blinkt.openvpn.core.VPNLaunchHelper
import de.blinkt.openvpn.core.VpnStatus
import java.io.StringReader

/**
 * Self-contained wrapper around the embedded native VPN tunnel engine (`vpnLib`, GPLv3).
 * Connects directly inside GlassVPN — no external companion app is needed.
 */
object EmbeddedVpnEngine {

    interface Callback {
        fun onStateChanged(status: AppVpnStatus, detail: String)
        fun onTrafficUpdated(inBytes: Long, outBytes: Long, diffInBytes: Long, diffOutBytes: Long)
        fun onLog(tag: String, message: String)
    }

    private var activeCallback: Callback? = null
    private var appContext: Context? = null
    private var registered = false

    private val stateListener = object : VpnStatus.StateListener {
        override fun updateState(
            state: String?,
            logmessage: String?,
            localizedResId: Int,
            level: ConnectionStatus?,
            intent: Intent?
        ) {
            val cb = activeCallback ?: return
            val mapped = when (level) {
                ConnectionStatus.LEVEL_CONNECTED -> AppVpnStatus.CONNECTED
                ConnectionStatus.LEVEL_CONNECTING_SERVER_REPLIED,
                ConnectionStatus.LEVEL_CONNECTING_NO_SERVER_REPLY_YET,
                ConnectionStatus.LEVEL_START,
                ConnectionStatus.LEVEL_WAITING_FOR_USER_INPUT -> AppVpnStatus.CONNECTING
                ConnectionStatus.LEVEL_AUTH_FAILED -> AppVpnStatus.ERROR
                ConnectionStatus.LEVEL_NONETWORK -> AppVpnStatus.ERROR
                ConnectionStatus.LEVEL_VPNPAUSED -> AppVpnStatus.CONNECTING
                ConnectionStatus.LEVEL_NOTCONNECTED,
                ConnectionStatus.UNKNOWN_LEVEL,
                null -> AppVpnStatus.DISCONNECTED
            }
            val friendly = when (state?.uppercase()) {
                "CONNECTED" -> "Protected · Encrypted"
                "CONNECTING", "TCP_CONNECT" -> "Connecting to server…"
                "RESOLVE" -> "Finding route…"
                "WAIT" -> "Waiting for server…"
                "AUTH" -> "Verifying session…"
                "GET_CONFIG" -> "Receiving network config…"
                "ASSIGN_IP" -> "Securing IP address…"
                "RECONNECTING" -> "Reconnecting…"
                "EXITING", "NOPROCESS" -> "Disconnected"
                "AUTH_FAILED" -> "Server rejected session"
                "NONETWORK" -> "No internet connection"
                else -> logmessage?.take(60).orEmpty()
            }
            cb.onStateChanged(mapped, friendly)
        }

        override fun setConnectedVPN(uuid: String?) {
            // Tracked via updateState callback
        }
    }

    private val byteCountListener = VpnStatus.ByteCountListener { inBytes, outBytes, diffIn, diffOut ->
        activeCallback?.onTrafficUpdated(inBytes, outBytes, diffIn, diffOut)
    }

    private val logListener = VpnStatus.LogListener { logItem ->
        val ctx = appContext ?: return@LogListener
        val cb = activeCallback ?: return@LogListener
        val msg = runCatching { logItem.getString(ctx) }.getOrNull().orEmpty().trim()
        if (msg.isEmpty()) return@LogListener
        val cleanMsg = msg
            .replace("OpenVPN", "Engine", ignoreCase = true)
            .replace(".ovpn", "config", ignoreCase = true)
        val tag = when (logItem.logLevel) {
            VpnStatus.LogLevel.ERROR -> "WARN"
            VpnStatus.LogLevel.WARNING -> "WARN"
            else -> if (cleanMsg.contains("TLS", ignoreCase = true) || cleanMsg.contains("VERIFY", ignoreCase = true)) {
                "TLS"
            } else {
                "INFO"
            }
        }
        cb.onLog(tag, cleanMsg.take(180))
    }

    fun attach(context: Context, callback: Callback) {
        appContext = context.applicationContext
        activeCallback = callback
        OpenVPNService.setNotificationActivityClass(MainActivity::class.java)
        OpenVPNService.mDisplaySpeed = true
        if (!registered) {
            VpnStatus.addStateListener(stateListener)
            VpnStatus.addByteCountListener(byteCountListener)
            VpnStatus.addLogListener(logListener)
            registered = true
        }
    }

    fun detach() {
        activeCallback = null
    }

    /**
     * Parses the selected profile configuration, applies compatibility settings for VPN Gate
     * servers + DNS/IPv6 preferences, and starts the embedded native VPN tunnel.
     */
    fun connect(
        context: Context,
        profile: OvpnProfile,
        dnsOption: DnsOption,
        blockIpv6: Boolean
    ): Result<Unit> = runCatching {
        val ctx = context.applicationContext
        OpenVPNService.setNotificationActivityClass(MainActivity::class.java)

        val normalizedConfig = normalizeConfig(profile)
        val parser = ConfigParser()
        parser.parseConfig(StringReader(normalizedConfig))
        val vpnProfile = parser.convertProfile()
            ?: error("Selected server config could not be loaded.")

        vpnProfile.mName = profile.name
        vpnProfile.mAllowLocalLAN = true
        vpnProfile.mUsePull = true
        vpnProfile.mUseDefaultRoute = true
        vpnProfile.mUseDefaultRoutev6 = blockIpv6
        vpnProfile.mNobind = true

        // Compatibility for public VPN Gate relays running AES-128-CBC / older SoftEther TLS
        if (profile.source == ProfileSource.VPNGATE) {
            vpnProfile.mCompatMode = 20400
            vpnProfile.mCheckRemoteCN = false
            vpnProfile.mExpectTLSCert = false
            if (vpnProfile.mDataCiphers.isNullOrBlank()) {
                vpnProfile.mDataCiphers = "AES-128-CBC:AES-256-GCM:AES-128-GCM:CHACHA20-POLY1305"
            } else if (!vpnProfile.mDataCiphers.contains("AES-128-CBC", ignoreCase = true)) {
                vpnProfile.mDataCiphers = "${vpnProfile.mDataCiphers}:AES-128-CBC"
            }
            if (vpnProfile.mCipher.isNullOrBlank()) {
                vpnProfile.mCipher = "AES-128-CBC"
            }
            if (vpnProfile.mUsername.isNullOrBlank()) {
                vpnProfile.mUsername = "vpn"
                vpnProfile.mPassword = "vpn"
            }
        }

        // Apply custom DNS resolver if chosen in Settings
        val dnsAddress = dnsOption.address
        if (!dnsAddress.isNullOrBlank()) {
            vpnProfile.mOverrideDNS = true
            vpnProfile.mDNS1 = dnsAddress
            vpnProfile.mDNS2 = when (dnsAddress) {
                "1.1.1.1" -> "1.0.0.1"
                "9.9.9.9" -> "149.112.112.112"
                else -> "1.1.1.1"
            }
        } else {
            vpnProfile.mOverrideDNS = false
        }

        val checkError = vpnProfile.checkProfile(ctx)
        if (checkError != de.blinkt.openvpn.R.string.no_error_found) {
            error("Server profile check failed (${ctx.getString(checkError)})")
        }

        ProfileManager.setTemporaryProfile(ctx, vpnProfile)
        VPNLaunchHelper.startOpenVpn(vpnProfile, ctx, "GlassVPN Connect", true)
    }

    fun disconnect(context: Context) {
        val ctx = context.applicationContext
        runCatching {
            val stopIntent = Intent(ctx, OpenVPNService::class.java).apply {
                action = OpenVPNService.DISCONNECT_VPN
            }
            ctx.startService(stopIntent)
        }
    }

    fun openSystemVpnSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun normalizeConfig(profile: OvpnProfile): String {
        val raw = profile.rawConfig.replace("\r\n", "\n")
        return buildString {
            appendLine(raw)
            if (profile.source == ProfileSource.VPNGATE) {
                if (!raw.contains("data-ciphers-fallback", ignoreCase = true)) {
                    appendLine("data-ciphers-fallback AES-128-CBC")
                }
                if (!raw.contains("connect-retry", ignoreCase = true)) {
                    appendLine("connect-retry 2 8")
                }
                if (!raw.contains("connect-timeout", ignoreCase = true)) {
                    appendLine("connect-timeout 15")
                }
                if (!raw.contains("resolv-retry", ignoreCase = true)) {
                    appendLine("resolv-retry 10")
                }
            }
        }
    }
}
