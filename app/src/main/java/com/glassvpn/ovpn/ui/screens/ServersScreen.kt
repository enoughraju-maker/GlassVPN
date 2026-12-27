package com.glassvpn.ovpn.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
    onBrowseOvpn: () -> Unit,
    onPasteOvpn: (raw: String, name: String) -> String?
) {
    val palette = LocalGlassPalette.current
    var showPasteDialog by remember { mutableStateOf(false) }
    var inspectedProfile by remember { mutableStateOf<OvpnProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(".ovpn Profiles", color = palette.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Import OpenVPN configs or inspect keys", color = palette.textMuted, fontSize = 12.sp)
            }
            GlassPill(modifier = Modifier.clickable(onClick = onBrowseOvpn)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Import", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                    Text("Import", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Import strip
        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Load .ovpn from device or paste text", color = palette.textMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPill(modifier = Modifier.clickable { showPasteDialog = true }) {
                        Text("Paste", color = palette.textPrimary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    GlassPill(modifier = Modifier.clickable(onClick = onBrowseOvpn)) {
                        Text("Browse", color = palette.statusIdle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.profiles, key = { it.id }) { profile ->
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
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${profile.host} · ${profile.protocol} ${profile.port}",
                                    color = palette.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BadgeChip(profile.cipher, palette.textPrimary)
                                    if (profile.hasCa) BadgeChip("CA", palette.statusConnected)
                                    if (profile.hasTlsCrypt) BadgeChip("tls-crypt", Color(0xFFC084FC))
                                    if (profile.requiresAuthUserPass) BadgeChip("auth", palette.statusConnecting)
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassPill(modifier = Modifier.clickable { inspectedProfile = profile }) {
                                Text(
                                    "Inspect",
                                    color = palette.textPrimary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            if (!profile.isSample) {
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
            title = { Text(profile.name) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Remote: ${profile.host}:${profile.port} (${profile.protocol})", fontSize = 12.sp)
                    Text("Device: ${profile.devType} · Cipher: ${profile.cipher} · Auth: ${profile.authDigest}", fontSize = 12.sp)
                    Text("Embedded: CA=${yesNo(profile.hasCa)}, Cert=${yesNo(profile.hasCert)}, Key=${yesNo(profile.hasKey)}, tls-crypt=${yesNo(profile.hasTlsCrypt)}, tls-auth=${yesNo(profile.hasTlsAuth)}", fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = profile.rawConfig.take(900),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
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
