package com.glassvpn.ovpn.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-orb animated aurora backdrop that smoothly crossfades colors based on VPN state.
 */
@Composable
fun AuroraBackground(
    status: VpnStatus,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val infinite = rememberInfiniteTransition(label = "aurora")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    val targetOrbA = when (status) {
        VpnStatus.CONNECTED -> Color(0x8810B981)
        VpnStatus.CONNECTING -> Color(0x7AF59E0B)
        VpnStatus.ERROR -> Color(0x7AEF4444)
        VpnStatus.DISCONNECTED -> palette.orbIdleA
    }
    val targetOrbB = when (status) {
        VpnStatus.CONNECTED -> Color(0x7006B6D4)
        VpnStatus.CONNECTING -> Color(0x706366F1)
        VpnStatus.ERROR -> Color(0x60A855F7)
        VpnStatus.DISCONNECTED -> palette.orbIdleB
    }
    val targetOrbC = when (status) {
        VpnStatus.CONNECTED -> Color(0x553B82F6)
        VpnStatus.CONNECTING -> Color(0x5538BDF8)
        VpnStatus.ERROR -> Color(0x45EC4899)
        VpnStatus.DISCONNECTED -> palette.orbIdleC
    }

    val orbA by animateColorAsState(targetOrbA, tween(900), label = "orbA")
    val orbB by animateColorAsState(targetOrbB, tween(900), label = "orbB")
    val orbC by animateColorAsState(targetOrbC, tween(900), label = "orbC")

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        val w = size.width
        val h = size.height
        val p1 = Offset(w * (0.22f + 0.08f * cos(phase)), h * (0.14f + 0.06f * sin(phase)))
        val p2 = Offset(w * (0.86f + 0.07f * sin(phase)), h * (0.42f + 0.07f * cos(phase)))
        val p3 = Offset(w * (0.28f + 0.10f * sin(phase * 0.8f)), h * (0.86f + 0.05f * cos(phase)))

        drawCircle(
            brush = Brush.radialGradient(listOf(orbA, Color.Transparent), p1, w * 0.72f),
            radius = w * 0.72f,
            center = p1
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(orbB, Color.Transparent), p2, w * 0.68f),
            radius = w * 0.68f,
            center = p2
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(orbC, Color.Transparent), p3, w * 0.65f),
            radius = w * 0.65f,
            center = p3
        )
    }
}

/**
 * Translucent iOS Liquid Glass card with crisp specular top-left hairline border.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    strong: Boolean = false,
    withSheen: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = Brush.linearGradient(
        colors = if (strong) {
            listOf(palette.glassStrongTop, palette.glassStrongBottom)
        } else {
            listOf(palette.glassTop, palette.glassBottom)
        }
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(palette.borderTop, palette.borderBottom)
    )

    val sheenProgress = if (withSheen) {
        val transition = rememberInfiniteTransition(label = "sheen")
        transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sheenPos"
        ).value
    } else {
        -1f
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .then(
                if (withSheen) {
                    Modifier.drawWithContent {
                        drawContent()
                        val startX = size.width * sheenProgress
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (palette.isLight) 0.28f else 0.14f),
                                    Color.Transparent
                                ),
                                start = Offset(startX - 140f, 0f),
                                end = Offset(startX + 140f, size.height)
                            )
                        )
                    }
                } else {
                    Modifier
                }
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.pillFill)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(palette.borderTop, palette.borderBottom)),
                shape = shape
            ),
        content = content
    )
}

/**
 * Hero Connect Orb with rotating gradient ring, breathing halo, and tactile spring press.
 */
