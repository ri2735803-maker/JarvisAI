package com.jarvis.ai.ui.screens.splash

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import kotlinx.coroutines.delay

@Composable
fun JarvisSplashScreen(
    onBootComplete: () -> Unit
) {
    val primaryColor = Color(0xFF00E5FF)
    val bgColor = Color(0xFF02060D)

    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("INITIALIZING NEURAL CORE...") }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_logo")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splash_ring"
    )
    val logoPulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_pulse"
    )

    LaunchedEffect(Unit) {
        val steps = listOf(
            0.25f to "LOADING HOLOGRAPHIC HUD...",
            0.55f to "CALIBRATING VOICE SYNTHESIS...",
            0.85f to "VERIFYING SECURITY PROTOCOLS...",
            1.00f to "ALL SYSTEMS ONLINE"
        )
        for ((target, message) in steps) {
            statusText = message
            while (progress < target) {
                progress = (progress + 0.05f).coerceAtMost(target)
                delay(40)
            }
            delay(160)
        }
        delay(220)
        onBootComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.30f),
                                Color.Transparent
                            ),
                            radius = radius
                        ),
                        radius = radius
                    )
                    rotate(ringRotation) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.65f),
                            radius = radius * 0.96f,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 16f), 0f)
                            )
                        )
                    }
                }

                Image(
                    painter = painterResource(id = R.drawable.ic_jarvis_logo),
                    contentDescription = "JARVIS Official Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(196.dp)
                        .scale(logoPulse)
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = statusText,
                color = primaryColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.8.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { progress },
                color = primaryColor,
                trackColor = primaryColor.copy(alpha = 0.18f),
                modifier = Modifier.fillMaxWidth(0.75f)
            )
        }
    }
}
