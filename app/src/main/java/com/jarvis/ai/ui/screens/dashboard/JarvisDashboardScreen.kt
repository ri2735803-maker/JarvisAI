package com.jarvis.ai.ui.screens.dashboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.ai.core.UniversalDeviceProfile
import com.jarvis.ai.data.local.JarvisPreferences
import com.jarvis.ai.data.remote.GeminiBrainRepository
import com.jarvis.ai.service.JarvisVoiceForegroundService
import com.jarvis.ai.ui.components.JarvisCoreOrb
import com.jarvis.ai.ui.components.JarvisCoreState
import com.jarvis.ai.ui.navigation.JarvisDrawerContent
import com.jarvis.ai.voice.JarvisVoiceManager
import com.jarvis.ai.voice.VoiceEngineState
import kotlinx.coroutines.launch

@Composable
fun JarvisDashboardScreen(
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val preferences = remember { JarvisPreferences(context) }
    val brainRepository = remember { GeminiBrainRepository(preferences) }
    val voiceManager = remember { JarvisVoiceManager(context) }

    val voiceState by voiceManager.voiceState.collectAsState()
    val audioLevel by voiceManager.audioLevel.collectAsState()
    val partialTranscript by voiceManager.partialTranscript.collectAsState()
    val errorMessage by voiceManager.errorMessage.collectAsState()

    var isThinking by remember { mutableStateOf(false) }
    var statusSubtitle by remember { mutableStateOf("TAP CORE TO SPEAK") }
    var liveCaption by remember { mutableStateOf("Ready for your command, Sir.") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceServiceIfNeeded(context)
            voiceManager.startListening(
                languageTag = preferences.getVoiceLanguage(),
                continuous = true
            )
        } else {
            statusSubtitle = "MICROPHONE PERMISSION DENIED"
            liveCaption = "Please allow microphone permission to talk with JARVIS."
        }
    }

    var currentSystemMode by remember { mutableStateOf("NORMAL") }

    LaunchedEffect(voiceState, isThinking, errorMessage) {
        statusSubtitle = when {
            isThinking -> "PROCESSING NEURAL RESPONSE..."
            voiceState == VoiceEngineState.LISTENING -> "LISTENING... SPEAK NOW"
            voiceState == VoiceEngineState.PROCESSING -> "ANALYZING VOICE..."
            voiceState == VoiceEngineState.SPEAKING -> "SPEAKING (TAP TO INTERRUPT)"
            !errorMessage.isNullOrBlank() -> errorMessage!!.uppercase()
            else -> "TAP CORE TO SPEAK"
        }
    }

    LaunchedEffect(partialTranscript) {
        if (partialTranscript.isNotBlank()) {
            liveCaption = partialTranscript
        }
    }

    DisposableEffect(Unit) {
        voiceManager.setOnFinalSpeechListener { spokenText ->
            liveCaption = "You: $spokenText"
            scope.launch {
                isThinking = true
                val result = brainRepository.askJarvis(spokenText, includeContext = true)
                isThinking = false
                result.onSuccess { reply ->
                    liveCaption = reply
                    voiceManager.speakResponse(
                        text = reply,
                        speechRate = preferences.getVoiceSpeed(),
                        pitch = preferences.getVoicePitch()
                    )
                }.onFailure { err ->
                    val fallback = err.message ?: "Unable to process request right now, Sir."
                    liveCaption = fallback
                    voiceManager.speakResponse(
                        text = fallback,
                        speechRate = preferences.getVoiceSpeed(),
                        pitch = preferences.getVoicePitch()
                    )
                }
            }
        }
        onDispose {
            voiceManager.release()
            stopVoiceService(context)
        }
    }

    val coreState = when {
        isThinking || voiceState == VoiceEngineState.PROCESSING -> JarvisCoreState.THINKING
        voiceState == VoiceEngineState.LISTENING -> JarvisCoreState.LISTENING
        voiceState == VoiceEngineState.SPEAKING -> JarvisCoreState.SPEAKING
        else -> JarvisCoreState.IDLE
    }

    val cyanAccent = Color(0xFF00E5FF)

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            JarvisDrawerContent(
                currentSystemMode = currentSystemMode,
                onSystemModeChange = { mode -> currentSystemMode = mode },
                onSelectRoute = { route ->
                    scope.launch { drawerState.close() }
                    voiceManager.stopAllVoiceActivity(manualStop = true)
                    onNavigate(route)
                }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF030712),
                            Color(0xFF060E1F),
                            Color(0xFF020617)
                        )
                    )
                )
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scope.launch { drawerState.open() } }
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Open Menu",
                        tint = cyanAccent
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "J.A.R.V.I.S.",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        text = "MODE: $currentSystemMode",
                        color = cyanAccent.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp
                    )
                }

                IconButton(
                    onClick = {
                        voiceManager.stopAllVoiceActivity(manualStop = true)
                        onNavigate("voice_settings")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Voice Settings",
                        tint = cyanAccent
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(290.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (voiceState != VoiceEngineState.IDLE || isThinking) {
                                isThinking = false
                                voiceManager.stopAllVoiceActivity(manualStop = true)
                                stopVoiceService(context)
                                statusSubtitle = "VOICE STOPPED • TAP TO SPEAK"
                            } else {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPermission) {
                                    startVoiceServiceIfNeeded(context)
                                    voiceManager.startListening(
                                        languageTag = preferences.getVoiceLanguage(),
                                        continuous = true
                                    )
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                ) {
                    JarvisCoreOrb(
                        coreState = coreState,
                        audioLevel = audioLevel,
                        reducedAnimation = preferences.isReducedAnimation() || UniversalDeviceProfile.shouldReduceAnimationsByDefault(context),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = statusSubtitle,
                    color = cyanAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = Color(0xFF0B1426).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = liveCaption,
                        color = Color(0xFFE2E8F0),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

private fun startVoiceServiceIfNeeded(context: android.content.Context) {
    try {
        val intent = Intent(context, JarvisVoiceForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    } catch (_: Exception) {
    }
}

private fun stopVoiceService(context: android.content.Context) {
    try {
        val intent = Intent(context, JarvisVoiceForegroundService::class.java)
        context.stopService(intent)
    } catch (_: Exception) {
    }
}
