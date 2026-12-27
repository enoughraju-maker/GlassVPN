package com.glassvpn.ovpn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GlassPalette(
    val isLight: Boolean,
    val background: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassStrongTop: Color,
    val glassStrongBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val pillFill: Color,
    val navFill: Color,
    val navActive: Color,
    val divider: Color,
    val statusIdle: Color,
    val statusConnecting: Color,
    val statusConnected: Color,
    val orbIdleA: Color,
    val orbIdleB: Color,
    val orbIdleC: Color
)

val DarkGlassPalette = GlassPalette(
    isLight = false,
    background = Color(0xFF070913),
    textPrimary = Color(0xFFF8FAFC),
    textMuted = Color(0xB3CBD5E1),
    textSubtle = Color(0x8094A3B8),
    glassTop = Color(0x24FFFFFF),
    glassBottom = Color(0x0CFFFFFF),
    glassStrongTop = Color(0x30FFFFFF),
    glassStrongBottom = Color(0x14FFFFFF),
    borderTop = Color(0x52FFFFFF),
    borderBottom = Color(0x16FFFFFF),
    pillFill = Color(0x17FFFFFF),
    navFill = Color(0x9410162A),
    navActive = Color(0x30FFFFFF),
    divider = Color(0x1AFFFFFF),
    statusIdle = Color(0xFF60A5FA),
    statusConnecting = Color(0xFFFBBF24),
    statusConnected = Color(0xFF34D399),
    orbIdleA = Color(0x94388CFF),
    orbIdleB = Color(0x7A8B5CF6),
    orbIdleC = Color(0x5C14B8A6)
)

val LightGlassPalette = GlassPalette(
    isLight = true,
    background = Color(0xFFE7EEF8),
    textPrimary = Color(0xFF0F172A),
    textMuted = Color(0xB3334155),
    textSubtle = Color(0x85475569),
    glassTop = Color(0xB8FFFFFF),
    glassBottom = Color(0x6EFFFFFF),
    glassStrongTop = Color(0xD9FFFFFF),
    glassStrongBottom = Color(0x94FFFFFF),
    borderTop = Color(0xE6FFFFFF),
    borderBottom = Color(0x55FFFFFF),
    pillFill = Color(0x88FFFFFF),
    navFill = Color(0x99FFFFFF),
    navActive = Color(0xDBFFFFFF),
    divider = Color(0x160F172A),
    statusIdle = Color(0xFF2563EB),
    statusConnecting = Color(0xFFD97706),
    statusConnected = Color(0xFF059669),
    orbIdleA = Color(0x703B82F6),
    orbIdleB = Color(0x58A855F7),
    orbIdleC = Color(0x5814B8A6)
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

@Composable
fun GlassVpnTheme(
    isLight: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (isLight) LightGlassPalette else DarkGlassPalette
    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = palette.statusIdle,
            background = palette.background,
            surface = Color(0xCCFFFFFF),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        darkColorScheme(
            primary = palette.statusIdle,
            background = palette.background,
            surface = Color(0xFF0F172A),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
