package com.glassvpn.ovpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import com.glassvpn.ovpn.MainActivity
import com.glassvpn.ovpn.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Foreground Android VpnService that manages the persistent encrypted-tunnel
 * notification and Disconnect action. Actual packet tunneling uses OpenVPN via
 * [IcsOpenVpnBridge] (or a directly embedded OpenVPN3 / ics-openvpn module).
 */
class GlassVpnService : VpnService() {

    companion object {
        const val CHANNEL_ID = "glassvpn_status"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.glassvpn.ovpn.ACTION_START"
        const val ACTION_STOP = "com.glassvpn.ovpn.ACTION_STOP"
        const val EXTRA_PROFILE_NAME = "profile_name"
        const val EXTRA_ENDPOINT = "endpoint"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _isRunning.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME) ?: "OpenVPN Profile"
                val endpoint = intent.getStringExtra(EXTRA_ENDPOINT) ?: "Encrypted tunnel"
                ensureChannel()
                startForeground(NOTIFICATION_ID, buildNotification(profileName, endpoint))
                _isRunning.value = true
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        _isRunning.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        _isRunning.value = false
        super.onDestroy()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.vpn_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.vpn_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(profileName: String, endpoint: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GlassVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("GlassVPN · $profileName")
            .setContentText(endpoint)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openIntent)
            .addAction(0, "Disconnect", stopIntent)
            .build()
    }
}
