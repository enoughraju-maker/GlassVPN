package com.glassvpn.ovpn.vpn

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.glassvpn.ovpn.data.OvpnProfile
import java.io.File

/**
 * Clean bridge to the audited open-source "OpenVPN for Android" (de.blinkt.openvpn, GPLv2)
 * app. Uses FileProvider to hand off any real VPN Gate or user-imported `.ovpn` file in
 * 1 tap without storing broad storage permissions or bundling unverified binaries.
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

    /**
     * Writes the selected profile's `.ovpn` config to cache/export and opens it via
     * Android FileProvider in OpenVPN for Android (or shows a chooser if not installed).
     */
    fun exportAndOpenOvpn(context: Context, profile: OvpnProfile): Boolean {
        return runCatching {
            val exportDir = File(context.cacheDir, "export").apply { mkdirs() }
            val safeFileName = profile.name
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(48)
                .ifBlank { "glassvpn_profile" } + ".ovpn"
            val outFile = File(exportDir, safeFileName)
            outFile.writeText(profile.rawConfig)

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/x-openvpn-profile")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (isInstalled(context)) {
                    setPackage(PACKAGE_NAME)
                }
            }

            if (isInstalled(context)) {
                context.startActivity(viewIntent)
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/x-openvpn-profile"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, safeFileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Open .ovpn with OpenVPN app").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            true
        }.getOrDefault(false)
    }

    fun openPlayStoreForOpenVpn(context: Context) {
        runCatching {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$PACKAGE_NAME")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        }.onFailure {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE_NAME")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(webIntent)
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
}
