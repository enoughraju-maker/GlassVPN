package com.glassvpn.ovpn.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassvpn.ovpn.BuildConfig
import com.glassvpn.ovpn.data.DnsOption
import com.glassvpn.ovpn.ui.GlassVpnUiState
import com.glassvpn.ovpn.ui.components.GlassPill
import com.glassvpn.ovpn.ui.components.GlassSurface
import com.glassvpn.ovpn.ui.components.RewardedBoostCard
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette

@Composable
fun SettingsScreen(
    state: GlassVpnUiState,
    onToggleAutoReconnect: () -> Unit,
    onToggleBlockIpv6: () -> Unit,
    onToggleKillSwitchReminder: () -> Unit,
    onToggleLightGlass: () -> Unit,
    onSelectDns: (DnsOption) -> Unit,
    onWatchRewardAd: () -> Unit,
    onShowTestInterstitial: () -> Unit,
    onReplaySplash: () -> Unit,
    onOpenSystemVpnSettings: () -> Unit,
    onInstallOpenVpnApp: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenPrivacyConsent: () -> Unit
) {
    val palette = LocalGlassPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text("Settings", color = palette.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Tunnel policy, VPN Gate, Privacy & Ads", color = palette.textMuted, fontSize = 12.sp)
        }

        RewardedBoostCard(
            bonusRemainingFormatted = state.bonusRemainingFormatted,
            isBoostActive = state.isBoostActive,
            onWatchRewardAd = onWatchRewardAd
        )

        // OpenVPN companion engine helper card
        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isCompanionInstalled) "OpenVPN Engine Ready" else "Install OpenVPN for Android",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (state.isCompanionInstalled) {
                            "de.blinkt.openvpn connected for live .ovpn tunnels"
                        } else {
                            "Required for real VPN Gate .ovpn tunneling"
                        },
                        color = palette.textMuted,
                        fontSize = 11.sp
                    )
                }
                GlassPill(modifier = Modifier.clickable(onClick = onInstallOpenVpnApp)) {
                    Text(
                        text = if (state.isCompanionInstalled) "Open" else "Install",
                        color = if (state.isCompanionInstalled) palette.statusConnected else palette.statusIdle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
            Column {
                SettingSwitchRow(
                    title = "Kill Switch Reminder",
                    subtitle = "Tap below to open Android VPN settings",
                    checked = state.killSwitchReminder,
                    onCheckedChange = { onToggleKillSwitchReminder() }
                )
                HorizontalDivider(color = palette.divider)
                SettingSwitchRow(
                    title = "Auto-Reconnect",
                    subtitle = "Retry tunnel when switching Wi-Fi / 5G",
                    checked = state.autoReconnect,
                    onCheckedChange = { onToggleAutoReconnect() }
                )
                HorizontalDivider(color = palette.divider)
                SettingSwitchRow(
                    title = "IPv6 Leak Protection",
                    subtitle = "Route or block non-tunnel IPv6 traffic",
                    checked = state.blockIpv6,
                    onCheckedChange = { onToggleBlockIpv6() }
                )
                HorizontalDivider(color = palette.divider)
                SettingSwitchRow(
                    title = "Light Glass Wallpaper",
                    subtitle = "Switch between dark & daylight frosted glass",
                    checked = state.isLightGlass,
                    onCheckedChange = { onToggleLightGlass() }
                )
            }
        }

        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "DNS RESOLVER",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DnsOption.ALL.forEach { option ->
                        val active = state.selectedDns.id == option.id
                        GlassPill(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectDns(option) }
                        ) {
                            Text(
                                text = option.label,
                                color = if (active) palette.statusIdle else palette.textMuted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "PRIVACY & SYSTEM",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPill(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenSystemVpnSettings)
                    ) {
                        Text(
                            "Kill Switch",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 10.dp)
                        )
                    }
                    GlassPill(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenPrivacyPolicy)
                    ) {
                        Text(
                            "Privacy Policy",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 10.dp)
                        )
                    }
                }
                GlassPill(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPrivacyConsent)
                ) {
                    Text(
                        "Ad Privacy Options (UMP Consent)",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(vertical = 10.dp)
                    )
                }
            }
        }

        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "ADS & ANIMATION DEMO",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassPill(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onShowTestInterstitial)
                    ) {
                        Text(
                            "Test Interstitial",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 10.dp)
                        )
                    }
                    GlassPill(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onReplaySplash)
                    ) {
                        Text(
                            "Replay Splash",
                            color = palette.statusConnected,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow("Server Source", "VPN Gate + Custom .ovpn")
                InfoRow("Engine Mode", state.engineMode.label)
                InfoRow("Rewarded Watched", state.rewardedAdsWatched.toString())
                InfoRow("Version", BuildConfig.VERSION_NAME)
                InfoRow("Package", BuildConfig.APPLICATION_ID)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.textMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.statusConnected
            )
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = palette.textMuted, fontSize = 12.sp)
        Text(value, color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }
}
