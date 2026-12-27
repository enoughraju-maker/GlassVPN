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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassvpn.ovpn.data.OvpnProfile
import com.glassvpn.ovpn.data.ProfileSource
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
    onSelectFastest: () -> Unit,
    onRefreshVpnGate: () -> Unit,
    onImportOvpn: () -> Unit,
    onOpenOvpnExternally: (OvpnProfile) -> Unit,
    onInstallOpenVpnApp: () -> Unit,
    onWatchRewardAd: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val profile = state.selectedProfile
    val statusColor by animateColorAsState(
        targetValue = when (state.vpnStatus) {
            VpnStatus.CONNECTED -> palette.statusConnected
            VpnStatus.CONNECTING -> palette.statusConnecting
            VpnStatus.ERROR -> Color(0xFFEF4444)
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (state.vpnGateServers.isNotEmpty()) {
                        "${state.vpnGateSourceLabel} · ${state.vpnGateServers.size} servers"
                    } else {
                        "OpenVPN · VPN Gate"
                    },
                    color = palette.textMuted,
                    fontSize = 11.sp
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPill(modifier = Modifier.clickable(onClick = onRefreshVpnGate)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh VPN Gate servers",
                        tint = if (state.isFetchingVpnGate) palette.statusConnecting else palette.textPrimary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                GlassPill(modifier = Modifier.clickable(onClick = onImportOvpn)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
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

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formatElapsed(state.elapsedSeconds),
                color = palette.textPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )

            Text(
                text = when (state.vpnStatus) {
                    VpnStatus.CONNECTED -> "${profile?.protocol ?: "TCP"} ${profile?.port ?: 443} · ${profile?.cipher ?: "AES-128-CBC"}"
                    VpnStatus.CONNECTING -> "Connecting to ${profile?.host ?: "server"}"
                    else -> "Tap the orb or pick Fastest VPN Gate server"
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

        // Quick action pills: Fastest Auto-Pick + Direct Open .ovpn
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassPill(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onSelectFastest)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(vertical = 9.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = palette.statusConnecting,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Fastest Server",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (profile != null) {
                GlassPill(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenOvpnExternally(profile) }
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(vertical = 9.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = palette.statusConnected,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Open .ovpn",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Selected Server Glass Card with specular sheen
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
                            text = profile?.name ?: "Select server",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = when (profile?.source) {
                            ProfileSource.VPNGATE -> "${profile.speedMbpsFormatted} · ${profile.sessions} users · ${profile.protocol} ${profile.port}"
                            else -> profile?.let { "${it.host} · ${it.protocol} ${it.port}" } ?: "No profile selected"
                        }
                        Text(
                            text = meta,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlassPill {
                        Text(
                            text = "${profile?.latencyMs ?: 0} ms",
                            color = palette.statusConnected,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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

        // Friendly companion-engine tip if OpenVPN for Android is not installed
        AnimatedVisibility(visible = !state.isCompanionInstalled) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onInstallOpenVpnApp),
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "One-tap real OpenVPN setup",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Install free 'OpenVPN for Android' to connect live VPN Gate .ovpn files",
                            color = palette.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassPill {
                        Text(
                            text = "Install",
                            color = palette.statusIdle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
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
                        text = if (state.vpnStatus == VpnStatus.CONNECTED) profile?.ipAddress?.ifBlank { "Active" } ?: "Active" else "Standby",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                SpeedSparkline(samples = state.throughputHistory, status = state.vpnStatus)
            }
        }

        // Optional admin notice banner
        AnimatedVisibility(visible = state.remoteAppNotice.isNotBlank()) {
            GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Text(
                    text = state.remoteAppNotice,
                    color = palette.statusConnecting,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // AdMob Banner Slot (hidden when Boost is active or disabled from Admin Panel)
        AnimatedVisibility(visible = !state.isBoostActive && state.remoteAdsEnabled && state.remoteBannerEnabled) {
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
