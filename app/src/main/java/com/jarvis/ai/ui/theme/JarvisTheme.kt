package com.jarvis.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class JarvisAccentTheme(
    val displayName: String,
    val primaryCyan: Color,
    val secondaryBlue: Color,
    val coreCenterLight: Color,
    val coreCenterDeep: Color
) {
    CYAN_HUD(
        displayName = "Holographic Cyan",
        primaryCyan = Color(0xFF00F0FF),
        secondaryBlue = Color(0xFF0077FF),
        coreCenterLight = Color(0xFF00D4FF),
        coreCenterDeep = Color(0xFF0055FF)
    ),
    COBALT_CORE(
        displayName = "Cobalt Arc",
        primaryCyan = Color(0xFF38BDF8),
        secondaryBlue = Color(0xFF2563EB),
        coreCenterLight = Color(0xFF60A5FA),
        coreCenterDeep = Color(0xFF1D4ED8)
    ),
    EMERALD_SUIT(
        displayName = "Tactical Emerald",
        primaryCyan = Color(0xFF00FFA3),
        secondaryBlue = Color(0xFF009966),
        coreCenterLight = Color(0xFF34D399),
        coreCenterDeep = Color(0xFF059669)
    ),
    SOLAR_AMBER(
        displayName = "Amber Protocol",
        primaryCyan = Color(0xFFFFB703),
        secondaryBlue = Color(0xFFFB8500),
        coreCenterLight = Color(0xFFFBBF24),
        coreCenterDeep = Color(0xFFD97706)
    )
}

object JarvisColors {
    val DeepSpaceBg = Color(0xFF03080F)
    val PanelSurface = Color(0xFF081220)
    val PanelElevated = Color(0xFF0D1B2E)
    val TextPrimary = Color(0xFFE6F7FF)
    val TextSecondary = Color(0xFF7FA8C9)
    val StatusOnline = Color(0xFF00E676)
    val StatusWarning = Color(0xFFFFAB00)
    val StatusError = Color(0xFFFF5252)
}

@Composable
fun JarvisTheme(
    accentTheme: JarvisAccentTheme = JarvisAccentTheme.CYAN_HUD,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentTheme.primaryCyan,
        secondary = accentTheme.secondaryBlue,
        background = JarvisColors.DeepSpaceBg,
        surface = JarvisColors.PanelSurface,
        surfaceVariant = JarvisColors.PanelElevated,
        onPrimary = JarvisColors.DeepSpaceBg,
        onSecondary = Color.White,
        onBackground = JarvisColors.TextPrimary,
        onSurface = JarvisColors.TextPrimary,
        error = JarvisColors.StatusError
    )

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
