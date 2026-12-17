package com.jarvis.ai.ui.screens.splash

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.ui.components.AnimatedJarvisCore
import com.jarvis.ai.ui.components.JarvisCoreState
import com.jarvis.ai.ui.theme.JarvisAccentTheme
import com.jarvis.ai.ui.theme.JarvisColors
import kotlinx.coroutines.delay

@Composable
fun JarvisSplashScreen(
    accentTheme: JarvisAccentTheme,
    reducedAnimations: Boolean,
    onBootComplete: () -> Unit
) {
    var targetProgress by remember { mutableFloatStateOf(0.15f) }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (reducedAnimations) 200 else 1600),
        label = "boot_progress"
    )

    val fadeAlpha by animateFloatAsState(
        targetValue = if (targetProgress > 0.2f) 1f else 0.3f,
        animationSpec = tween(durationMillis = 800),
        label = "splash_fade"
    )

    LaunchedEffect(Unit) {
        delay(200)
        targetProgress = 1.0f
        delay(if (reducedAnimations) 700 else 1900)
        onBootComplete()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.DeepSpaceBg)
            .padding(32.dp)
            .alpha(fadeAlpha),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedJarvisCore(
            coreState = JarvisCoreState.EXECUTING,
            accentTheme = accentTheme,
            reducedAnimations = reducedAnimations,
            coreSize = 230.dp
        )

        Spacer(modifier = Modifier.height(36.dp))

        Text(
            text = "INITIALIZING NEURAL INTERFACE, SIR",
            color = accentTheme.primaryCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        LinearProgressIndicator(
            progress = { animatedProgress },
            color = accentTheme.primaryCyan,
            trackColor = JarvisColors.PanelElevated
        )
    }
}
