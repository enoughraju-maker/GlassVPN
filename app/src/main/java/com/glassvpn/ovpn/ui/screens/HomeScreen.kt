package com.glassvpn.ovpn.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.ui.GlassVpnUiState
import com.glassvpn.ovpn.ui.components.GlassAdMobBannerSlot
import com.glassvpn.ovpn.ui.components.GlassPill
import com.glassvpn.ovpn.ui.components.GlassSurface
import com.glassvpn.ovpn.ui.components.PowerOrbButton
import com.glassvpn.ovpn.ui.components.RewardedBoostCard
import com.glassvpn.ovpn.ui.components.SpeedSparkline
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette

@Composable
fun HomeScreen(
    state: GlassVpnUiState,
    onToggleConnection: () -> Unit,
    onOpenServers: () -> Unit,
    onImportOvpn: () -> Unit,
    onWatchRewardAd: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val profile = state.selectedProfile
    val statusColor by animateColorAsState(
        targetValue = when (state.vpnStatus) {
            VpnStatus.CONNECTED -> palette.statusConnected
            VpnStatus.CONNECTING -> palette.statusConnecting
            VpnStatus.ERROR -> androidx.compose.ui.graphics.Color(0xFFEF4444)
            VpnStatus.DISCONNECTED -> palette.statusIdle
        },
        animationSpec = tween(500),
        label = "statusDotColor"
    )

    val statusText = when (state.vpnStatus) {
        VpnStatus.DISCONNECTED -> "Not Protected · Ready"
        VpnStatus.CONNECTING -> "Connecting · Handshake"
        VpnStatus.CONNECTED -> "Protected · Encrypted"
        VpnStatus.ERROR -> "Connection Failed"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "OpenVPN Client",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "GlassVPN",
                        color = palette.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    GlassPill {
                        Text(
                            text = ".ovpn",
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            GlassPill(
                modifier = Modifier.clickable(onClick = onImportOvpn)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Import .ovpn",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = ".ovpn",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Status badge + session timer
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassPill {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    AnimatedContent(
                        targetState = statusText,
                        transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith fadeOut() },
                        label = "statusTextAnim"
                    ) { text ->
                        Text(
                            text = text,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = formatElapsed(state.elapsedSeconds),
                color = palette.textPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )

            Text(
                text = when (state.vpnStatus) {
                    VpnStatus.CONNECTED -> "${profile?.protocol ?: "UDP"} ${profile?.port ?: 1194} · ${profile?.cipher ?: "AES-256-GCM"}"
                    VpnStatus.CONNECTING -> "Negotiating TLS with ${profile?.host ?: "server"}"
                    else -> "Tap the orb to start OpenVPN tunnel"
                },
                color = palette.textMuted,
                fontSize = 12.sp
            )
        }

        // Hero Liquid Glass Connect Orb
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            PowerOrbButton(
                status = state.vpnStatus,
                onClick = onToggleConnection
            )
        }

        // Selected .ovpn Server Card with specular sheen
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenServers),
            cornerRadius = 26.dp,
            withSheen = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassPill(modifier = Modifier.size(44.dp)) {
                        Text(
                            text = profile?.flagEmoji ?: "🌐",
                            fontSize = 22.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = profile?.name ?: "Select .ovpn profile",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile?.let { "${it.host} · ${it.protocol} ${it.port}" } ?: "No profile imported",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassPill {
                        Text(
                            text = "${profile?.latencyMs ?: 0} ms",
                            color = palette.statusConnected,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = palette.textMuted
                    )
                }
            }
        }

        // Rewarded Ad Boost Card
        RewardedBoostCard(
            bonusRemainingFormatted = state.bonusRemainingFormatted,
            isBoostActive = state.isBoostActive,
            onWatchRewardAd = onWatchRewardAd
        )

        // Speed Telemetry Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassSurface(modifier = Modifier.weight(1f), cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Download ↓", color = palette.textMuted, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "%.1f Mbps".format(state.downloadMbps),
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total: %.1f MB".format(state.totalDownloadMb),
                        color = palette.textSubtle,
                        fontSize = 11.sp
                    )
                }
            }
            GlassSurface(modifier = Modifier.weight(1f), cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Upload ↑", color = palette.textMuted, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "%.1f Mbps".format(state.uploadMbps),
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total: %.1f MB".format(state.totalUploadMb),
                        color = palette.textSubtle,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Sparkline Graph
        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Live Tunnel Throughput",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (state.vpnStatus == VpnStatus.CONNECTED) "10.8.0.14" else "Standby",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                SpeedSparkline(samples = state.throughputHistory, status = state.vpnStatus)
            }
        }

        // AdMob Test Banner Slot (hidden automatically when Rewarded Ad-Free Boost is active)
        AnimatedVisibility(visible = !state.isBoostActive) {
            GlassAdMobBannerSlot()
        }
    }
}

private fun formatElapsed(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
