package com.jarvis.ai.ui.screens.modules

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val cyan = Color(0xFF00E5FF)
    val bgDark = Color(0xFF020712)
    val cardDark = Color(0xFF071324)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = cyan)
            }
            Text(
                text = "ABOUT JARVIS AI",
                color = cyan,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardDark, RoundedCornerShape(16.dp))
                    .border(1.dp, cyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_jarvis_logo),
                    contentDescription = "JARVIS Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .border(2.dp, cyan, CircleShape)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "J.A.R.V.I.S. AI",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Developed by MD Siyam Taj",
                    color = cyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Version 1.0.0 • Package: com.jarvis.ai",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardDark, RoundedCornerShape(16.dp))
                    .border(1.dp, cyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("SYSTEM ARCHITECTURE", color = cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = cyan.copy(alpha = 0.2f))
                InfoRow("Developer", "MD Siyam Taj")
                InfoRow("Target Hardware", "Redmi Note 14 5G (ARM64-v8a)")
                InfoRow("UI Engine", "Kotlin + Jetpack Compose HUD")
                InfoRow("Architecture", "Clean MVVM + Repository Pattern")
                InfoRow("AI Neural Core", "Google Gemini REST + Local Core")
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardDark, RoundedCornerShape(16.dp))
                    .border(1.dp, cyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("20-PHASE DEVELOPMENT ROADMAP", color = cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = cyan.copy(alpha = 0.2f))
                RoadmapLine("Phase 1–2: Foundation, Logo & 5-State HUD", "PASSED", Color(0xFF00FF66))
                RoadmapLine("Phase 3: Gemini Brain, Vault & Branding", "ACTIVE", cyan)
                RoadmapLine("Phase 4: Real Voice System (STT/TTS)", "NEXT", Color(0xFFFFB703))
                RoadmapLine("Phase 5–7: Phone Control, Permissions & Memory", "QUEUED", Color.Gray)
                RoadmapLine("Phase 8–14: Vision, Translator, Study & Files", "QUEUED", Color.Gray)
                RoadmapLine("Phase 15–20: SOS, Web Search, HUD & Diagnostics", "QUEUED", Color.Gray)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color.Gray, fontSize = 12.sp)
        Text(text = value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RoadmapLine(phase: String, status: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = phase, color = Color.LightGray, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = status, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