@Composable
fun PowerOrbButton(
    status: VpnStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.55f),
        label = "orbScale"
    )

    val infinite = rememberInfiniteTransition(label = "orbAnim")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (status == VpnStatus.CONNECTING) 1250 else 6500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRot"
    )
    val haloPulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (status == VpnStatus.CONNECTING) 950 else 2400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloPulse"
    )

    val accentColor by animateColorAsState(
        targetValue = when (status) {
            VpnStatus.CONNECTED -> palette.statusConnected
            VpnStatus.CONNECTING -> palette.statusConnecting
            VpnStatus.ERROR -> Color(0xFFEF4444)
            VpnStatus.DISCONNECTED -> palette.statusIdle
        },
        animationSpec = tween(500),
        label = "orbAccent"
    )

    val ringColors = when (status) {
        VpnStatus.CONNECTED -> listOf(Color(0xFF34D399), Color(0xFF22D3EE), Color(0xFF60A5FA), Color(0xFF34D399))
        VpnStatus.CONNECTING -> listOf(Color(0xFFFBBF24), Color(0xFF818CF8), Color.Transparent, Color(0xFFFBBF24))
        VpnStatus.ERROR -> listOf(Color(0xFFEF4444), Color(0xFFF97316), Color.Transparent, Color(0xFFEF4444))
        VpnStatus.DISCONNECTED -> listOf(Color(0xDD60A5FA), Color(0x80A78BFA), Color(0x33FFFFFF), Color(0xDD60A5FA))
    }

    val label = when (status) {
        VpnStatus.DISCONNECTED -> "CONNECT"
        VpnStatus.CONNECTING -> "WAIT…"
        VpnStatus.CONNECTED -> "ACTIVE"
        VpnStatus.ERROR -> "RETRY"
    }

    Box(
        modifier = modifier
            .size(214.dp)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        // Outer breathing glow + rotating gradient ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloRadius = (size.minDimension / 2f) * haloPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.42f), Color.Transparent),
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )

            rotate(degrees = if (status == VpnStatus.DISCONNECTED) 0f else ringRotation) {
                drawCircle(
                    brush = Brush.sweepGradient(colors = ringColors),
                    radius = size.minDimension * 0.43f,
                    style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Inner frosted core orb
        GlassSurface(
            modifier = Modifier
                .size(152.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                ),
            cornerRadius = 999.dp,
            strong = true
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = label,
                    tint = if (status == VpnStatus.DISCONNECTED) palette.textPrimary else accentColor,
                    modifier = Modifier.size(46.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label,
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            }
        }
    }
}

/**
 * Live throughput area sparkline chart.
 */
@Composable
fun SpeedSparkline(
    samples: List<Float>,
    status: VpnStatus,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val strokeColor = if (status == VpnStatus.CONNECTED) palette.statusConnected else palette.statusIdle

    Canvas(modifier = modifier.fillMaxWidth().height(60.dp)) {
        if (samples.size < 2) return@Canvas
        val maxVal = (samples.maxOrNull() ?: 60f).coerceAtLeast(60f)
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = size.height - 6f - (value / maxVal) * (size.height - 14f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.36f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

enum class GlassTab(val label: String, val icon: ImageVector) {
    HOME("VPN", Icons.Rounded.Shield),
    SERVERS("Servers", Icons.Rounded.Public),
    BROWSER("Browser", Icons.Rounded.TravelExplore),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

/**
 * Floating iOS Liquid Glass bottom navigation pill with spring-sliding active indicator.
 */
@Composable
fun FloatingGlassNavBar(
    selectedTab: GlassTab,
    onSelect: (GlassTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val shape = RoundedCornerShape(30.dp)
    val tabs = GlassTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(68.dp)
            .clip(shape)
            .background(palette.navFill)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(palette.borderTop, palette.borderBottom)),
                shape = shape
            )
            .padding(6.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
                label = "navIndicator"
            )

            // Sliding frosted indicator pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.navActive)
                    .border(
                        width = 0.8.dp,
                        color = palette.borderTop.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(24.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val active = tab == selectedTab
                    val tint = if (active) palette.textPrimary else palette.textMuted
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(tab) }
                            ),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
