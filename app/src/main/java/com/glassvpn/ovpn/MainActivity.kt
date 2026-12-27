package com.glassvpn.ovpn

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.glassvpn.ovpn.ads.AdMobManager
import com.glassvpn.ovpn.ads.ConsentManager
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.ui.GlassVpnViewModel
import com.glassvpn.ovpn.ui.components.AuroraBackground
import com.glassvpn.ovpn.ui.components.FloatingGlassNavBar
import com.glassvpn.ovpn.ui.components.GlassPill
import com.glassvpn.ovpn.ui.components.GlassSurface
import com.glassvpn.ovpn.ui.components.GlassTab
import com.glassvpn.ovpn.ui.screens.GlassSplashScreen
import com.glassvpn.ovpn.ui.screens.HomeScreen
import com.glassvpn.ovpn.ui.screens.PrivateBrowserScreen
import com.glassvpn.ovpn.ui.screens.ServersScreen
import com.glassvpn.ovpn.ui.screens.SettingsScreen
import com.glassvpn.ovpn.ui.theme.GlassVpnTheme
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette
import com.glassvpn.ovpn.vpn.EmbeddedVpnEngine

class MainActivity : ComponentActivity() {

    private val viewModel: GlassVpnViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        ConsentManager.requestConsent(this) { canRequestAds ->
            if (canRequestAds) {
                AdMobManager.initialize(this)
            }
        }

        handleIncomingConfigIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            var currentTab by remember { mutableStateOf(GlassTab.HOME) }

            val notifLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { /* optional notification permission */ }

