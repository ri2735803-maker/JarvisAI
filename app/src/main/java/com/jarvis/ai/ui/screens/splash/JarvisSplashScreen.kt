package com.jarvis.ai.ui.screens.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.ui.components.JarvisCoreOrb
import kotlinx.coroutines.delay

@Composable
fun JarvisSplashScreen(
    onBootComplete: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.background

    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("INITIALIZING NEURAL INTERFACE...") }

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
                delay(45)
            }
            delay(180)
        }
        delay(250)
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
            JarvisCoreOrb(
                isListening = false,
                isSpeaking = true,
                modifier = Modifier.size(180.dp)
            )
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "J.A.R.V.I.S. AI",
                color = primaryColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusText,
                color = Color.LightGray,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = primaryColor,
                trackColor = primaryColor.copy(alpha = 0.2f)
            )
        }
    }
}
