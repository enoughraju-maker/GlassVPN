package com.glassvpn.ovpn.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassvpn.ovpn.data.OvpnProfile
import com.glassvpn.ovpn.data.ProfileSource
import com.glassvpn.ovpn.data.ServerFilter
import com.glassvpn.ovpn.ui.GlassVpnUiState
import com.glassvpn.ovpn.ui.components.GlassAdMobBannerSlot
import com.glassvpn.ovpn.ui.components.GlassPill
import com.glassvpn.ovpn.ui.components.GlassSurface
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette

@Composable
fun ServersScreen(
    state: GlassVpnUiState,
    onSelectProfile: (OvpnProfile) -> Unit,
    onDeleteProfile: (OvpnProfile) -> Unit,
    onOpenOvpnExternally: (OvpnProfile) -> Unit,
    onBrowseOvpn: () -> Unit,
    onPasteOvpn: (raw: String, name: String) -> String?,
    onRefreshVpnGate: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (ServerFilter) -> Unit,
    onToggleCountry: (String?) -> Unit
) {
    val palette = LocalGlassPalette.current
    var showPasteDialog by remember { mutableStateOf(false) }
    var inspectedProfile by remember { mutableStateOf<OvpnProfile?>(null) }
    val profiles = state.filteredProfiles

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
    ) {
        // Header + Refresh + Import
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("VPN Gate Servers", color = palette.textPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${state.vpnGateSourceLabel} · ${state.vpnGateServers.size} live · ${state.customProfiles.size} custom",
                    color = palette.textMuted,
                    fontSize = 11.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPill(modifier = Modifier.clickable(onClick = onRefreshVpnGate)) {
                    if (state.isFetchingVpnGate) {
                        CircularProgressIndicator(
                            color = palette.statusConnecting,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(16.dp)
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh VPN Gate",
                            tint = palette.textPrimary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(16.dp)
                        )
                    }
                }
                GlassPill(modifier = Modifier.clickable(onClick = onBrowseOvpn)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Import", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Text(".ovpn", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search input
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search country, host, or IP…", fontSize = 13.sp, color = palette.textSubtle) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedBorderColor = palette.statusIdle,
                unfocusedBorderColor = palette.borderBottom,
                focusedContainerColor = palette.pillFill,
                unfocusedContainerColor = palette.pillFill
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ServerFilter.entries.forEach { filter ->
                val active = state.activeFilter == filter
                GlassPill(modifier = Modifier.clickable { onSelectFilter(filter) }) {
                    Text(
                        text = filter.label,
                        color = if (active) palette.statusIdle else palette.textMuted,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            GlassPill(modifier = Modifier.clickable { showPasteDialog = true }) {
                Text(
                    text = "Paste .ovpn",
                    color = palette.statusConnected,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        // Dynamic top country chips from live VPN Gate feed
        if (state.availableCountries.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.availableCountries.forEach { (code, label) ->
                    val active = state.selectedCountry.equals(code, ignoreCase = true)
                    GlassPill(modifier = Modifier.clickable { onToggleCountry(code) }) {
                        Text(
                            text = label,
                            color = if (active) palette.textPrimary else palette.textMuted,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        state.vpnGateError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(err, color = palette.statusConnecting, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRefreshVpnGate) {
                        Text("Retry", fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (profiles.isEmpty()) {
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No servers match this filter.", color = palette.textMuted, fontSize = 13.sp)
                            GlassPill(modifier = Modifier.clickable {
                                onSearchChange("")
                                onSelectFilter(ServerFilter.ALL)
                                onToggleCountry(null)
                            }) {
                                Text(
                                    "Reset Filters",
                                    color = palette.statusIdle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                items(profiles, key = { it.id }) { profile ->
                    val selected = profile.id == state.selectedProfile?.id
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProfile(profile) },
                        cornerRadius = 24.dp,
                        strong = selected
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                GlassPill(modifier = Modifier.size(42.dp)) {
                                    Text(profile.flagEmoji, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = profile.name,
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = if (profile.source == ProfileSource.VPNGATE) {
                                        "${profile.ipAddress.ifBlank { profile.host }} · ${profile.speedMbpsFormatted} · ${profile.sessions} users"
                                    } else {
                                        "${profile.host} · ${profile.protocol} ${profile.port}"
                                    }
                                    Text(
                                        text = sub,
                                        color = palette.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        BadgeChip("${profile.latencyMs}ms", palette.statusConnected)
                                        BadgeChip("${profile.protocol}:${profile.port}", palette.statusIdle)
                                        if (profile.source == ProfileSource.VPNGATE) {
                                            BadgeChip("VPN Gate", Color(0xFFC084FC))
                                        } else {
                                            BadgeChip(profile.cipher, palette.textMuted)
                                        }
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onOpenOvpnExternally(profile) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = "Open .ovpn",
                                        tint = palette.statusConnected,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                GlassPill(modifier = Modifier.clickable { inspectedProfile = profile }) {
                                    Text(
                                        "Info",
                                        color = palette.textPrimary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                                if (profile.source == ProfileSource.CUSTOM) {
                                    IconButton(onClick = { onDeleteProfile(profile) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!state.isBoostActive) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    GlassAdMobBannerSlot()
                }
            }

            item { Spacer(modifier = Modifier.height(104.dp)) }
        }
    }

    if (showPasteDialog) {
        var name by remember { mutableStateOf("") }
        var raw by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Paste .ovpn Config") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Profile name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = raw,
                        onValueChange = { raw = it; error = null },
                        label = { Text(".ovpn content") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let {
                        Text(it, color = Color(0xFFEF4444), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val result = onPasteOvpn(raw, name.ifBlank { "Custom .ovpn" })
                    if (result == null) showPasteDialog = false else error = result
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") }
            }
        )
    }

    inspectedProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { inspectedProfile = null },
            title = { Text("${profile.flagEmoji} ${profile.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Source: ${profile.source.name} · Ping: ${profile.latencyMs} ms", fontSize = 12.sp)
                    if (profile.source == ProfileSource.VPNGATE) {
                        Text("Speed: ${profile.speedMbpsFormatted} · Sessions: ${profile.sessions} · Uptime: ${profile.uptimeFormatted}", fontSize = 12.sp)
                        if (profile.operator.isNotBlank()) {
                            Text("Operator: ${profile.operator}", fontSize = 11.sp)
                        }
                    }
                    Text("Remote: ${profile.host}:${profile.port} (${profile.protocol})", fontSize = 12.sp)
                    Text("Cipher: ${profile.cipher} · Auth: ${profile.authDigest}", fontSize = 12.sp)
                    Text("CA=${yesNo(profile.hasCa)}, Cert=${yesNo(profile.hasCert)}, Key=${yesNo(profile.hasKey)}, tls-crypt=${yesNo(profile.hasTlsCrypt)}", fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = profile.rawConfig.take(750),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onOpenOvpnExternally(profile)
                    inspectedProfile = null
                }) {
                    Text("Open .ovpn")
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedProfile = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun BadgeChip(label: String, tint: Color) {
    GlassPill {
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

private fun yesNo(v: Boolean): String = if (v) "Yes" else "No"