            val vpnPrepareLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == RESULT_OK) {
                    viewModel.toggleConnection()
                } else {
                    viewModel.logAdEvent("WARN", "VPN permission denied.")
                }
            }

            val configPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                uri?.let { importFromUri(it) }
            }

            val launchToggle: () -> Unit = {
                if (state.vpnStatus == VpnStatus.DISCONNECTED || state.vpnStatus == VpnStatus.ERROR) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    val prepareIntent = VpnService.prepare(this)
                    if (prepareIntent != null) {
                        vpnPrepareLauncher.launch(prepareIntent)
                    } else {
                        viewModel.toggleConnection()
                    }
                } else {
                    viewModel.disconnect()
                    if (!state.isBoostActive && state.remoteAdsEnabled && state.remoteInterstitialEnabled) {
                        AdMobManager.showInterstitialIfReady(this)
                    }
                }
            }

            val launchRewardAd: () -> Unit = {
                AdMobManager.showRewardedAd(
                    activity = this,
                    onRewardEarned = { _, _ ->
                        viewModel.grantRewardBoost(minutes = state.remoteRewardBoostMinutes)
                    },
                    onUnavailable = {
                        viewModel.logAdEvent("WARN", "Reward video is loading — try again in a moment.")
                    }
                )
            }

            val openPrivacyPolicy: () -> Unit = {
                val targetUrl = state.remotePrivacyPolicyUrl ?: BuildConfig.PRIVACY_POLICY_URL
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                }.onFailure {
                    viewModel.logAdEvent("WARN", "No browser available to open Privacy Policy.")
                }
            }

            val contactSupport: () -> Unit = {
                val email = state.remoteSupportEmail.ifBlank { "enoughraju@gmail.com" }
                runCatching {
                    val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, "GlassVPN Support (v${BuildConfig.VERSION_NAME})")
                    }
                    startActivity(mailIntent)
                }.onFailure {
                    viewModel.logAdEvent("WARN", "No email app found. Contact: $email")
                }
            }

            LaunchedEffect(state.statusMessage) {
                state.statusMessage?.let {
                    Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                    viewModel.clearMessage()
                }
            }

            GlassVpnTheme(isLight = state.isLightGlass) {
                val palette = LocalGlassPalette.current
                Box(modifier = Modifier.fillMaxSize()) {
                    AuroraBackground(status = state.vpnStatus)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 16 }) togetherWith
                                    fadeOut(tween(180))
                            },
                            label = "tabTransition"
                        ) { tab ->
                            when (tab) {
                                GlassTab.HOME -> HomeScreen(
                                    state = state,
                                    onToggleConnection = launchToggle,
                                    onOpenServers = { currentTab = GlassTab.SERVERS },
                                    onSelectFastest = { viewModel.selectFastestServer() },
                                    onToggleLightGlass = { viewModel.toggleLightGlass() },
                                    onWatchRewardAd = launchRewardAd
                                )
                                GlassTab.SERVERS -> ServersScreen(
                                    state = state,
                                    onSelectProfile = {
                                        viewModel.selectProfile(it)
                                        currentTab = GlassTab.HOME
                                    },
                                    onDeleteProfile = { viewModel.deleteProfile(it) },
                                    onBrowseOvpn = { configPickerLauncher.launch(arrayOf("*/*")) },
                                    onPasteOvpn = { raw, name -> viewModel.importOvpnConfig(raw, name) },
                                    onRefreshVpnGate = { viewModel.refreshVpnGateServers() },
                                    onSearchChange = { viewModel.updateSearchQuery(it) },
                                    onSelectFilter = { viewModel.setFilter(it) },
                                    onToggleCountry = { viewModel.toggleCountryFilter(it) }
                                )
                                GlassTab.BROWSER -> PrivateBrowserScreen(
                                    state = state,
                                    onSessionCleared = { msg -> viewModel.logAdEvent("OK", msg) }
                                )
                                GlassTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onToggleAutoReconnect = { viewModel.toggleAutoReconnect() },
                                    onToggleBlockIpv6 = { viewModel.toggleBlockIpv6() },
                                    onToggleLightGlass = { viewModel.toggleLightGlass() },
                                    onSelectDns = { viewModel.selectDns(it) },
                                    onWatchRewardAd = launchRewardAd,
                                    onOpenSystemVpnSettings = { EmbeddedVpnEngine.openSystemVpnSettings(this@MainActivity) },
                                    onOpenPrivacyPolicy = openPrivacyPolicy,
                                    onContactSupport = contactSupport,
                                    onOpenPrivacyConsent = {
                                        ConsentManager.showPrivacyOptionsForm(this@MainActivity) { err ->
                                            if (err != null) viewModel.logAdEvent("WARN", "Privacy options: $err")
                                        }
                                    }
                                )
                            }
                        }

                        FloatingGlassNavBar(
                            selectedTab = currentTab,
                            onSelect = { currentTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        )
                    }

                    // Live Maintenance Mode overlay controlled instantly from Admin Panel
                    AnimatedVisibility(
                        visible = state.remoteMaintenanceMode && !state.showSplash,
                        enter = fadeIn(tween(240)),
                        exit = fadeOut(tween(240))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xD9070913))
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 30.dp,
                                strong = true,
                                withSheen = true
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    GlassPill(modifier = Modifier.size(58.dp)) {
                                        Icon(
                                            imageVector = Icons.Rounded.Build,
                                            contentDescription = null,
                                            tint = palette.statusConnecting,
                                            modifier = Modifier
                                                .size(26.dp)
                                                .align(Alignment.Center)
                                        )
                                    }
                                    Text(
                                        text = "Under Maintenance",
                                        color = palette.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = state.remoteMaintenanceMessage,
                                        color = palette.textMuted,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    GlassPill(modifier = Modifier.clickable { viewModel.refreshRemoteConfig() }) {
                                        Text(
                                            text = "Check Again",
                                            color = palette.statusIdle,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = state.showSplash,
                        enter = fadeIn(tween(260)),
                        exit = fadeOut(tween(550)) + scaleOut(targetScale = 1.06f, animationSpec = tween(550))
                    ) {
                        GlassSplashScreen(onFinished = { viewModel.dismissSplash() })
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.startLiveSync()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshRemoteConfig()
    }

    override fun onStop() {
        viewModel.stopLiveSync()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingConfigIntent(intent)
    }

    private fun handleIncomingConfigIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { importFromUri(it) }
        }
    }

    private fun importFromUri(uri: Uri) {
        runCatching {
            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return
            val name = queryDisplayName(uri) ?: "Imported Server"
            viewModel.importOvpnConfig(content, name)
        }.onFailure {
            viewModel.logAdEvent("WARN", "Unable to read config file.")
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
}
