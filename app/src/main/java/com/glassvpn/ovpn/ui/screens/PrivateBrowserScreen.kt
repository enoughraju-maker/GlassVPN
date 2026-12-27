package com.glassvpn.ovpn.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.ui.GlassVpnUiState
import com.glassvpn.ovpn.ui.components.GlassPill
import com.glassvpn.ovpn.ui.components.GlassSurface
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette

private data class QuickSite(val label: String, val subtitle: String, val url: String, val emoji: String)

private val QUICK_SITES = listOf(
    QuickSite("DuckDuckGo", "Private search", "https://duckduckgo.com", "🦆"),
    QuickSite("Check My IP", "Verify VPN IP", "https://ipinfo.io", "📍"),
    QuickSite("Wikipedia", "Encyclopedia", "https://www.wikipedia.org", "📚"),
    QuickSite("Speed Test", "Check bandwidth", "https://fast.com", "⚡")
)

/**
 * Privacy-first in-app browser with cookies disabled, no cache, no saved form data,
 * DuckDuckGo default search, Safe Browsing, HTTPS enforcement, and 1-tap session wipe.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PrivateBrowserScreen(
    state: GlassVpnUiState,
    onSessionCleared: (String) -> Unit
) {
    val palette = LocalGlassPalette.current
    val focusManager = LocalFocusManager.current

    var urlInput by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf<String?>(null) }
    var pageTitle by remember { mutableStateOf("Private Browser") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val navigateTo: (String) -> Unit = { raw ->
        val cleaned = resolveTargetUrl(raw)
        if (cleaned != null) {
            currentUrl = cleaned
            urlInput = cleaned
            focusManager.clearFocus()
            webViewRef?.loadUrl(cleaned)
        }
    }

    val wipeSession: () -> Unit = {
        webViewRef?.apply {
            stopLoading()
            clearCache(true)
            clearFormData()
            clearHistory()
            loadUrl("about:blank")
        }
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
        currentUrl = null
        urlInput = ""
        pageTitle = "Private Browser"
        canGoBack = false
        canGoForward = false
        isLoading = false
        loadProgress = 0
        onSessionCleared("Private session cleared.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 94.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header + VPN Shield Status + Wipe Session button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Private Browser",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                GlassPill {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.vpnStatus == VpnStatus.CONNECTED) palette.statusConnected else palette.statusConnecting
                                )
                        )
                        Text(
                            text = if (state.vpnStatus == VpnStatus.CONNECTED) "VPN ON" else "No Cookies",
                            color = palette.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            GlassPill(modifier = Modifier.clickable(onClick = wipeSession)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear session",
                        tint = Color(0xFFFB7185),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Clear",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Glass Search / Address Bar
        GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, strong = true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (currentUrl?.startsWith("https://") == true) Icons.Rounded.Lock else Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (currentUrl?.startsWith("https://") == true) palette.statusConnected else palette.textMuted,
                    modifier = Modifier.size(17.dp)
                )
                BasicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(palette.statusIdle),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigateTo(urlInput) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (urlInput.isEmpty()) {
                            Text(
                                text = "Search DuckDuckGo or enter URL…",
                                color = palette.textSubtle,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                )
                if (urlInput.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear URL",
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { urlInput = "" }
                    )
                }
            }
        }

        // Loading Progress Bar
        if (isLoading && currentUrl != null) {
            LinearProgressIndicator(
                progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = palette.statusIdle,
                trackColor = palette.pillFill
            )
        }

        // Content Area: Start Page OR Live Private WebView
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            cornerRadius = 24.dp
        ) {
            // Keep WebView mounted once created so switching back preserves the current page until cleared
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(false)
                        cm.setAcceptThirdPartyCookies(this, false)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            safeBrowsingEnabled = true
                            @Suppress("DEPRECATION")
                            saveFormData = false
                            setSupportMultipleWindows(false)
                            builtInZoomControls = true
                            displayZoomControls = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase()
                                return scheme != "https" && scheme != "http"
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (url != null && url != "about:blank") {
                                    isLoading = true
                                    currentUrl = url
                                    urlInput = url
                                }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                pageTitle = view?.title?.takeIf { it.isNotBlank() } ?: "Private Browser"
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }

                        webViewRef = this
                    }
                }
            )

            // Overlay start page when no URL is open
            if (currentUrl == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background.copy(alpha = 0.94f))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    GlassPill(modifier = Modifier.size(62.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = palette.statusConnected,
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.Center)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Private Incognito Mode",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "No cookies · No cache · No saved history",
                        color = palette.textMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(22.dp))

                    // 2x2 Quick Shortcuts Grid
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        QUICK_SITES.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { site ->
                                    GlassSurface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { navigateTo(site.url) },
                                        cornerRadius = 18.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(site.emoji, fontSize = 20.sp)
                                            Column {
                                                Text(
                                                    text = site.label,
                                                    color = palette.textPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = site.subtitle,
                                                    color = palette.textMuted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Browser Controls Bar
        GlassPill(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = canGoBack
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) palette.textPrimary else palette.textSubtle,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = canGoForward
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (canGoForward) palette.textPrimary else palette.textSubtle,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = {
                        currentUrl = null
                        urlInput = ""
                        webViewRef?.loadUrl("about:blank")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = "Start page",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = { if (currentUrl != null) webViewRef?.reload() }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reload",
                        tint = if (currentUrl != null) palette.textPrimary else palette.textSubtle,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = { navigateTo("https://ipinfo.io") }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "Check my IP",
                        tint = palette.statusConnected,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

private fun resolveTargetUrl(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    return when {
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
        !trimmed.contains(" ") && trimmed.contains(".") -> "https://$trimmed"
        else -> "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(trimmed, "UTF-8")
    }
}
