package com.jarvis.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class JarvisCoreState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    EXECUTING
}

@Composable
fun JarvisCoreOrb(
    coreState: JarvisCoreState,
    modifier: Modifier = Modifier
) {
    val stateColor = when (coreState) {
        JarvisCoreState.IDLE -> Color(0xFF00E5FF)
        JarvisCoreState.LISTENING -> Color(0xFF00FFA3)
        JarvisCoreState.THINKING -> Color(0xFF38BDF8)
        JarvisCoreState.SPEAKING -> Color(0xFF00F0FF)
        JarvisCoreState.EXECUTING -> Color(0xFFFFB703)
    }
    val deepBlue = Color(0xFF0066FF)

    val speedMultiplier = when (coreState) {
        JarvisCoreState.IDLE -> 1.0f
        JarvisCoreState.LISTENING -> 2.4f
        JarvisCoreState.THINKING -> 3.5f
        JarvisCoreState.SPEAKING -> 2.0f
        JarvisCoreState.EXECUTING -> 4.2f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "holo_core")

    val cwRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween((12000 / speedMultiplier).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cw_rot"
    )

    val ccwRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween((8500 / speedMultiplier).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ccw_rot"
    )

    val slowTickRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween((18000 / speedMultiplier).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tick_rot"
    )

    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = if (coreState == JarvisCoreState.IDLE) 1.0f else 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (coreState == JarvisCoreState.IDLE) 1500 else 550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h * 0.44f)
            val radius = (minOf(w, h * 0.85f)) / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stateColor.copy(alpha = 0.25f * pulseGlow),
                        deepBlue.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.15f
                ),
                center = center,
                radius = radius * 1.15f
            )

            rotate(cwRotation, pivot = center) {
                drawCircle(
                    color = stateColor.copy(alpha = 0.85f),
                    radius = radius * 0.94f,
                    center = center,
                    style = Stroke(
                        width = 4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(85f, 35f, 20f, 35f), 0f)
                    )
                )
                drawCircle(
                    color = deepBlue.copy(alpha = 0.9f),
                    radius = radius * 0.87f,
                    center = center,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 16f), 0f)
                    )
                )
            }

            rotate(ccwRotation, pivot = center) {
                drawCircle(
                    color = stateColor.copy(alpha = 0.70f),
                    radius = radius * 0.76f,
                    center = center,
                    style = Stroke(
                        width = 7.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }

            rotate(slowTickRotation, pivot = center) {
                val tickCount = 60
                for (i in 0 until tickCount) {
                    val angle = Math.toRadians(i * 6.0)
                    val innerR = radius * 0.62f
                    val outerR = radius * (if (i % 5 == 0) 0.68f else 0.65f)
                    drawLine(
                        color = stateColor.copy(alpha = if (i % 5 == 0) 0.9f else 0.45f),
                        start = Offset(
                            center.x + (innerR * cos(angle)).toFloat(),
                            center.y + (innerR * sin(angle)).toFloat()
                        ),
                        end = Offset(
                            center.x + (outerR * cos(angle)).toFloat(),
                            center.y + (outerR * sin(angle)).toFloat()
                        ),
                        strokeWidth = if (i % 5 == 0) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            drawCircle(
                color = stateColor.copy(alpha = 0.22f * pulseGlow),
                radius = radius * 0.50f,
                center = center
            )
            drawCircle(
                color = stateColor,
                radius = radius * 0.48f,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = radius * 0.44f,
                center = center,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(60f, 30f), 0f)
                )
            )

            val baseCenterY = h * 0.91f
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(stateColor.copy(alpha = 0.8f), Color.Transparent),
                    startY = center.y + radius * 0.92f,
                    endY = baseCenterY
                ),
                start = Offset(center.x, center.y + radius * 0.92f),
                end = Offset(center.x, baseCenterY),
                strokeWidth = 3.dp.toPx()
            )
            for (ringIdx in 1..3) {
                val rx = radius * (0.45f + ringIdx * 0.16f)
                val ry = rx * 0.22f
                drawOval(
                    color = stateColor.copy(alpha = 0.55f / ringIdx),
                    topLeft = Offset(center.x - rx, baseCenterY - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = "J.A.R.V.I.S",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )
        }
    }
}

@Composable
fun JarvisHudDivider(
    statusLabel: String,
    stateColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val midY = h * 0.45f
            val path = Path().apply {
                moveTo(0f, h * 0.85f)
                lineTo(w * 0.14f, midY)
                lineTo(w * 0.34f, midY)
                moveTo(w * 0.66f, midY)
                lineTo(w * 0.86f, midY)
                lineTo(w, h * 0.85f)
            }
            drawPath(
                path = path,
                color = stateColor.copy(alpha = 0.65f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        Text(
            text = "—  $statusLabel  —",
            color = stateColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.5.sp
        )
    }
}

@Composable
fun JarvisSymmetricWaveform(
    isActive: Boolean,
    stateColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sym_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier.height(36.dp)) {
        val barCount = 45
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val halfIndex = barCount / 2f

        for (i in 0 until barCount) {
            val distFromCenter = abs(i - halfIndex) / halfIndex
            val envelope = (1f - distFromCenter) * (1f - distFromCenter)
            val waveFactor = if (isActive) {
                (sin(phase + i * 0.55f) * 0.5f + 0.5f)
            } else {
                0.35f + 0.15f * sin(i * 0.7f)
            }
            val barHeight = (envelope * waveFactor * size.height * 0.48f) + 2.dp.toPx()
            val x = i * spacing + spacing / 2f

            drawLine(
                color = stateColor.copy(alpha = (0.35f + envelope * 0.65f)),
                start = Offset(x, centerY - barHeight),
                end = Offset(x, centerY + barHeight),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
