package com.glassvpn.ovpn.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassvpn.ovpn.data.VpnStatus
import com.glassvpn.ovpn.ui.components.AuroraBackground
import com.glassvpn.ovpn.ui.components.GlassPill
import com.glassvpn.ovpn.ui.components.GlassSurface
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Cinematic Liquid Glass splash screen:
 *  - Expanding dual sonar rings
 *  - Spring-pop frosted shield badge with diagonal specular sheen sweep
 *  - Animated shield outline & checkmark stroke drawing (PathMeasure)
 *  - Smooth letter-spacing title reveal + gradient progress bar
 */
@Composable
fun GlassSplashScreen(
    onFinished: () -> Unit
) {
    val palette = LocalGlassPalette.current

    val badgeScale = remember { Animatable(0.45f) }
    val badgeRotate = remember { Animatable(-14f) }
    val shieldDraw = remember { Animatable(0f) }
    val checkDraw = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleSpacing = remember { Animatable(10f) }
    val progress = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splashSonar")
    val sonar1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar1"
    )
    val sonar2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, delayMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar2"
    )

    LaunchedEffect(Unit) {
        launch {
            badgeScale.animateTo(
                1f,
                spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.56f)
            )
        }
        launch {
            badgeRotate.animateTo(
                0f,
                spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.65f)
            )
        }
        launch {
            delay(160)
            shieldDraw.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
        launch {
            delay(850)
            checkDraw.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
        launch {
            delay(500)
            launch { titleAlpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
            launch { titleSpacing.animateTo(-0.5f, tween(800, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(180)
            progress.animateTo(1f, tween(2100, easing = LinearEasing))
        }
        delay(2450)
        onFinished()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AuroraBackground(status = VpnStatus.DISCONNECTED)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center
            ) {
                // Dual expanding sonar rings
                Canvas(modifier = Modifier.fillMaxSize()) {
                    listOf(sonar1, sonar2).forEach { p ->
                        val radius = size.minDimension * (0.34f + 0.44f * p)
                        drawCircle(
                            color = Color(0xFF60A5FA).copy(alpha = (1f - p) * 0.58f),
                            radius = radius,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                // Frosted Liquid Glass emblem badge with sweeping sheen
                GlassSurface(
                    modifier = Modifier
                        .size(112.dp)
                        .scale(badgeScale.value)
                        .rotate(badgeRotate.value),
                    cornerRadius = 34.dp,
                    strong = true,
                    withSheen = true
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(26.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val shieldPath = Path().apply {
                            moveTo(w * 0.5f, 0f)
                            lineTo(w * 0.94f, h * 0.18f)
                            lineTo(w * 0.94f, h * 0.50f)
                            cubicTo(w * 0.94f, h * 0.78f, w * 0.73f, h * 0.93f, w * 0.5f, h)
                            cubicTo(w * 0.27f, h * 0.93f, w * 0.06f, h * 0.78f, w * 0.06f, h * 0.50f)
                            lineTo(w * 0.06f, h * 0.18f)
                            close()
                        }

                        val shieldMeasure = PathMeasure().apply { setPath(shieldPath, false) }
                        val drawnShield = Path()
                        shieldMeasure.getSegment(0f, shieldMeasure.length * shieldDraw.value, drawnShield, true)
                        drawPath(
                            path = drawnShield,
                            brush = Brush.linearGradient(
                                listOf(Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFF34D399))
                            ),
                            style = Stroke(
                                width = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        val checkPath = Path().apply {
                            moveTo(w * 0.30f, h * 0.52f)
                            lineTo(w * 0.45f, h * 0.66f)
                            lineTo(w * 0.72f, h * 0.36f)
                        }
                        val checkMeasure = PathMeasure().apply { setPath(checkPath, false) }
                        val drawnCheck = Path()
                        checkMeasure.getSegment(0f, checkMeasure.length * checkDraw.value, drawnCheck, true)
                        drawPath(
                            path = drawnCheck,
                            color = if (palette.isLight) palette.textPrimary else Color.White,
                            style = Stroke(
                                width = 3.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "GlassVPN",
                color = palette.textPrimary,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = titleSpacing.value.sp,
                modifier = Modifier.alpha(titleAlpha.value)
            )

            Spacer(modifier = Modifier.height(10.dp))

            GlassPill(
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "Encrypted · OpenVPN (.ovpn)",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Smooth gradient progress bar
            Box(
                modifier = Modifier
                    .width(168.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.pillFill)
                    .alpha(titleAlpha.value.coerceAtLeast(0.4f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF34D399))
                            )
                        )
                )
            }
        }
    }
}
