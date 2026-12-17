package com.jarvis.ai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.ui.theme.JarvisAccentTheme
import com.jarvis.ai.ui.theme.JarvisColors

enum class JarvisCoreState(val statusLabel: String) {
    IDLE("SYSTEM STANDBY"),
    LISTENING("ALREADY LISTENING"),
    THINKING("PROCESSING QUERY"),
    SPEAKING("VOCALIZING RESPONSE"),
    SCANNING("ENVIRONMENT SCAN"),
    EXECUTING("EXECUTING PROTOCOL"),
    RESTING("REST MODE ACTIVE")
}

@Composable
fun AnimatedJarvisCore(
    coreState: JarvisCoreState,
    accentTheme: JarvisAccentTheme = JarvisAccentTheme.CYAN_HUD,
    reducedAnimations: Boolean = false,
    coreSize: Dp = 250.dp,
    onCoreClick: () -> Unit = {}
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_core")
    val speedMultiplier = when (coreState) {
        JarvisCoreState.RESTING -> 0.2f
        JarvisCoreState.THINKING, JarvisCoreState.EXECUTING -> 2.2f
        JarvisCoreState.LISTENING, JarvisCoreState.SPEAKING -> 1.5f
        else -> 1.0f
    }

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedAnimations) 0f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (14000 / speedMultiplier).toInt().coerceAtLeast(2500),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = if (reducedAnimations) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (10000 / speedMultiplier).toInt().coerceAtLeast(2000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rotation"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (reducedAnimations || coreState == JarvisCoreState.RESTING) 0.98f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val primaryColor = if (coreState == JarvisCoreState.RESTING) {
        accentTheme.primaryCyan.copy(alpha = 0.45f)
    } else {
        accentTheme.primaryCyan
    }

    val secondaryColor = if (coreState == JarvisCoreState.RESTING) {
        accentTheme.secondaryBlue.copy(alpha = 0.35f)
    } else {
        accentTheme.secondaryBlue
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(coreSize)
                .clip(CircleShape)
                .clickable { onCoreClick() },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.22f * pulseScale),
                            secondaryColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )

                rotate(degrees = outerRotation, pivot = center) {
                    val outerArcRadius = maxRadius * 0.86f
                    val arcStroke = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    val arcTopLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius)
                    val arcSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
                    drawArc(primaryColor, 200f, 105f, false, arcTopLeft, arcSize, style = arcStroke)
                    drawArc(primaryColor, 20f, 105f, false, arcTopLeft, arcSize, style = arcStroke)
                }

                rotate(degrees = innerRotation, pivot = center) {
                    val dashedRadius = maxRadius * 0.72f
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    val dashedStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dashEffect)
                    val dashTopLeft = Offset(center.x - dashedRadius, center.y - dashedRadius)
                    val dashSize = Size(dashedRadius * 2f, dashedRadius * 2f)
                    drawArc(secondaryColor, 195f, 125f, false, dashTopLeft, dashSize, style = dashedStroke)
                    drawArc(secondaryColor, 15f, 125f, false, dashTopLeft, dashSize, style = dashedStroke)
                }

                val haloRadius = maxRadius * 0.54f * pulseScale
                drawCircle(primaryColor.copy(alpha = 0.14f), haloRadius, center)
                drawCircle(primaryColor.copy(alpha = 0.45f), haloRadius, center, style = Stroke(width = 1.4.dp.toPx()))

                val sphereRadius = maxRadius * 0.36f * pulseScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentTheme.coreCenterLight, accentTheme.coreCenterDeep),
                        center = Offset(center.x, center.y - sphereRadius * 0.2f),
                        radius = sphereRadius * 1.15f
                    ),
                    radius = sphereRadius,
                    center = center
                )
            }

            Text(
                text = "J A R V I S",
                color = JarvisColors.DeepSpaceBg,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = coreState.statusLabel,
            color = primaryColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 3.sp
        )
    }
}

@Composable
fun VoiceWaveformIndicator(
    isActive: Boolean,
    accentColor: Color,
    reducedAnimations: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val barMultipliers = listOf(0.4f, 0.8f, 1.0f, 0.6f, 0.9f, 0.5f, 0.75f)

    Row(
        modifier = Modifier.height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        barMultipliers.forEachIndexed { index, maxRatio ->
            val animatedHeight by transition.animateFloat(
                initialValue = 0.2f,
                targetValue = if (isActive && !reducedAnimations) maxRatio else 0.22f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 320 + (index * 70), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$index"
            )

            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((26 * animatedHeight).dp.coerceAtLeast(4.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isActive) accentColor else accentColor.copy(alpha = 0.3f))
            )
        }
    }
}

@Composable
fun HudStatusPill(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = JarvisColors.PanelSurface,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column {
                Text(text = label, color = JarvisColors.TextSecondary, fontSize = 10.sp)
                Text(text = value, color = JarvisColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
