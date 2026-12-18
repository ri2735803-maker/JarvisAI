package com.jarvis.ai.ui.screens.modules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.ai.data.local.JarvisPreferences
import com.jarvis.ai.voice.JarvisVoiceManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { JarvisPreferences(context) }
    val previewVoiceManager = remember { JarvisVoiceManager(context) }

    DisposableEffect(Unit) {
        onDispose {
            previewVoiceManager.release()
        }
    }

    var selectedLanguage by remember { mutableStateOf(preferences.getVoiceLanguage()) }
    var reducedAnimation by remember { mutableStateOf(preferences.isReducedAnimation()) }

    val cyanAccent = Color(0xFF00E5FF)
    val cardBackground = Color(0xFF0E1624)
    val screenBackground = Color(0xFF060B14)

    Scaffold(
        containerColor = screenBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Voice & Core Settings",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = cyanAccent
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = screenBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBackground),
                border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Voice Recognition Language",
                        style = MaterialTheme.typography.titleMedium,
                        color = cyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Select language for voice commands and replies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val languages = listOf(
                            "auto" to "Auto (BN+EN)",
                            "bn-BD" to "বাংলা (BD)",
                            "en-US" to "English (US)"
                        )
                        languages.forEach { (code, label) ->
                            val isSelected = selectedLanguage == code
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedLanguage = code
                                    preferences.saveVoiceLanguage(code)
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cyanAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = cyanAccent,
                                    containerColor = Color(0xFF162033),
                                    labelColor = Color(0xFFCBD5E1)
                                )
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = cardBackground),
                border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reduced Core Animation",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Lowers holographic ring motion to save battery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = reducedAnimation,
                        onCheckedChange = {
                            reducedAnimation = it
                            preferences.setReducedAnimation(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = cyanAccent,
                            uncheckedThumbColor = Color(0xFF94A3B8),
                            uncheckedTrackColor = Color(0xFF1E293B)
                        )
                    )
                }
            }

            Button(
                onClick = {
                    val sampleText = if (selectedLanguage == "bn-BD") {
                        "আসসালামু আলাইকুম স্যার, জার্ভিস ভয়েস সিস্টেম সম্পূর্ণ প্রস্তুত।"
                    } else {
                        "All voice systems are normal and ready for your command, Sir."
                    }
                    previewVoiceManager.speakResponse(
                        text = sampleText,
                        speechRate = preferences.getVoiceSpeed(),
                        pitch = preferences.getVoicePitch()
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = cyanAccent,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Test Voice"
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Test Voice",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
