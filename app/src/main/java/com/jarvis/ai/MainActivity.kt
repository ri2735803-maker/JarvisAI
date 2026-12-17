package com.jarvis.ai

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisPhaseOneScreen()
        }
    }
}

@Composable
fun JarvisPhaseOneScreen() {
    val bgDark = Color(0xFF050B14)
    val cardDark = Color(0xFF0B1626)
    val cyanGlow = Color(0xFF00E5FF)
    val blueAccent = Color(0xFF0088CC)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(cyanGlow.copy(alpha = 0.35f), Color.Transparent)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    color = cardDark,
                    border = BorderStroke(2.dp, cyanGlow)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "J",
                            color = cyanGlow,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "JARVIS AI",
                color = cyanGlow,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )

            Text(
                text = "SYSTEM FOUNDATION ONLINE, SIR",
                color = blueAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardDark),
                border = BorderStroke(1.dp, cyanGlow.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    StatusRow("Build Phase", "Phase 1 - Foundation Verified")
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = cyanGlow.copy(alpha = 0.15f)
                    )
                    StatusRow("Device Model", "${Build.MANUFACTURER} ${Build.MODEL}")
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = cyanGlow.copy(alpha = 0.15f)
                    )
                    StatusRow("CPU Architecture", Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM64")
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = cyanGlow.copy(alpha = 0.15f)
                    )
                    StatusRow("Android OS", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = cyanGlow.copy(alpha = 0.15f)
                    )
                    StatusRow("Operating Mode", "DEMO MODE (Ready)")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Core Gradle pipeline, Kotlin 2.0, and Jetpack Compose verified on your device.",
                color = Color(0xFF90A4AE),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFF80DEEA),
            fontSize = 13.sp
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
