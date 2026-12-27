package com.glassvpn.ovpn.vpn

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.glassvpn.ovpn.data.OvpnProfile
import java.io.File

/**
 * Clean bridge to the open-source "OpenVPN for Android" (de.blinkt.openvpn, GPLv2)
 * app when installed on the device. Keeps GlassVPN free of closed-source third-party
 * VPN binaries while allowing genuine .ovpn tunnel execution out of the box.
 */
object IcsOpenVpnBridge {
    const val PACKAGE_NAME = "de.blinkt.openvpn"
    private const val ACTION_CONNECT = "de.blinkt.openvpn.api.ConnectVPN"
    private const val ACTION_DISCONNECT = "de.blinkt.openvpn.api.DisconnectVPN"
    private const val EXTRA_PROFILE_NAME = "de.blinkt.openvpn.api.profileName"

    fun isInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(PACKAGE_NAME, PackageManager.GET_ACTIVITIES)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun startProfile(context: Context, profile: OvpnProfile): Boolean {
        if (!isInstalled(context)) return false
        return runCatching {
            val intent = Intent(ACTION_CONNECT).apply {
                setPackage(PACKAGE_NAME)
                putExtra(EXTRA_PROFILE_NAME, profile.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startService(intent)
            true
        }.getOrDefault(false)
    }

    fun stop(context: Context): Boolean {
        if (!isInstalled(context)) return false
        return runCatching {
            val intent = Intent(ACTION_DISCONNECT).apply {
                setPackage(PACKAGE_NAME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startService(intent)
            true
        }.getOrDefault(false)
    }

    fun createOpenConfigIntent(ovpnFile: File): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setPackage(PACKAGE_NAME)
            type = "application/x-openvpn-profile"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
