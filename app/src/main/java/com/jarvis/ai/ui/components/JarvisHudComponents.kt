package com.jarvis.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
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
    audioLevel: Float = 0f,
    reducedAnimation: Boolean = false,
    modifier: Modifier = Modifier
) {
    val stateColor = when (coreState) {
        JarvisCoreState.IDLE -> Color(0xFF00E5FF)
        JarvisCoreState.LISTENING -> Color(0xFF00FFA3)
        JarvisCoreState.THINKING -> Color(0xFF38BDF8)
        JarvisCoreState.SPEAKING -> Color(0xFF00F0FF)
        JarvisCoreState.EXECUTING -> Color(0xFFFFB703)
    }
    val goldAccent = Color(0xFFFFD166)
    val deepBlue = Color(0xFF0055FF)

    val speedFactor = when {
        reducedAnimation -> 0.35f
        coreState == JarvisCoreState.IDLE -> 1.0f
        coreState == JarvisCoreState.LISTENING -> 2.2f
        coreState == JarvisCoreState.THINKING -> 3.6f
        coreState == JarvisCoreState.SPEAKING -> 2.0f
        else -> 4.0f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_holo_core")

    val cwRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween((14000 / speedFactor).toInt().coerceAtLeast(1500), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cw_ring"
    )

    val ccwRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween((9500 / speedFactor).toInt().coerceAtLeast(1200), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ccw_ring"
    )

    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(110),
        label = "audio_level"
    )

    val idlePulse by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (reducedAnimation) 2600 else 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_pulse"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h * 0.45f)
            val radius = (minOf(w, h * 0.86f)) / 2f
            val dynamicGlow = idlePulse + (smoothAudio * 0.22f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stateColor.copy(alpha = 0.28f * dynamicGlow),
                        deepBlue.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.18f
                ),
                center = center,
                radius = radius * 1.18f
            )

            rotate(cwRotation, pivot = center) {
                drawCircle(
                    color = stateColor.copy(alpha = 0.90f),
                    radius = radius * 0.95f,
                    center = center,
                    style = Stroke(
                        width = 4.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(95f, 32f, 24f, 32f), 0f)
                    )
                )
                drawArc(
                    color = goldAccent.copy(alpha = 0.90f),
                    startAngle = 140f,
                    sweepAngle = 75f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.72f, center.y - radius * 0.72f),
                    size = Size(radius * 1.44f, radius * 1.44f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                for (dotIdx in -2..2) {
                    val deg = -90.0 + (dotIdx * 12.0)
                    val rad = Math.toRadians(deg)
                    val dx = center.x + (radius * 0.73f * cos(rad)).toFloat()
                    val dy = center.y + (radius * 0.73f * sin(rad)).toFloat()
                    drawCircle(
                        color = goldAccent,
                        radius = 2.5.dp.toPx(),
                        center = Offset(dx, dy)
                    )
                }
            }

            rotate(ccwRotation, pivot = center) {
                drawCircle(
                    color = stateColor.copy(alpha = 0.65f),
                    radius = radius * 0.80f,
                    center = center,
                    style = Stroke(
                        width = 9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f)
                    )
                )
                val tickCount = 60
                for (i in 0 until tickCount) {
                    val angle = Math.toRadians(i * 6.0)
                    val innerR = radius * 0.61f
                    val outerR = radius * (if (i % 5 == 0) 0.67f else 0.64f)
                    drawLine(
                        color = stateColor.copy(alpha = if (i % 5 == 0) 0.95f else 0.45f),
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

            val innerRingScale = 1f + (smoothAudio * 0.08f)
            drawCircle(
                color = stateColor.copy(alpha = 0.22f * dynamicGlow),
                radius = radius * 0.52f * innerRingScale,
                center = center
            )
            drawCircle(
                color = stateColor,
                radius = radius * 0.49f * innerRingScale,
                center = center,
                style = Stroke(width = 3.5.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = radius * 0.45f,
                center = center,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(70f, 35f), 0f)
                )
            )

            val baseCenterY = h * 0.92f
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(stateColor.copy(alpha = 0.85f), Color.Transparent),
                    startY = center.y + radius * 0.94f,
                    endY = baseCenterY
                ),
                start = Offset(center.x, center.y + radius * 0.94f),
                end = Offset(center.x, baseCenterY),
                strokeWidth = 3.dp.toPx()
            )
            for (ringIdx in 1..3) {
                val rx = radius * (0.46f + ringIdx * 0.16f)
                val ry = rx * 0.22f
                drawOval(
                    color = stateColor.copy(alpha = 0.55f / ringIdx),
                    topLeft = Offset(center.x - rx, baseCenterY - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                    text = "JARVIS",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.5.sp,
                    style = TextStyle(
                        shadow = Shadow(
                            color = stateColor.copy(alpha = 0.75f),
                            offset = Offset(0f, 0f),
                            blurRadius = 14f
                        )
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    stateColor.copy(alpha = 0.8f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (coreState == JarvisCoreState.IDLE) "TAP TO SPEAK" else coreState.name,
                color = stateColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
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
    audioLevel: Float = 0f,
    stateColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sym_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier.height(36.dp)) {
        val barCount = 45
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val halfIndex = barCount / 2f
        val energy = if (isActive) (0.45f + audioLevel.coerceIn(0f, 1f) * 0.55f) else 0.25f

        for (i in 0 until barCount) {
            val distFromCenter = abs(i - halfIndex) / halfIndex
            val envelope = (1f - distFromCenter) * (1f - distFromCenter)
            val waveFactor = if (isActive) {
                (sin(phase + i * 0.55f) * 0.5f + 0.5f) * energy
            } else {
                0.22f + 0.10f * sin(i * 0.7f)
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
