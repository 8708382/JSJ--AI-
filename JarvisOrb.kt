package com.jsjai.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jsjai.app.ui.theme.JarvisCyan
import com.jsjai.app.ui.theme.JarvisGold
import com.jsjai.app.ui.theme.JarvisGreen
import com.jsjai.app.ui.theme.JarvisPurple
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    OFFLINE
}

@Composable
fun JarvisOrb(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    state: OrbState = OrbState.IDLE
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb_transition")

    // Rotation angle for outer arc ring
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == OrbState.THINKING) 2500 else 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Reverse rotation angle for inner segmented ring
    val reverseRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == OrbState.THINKING) 3000 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reverse_rotation"
    )

    // Pulsing core radius
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = if (state == OrbState.SPEAKING || state == OrbState.LISTENING) 1.25f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == OrbState.LISTENING) 800 else 1800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val primaryColor = when (state) {
        OrbState.IDLE -> JarvisCyan
        OrbState.LISTENING -> JarvisGreen
        OrbState.THINKING -> JarvisPurple
        OrbState.SPEAKING -> JarvisGold
        OrbState.OFFLINE -> Color(0xFF64748B)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
            val baseRadius = (size.toPx() / 2f) * 0.85f

            // 1. Ambient Background Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.35f), Color.Transparent),
                    center = center,
                    radius = baseRadius * pulseScale * 1.3f
                ),
                radius = baseRadius * pulseScale * 1.3f,
                center = center
            )

            // 2. Outer Rotating Segmented Radar Arcs
            rotate(rotation, pivot = center) {
                drawArc(
                    color = primaryColor.copy(alpha = 0.8f),
                    startAngle = 0f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius, center.y - baseRadius),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 2f, baseRadius * 2f),
                    style = Stroke(width = 3.dp.toPx())
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.8f),
                    startAngle = 120f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius, center.y - baseRadius),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 2f, baseRadius * 2f),
                    style = Stroke(width = 3.dp.toPx())
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.8f),
                    startAngle = 240f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius, center.y - baseRadius),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 2f, baseRadius * 2f),
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            // 3. Inner Reverse Ring with Marker Pips
            val innerRadius = baseRadius * 0.72f
            rotate(reverseRotation, pivot = center) {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.25f),
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                for (i in 0 until 12) {
                    val angle = Math.toRadians((i * 30).toDouble())
                    val pipX = center.x + (innerRadius * cos(angle)).toFloat()
                    val pipY = center.y + (innerRadius * sin(angle)).toFloat()
                    drawCircle(
                        color = primaryColor.copy(alpha = if (i % 3 == 0) 0.9f else 0.4f),
                        radius = 2.dp.toPx(),
                        center = Offset(pipX, pipY)
                    )
                }
            }

            // 4. Arc-Reactor Core with Holographic Radial Gradient
            val coreRadius = (baseRadius * 0.45f) * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        primaryColor,
                        primaryColor.copy(alpha = 0.4f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )
        }
    }
}
