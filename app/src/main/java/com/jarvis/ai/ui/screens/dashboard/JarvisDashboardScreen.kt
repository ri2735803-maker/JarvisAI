package com.jarvis.ai.ui.screens.dashboard

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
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
import com.jarvis.ai.system.JarvisSystemController
import com.jarvis.ai.voice.VoiceEngineState
import kotlinx.coroutines.launch

@Composable
fun JarvisDashboardScreen(
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val preferences = remember { JarvisPreferences(context) }
    val brainRepository = remember { GeminiBrainRepository(preferences) }
    val voiceManager = remember { JarvisVoiceManager(context) }

    val voiceState by voiceManager.voiceState.collectAsState()
    val isLiveSessionRunning by voiceManager.isLiveSessionRunning.collectAsState()
    val audioLevel by voiceManager.audioLevel.collectAsState()
    val errorMessage by voiceManager.errorMessage.collectAsState()

    var isThinking by remember { mutableStateOf(false) }
    var statusSubtitle by remember { mutableStateOf("TAP CORE FOR LIVE VOICE") }
    var currentSystemMode by remember { mutableStateOf("NORMAL") }
    var typedQuery by remember { mutableStateOf("") }

    val systemController = remember { JarvisSystemController(context) }
    val actionPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _: Map<String, Boolean> -> }

    LaunchedEffect(voiceManager) {
        voiceManager.onAudioCaptured = { wavBytes ->
            if (!isThinking) {
                scope.launch {
                    isThinking = true
                    statusSubtitle = "THINKING..."
                    val result = brainRepository.askJarvisAudio(wavBytes)
                    isThinking = false
                    result.onSuccess { reply ->
                        if (reply.contains("__STOP_VOICE__")) {
                            voiceManager.stopAllVoiceActivity(manualStop = true)
                            stopVoiceService(context)
                            statusSubtitle = "VOICE MUTED - TAP CORE TO RESUME"
                        } else if (reply.isNotBlank()) {
                            val showOnScreen = reply.contains("[SHOW_SCREEN]")
                            val rawNoScreen = reply.replace("[SHOW_SCREEN]", "").trim()
                            val actionRes = systemController.parseAndExecute(rawNoScreen)
                            val cleanReply = actionRes.cleanReply
                            if (actionRes.missingPermission != null) {
                                actionPermissionLauncher.launch(arrayOf(actionRes.missingPermission!!))
                            }
                            statusSubtitle = when {
                                actionRes.actionExecuted -> actionRes.statusMessage.uppercase()
                                showOnScreen -> cleanReply.take(160)
                                else -> "SPEAKING - SPEAK ANYTIME TO INTERRUPT"
                            }
                            voiceManager.speakResponse(
                                text = cleanReply,
                                speechRate = preferences.getVoiceSpeed(),
                                pitch = preferences.getVoicePitch()
                            )
                        } else {
                            statusSubtitle = "EMPTY AUDIO REPLY"
                            if (voiceManager.isLiveSessionRunning.value) {
                                voiceManager.startLiveConversation()
                            }
                        }
                    }.onFailure { err ->
                        val errMsg = err.message ?: "Audio connection error"
                        statusSubtitle = "ERR: $errMsg"
                        voiceManager.speakResponse(
                            text = "Sorry Sir, $errMsg",
                            speechRate = preferences.getVoiceSpeed(),
                            pitch = preferences.getVoicePitch()
                        )
                    }
                }
            }
        }
    }


    fun submitPromptToJarvis(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty()) return
        if (clean.lowercase().trimEnd('.','!','?') in setOf("silent","stop","mute","চুপ")) { voiceManager.stopAllVoiceActivity(manualStop = true); stopVoiceService(context); statusSubtitle = "VOICE MUTED — TAP CORE TO RESUME"; typedQuery = ""; return }
        if (isThinking) return
        scope.launch {
            isThinking = true
            val result = brainRepository.askJarvis(clean, includeContext = true)
            isThinking = false
            result.onSuccess { reply ->
                val showOnScreen = reply.contains("[SHOW_SCREEN]")
                    val actionRes = systemController.parseAndExecute(reply.replace("[SHOW_SCREEN]", "").trim())
                    statusSubtitle = if (actionRes.actionExecuted) actionRes.statusMessage.uppercase() else if (showOnScreen) actionRes.cleanReply.take(160) else actionRes.cleanReply.take(120)
                if (actionRes.missingPermission != null) {
                    actionPermissionLauncher.launch(arrayOf(actionRes.missingPermission!!))
                }
                voiceManager.speakResponse(
                    text = actionRes.cleanReply,
                    speechRate = preferences.getVoiceSpeed(),
                    pitch = preferences.getVoicePitch()
                )
            }.onFailure { err ->
                val fallback = err.message ?: "Unable to connect right now, Sir."
                voiceManager.speakResponse(
                    text = fallback,
                    speechRate = preferences.getVoiceSpeed(),
                    pitch = preferences.getVoicePitch()
                )
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceServiceIfNeeded(context)
            voiceManager.startLiveConversation(languageTag = preferences.getVoiceLanguage())
        } else {
            statusSubtitle = "MICROPHONE PERMISSION REQUIRED"
        }
    }

    LaunchedEffect(voiceState, isThinking, isLiveSessionRunning, errorMessage) {
        statusSubtitle = when {
            isThinking -> "THINKING..."
            voiceState == VoiceEngineState.LISTENING -> "LISTENING... TAP CORE TO STOP"
            voiceState == VoiceEngineState.PROCESSING -> "PROCESSING..."
            voiceState == VoiceEngineState.SPEAKING -> "SPEAKING... TAP CORE TO STOP"
            isLiveSessionRunning -> "LIVE ACTIVE • TAP CORE TO STOP"
            !errorMessage.isNullOrBlank() -> errorMessage!!.uppercase()
            else -> "TAP CORE FOR LIVE VOICE"
        }
    }

    DisposableEffect(Unit) {
        voiceManager.setOnFinalSpeechListener { spokenText ->
            submitPromptToJarvis(spokenText)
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
                    stopVoiceService(context)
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
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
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
                        stopVoiceService(context)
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
                        .size(285.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (isLiveSessionRunning || voiceState != VoiceEngineState.IDLE || isThinking) {
                                isThinking = false
                                voiceManager.stopAllVoiceActivity(manualStop = true)
                                stopVoiceService(context)
                            } else {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPermission) {
                                    startVoiceServiceIfNeeded(context)
                                    voiceManager.startLiveConversation(
                                        languageTag = preferences.getVoiceLanguage()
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
                    letterSpacing = 1.8.sp,
                    textAlign = TextAlign.Center
                )
            }

            Surface(
                color = Color(0xFF0A1426).copy(alpha = 0.92f),
                border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    OutlinedTextField(
                        value = typedQuery,
                        onValueChange = { typedQuery = it },
                        placeholder = {
                            Text(
                                text = "Message J.A.R.V.I.S...",
                                color = Color(0xFF64748B),
                                fontSize = 14.sp
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (typedQuery.isNotBlank()) {
                                    val query = typedQuery
                                    typedQuery = ""
                                    focusManager.clearFocus()
                                    submitPromptToJarvis(query)
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = cyanAccent
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (typedQuery.isNotBlank()) {
                                val query = typedQuery
                                typedQuery = ""
                                focusManager.clearFocus()
                                submitPromptToJarvis(query)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (typedQuery.isNotBlank()) cyanAccent else Color(0xFF475569)
                        )
                    }
                }
            }
        }
    }
}

private fun startVoiceServiceIfNeeded(context: Context) {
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

private fun stopVoiceService(context: Context) {
    try {
        val intent = Intent(context, JarvisVoiceForegroundService::class.java)
        context.stopService(intent)
    } catch (_: Exception) {
    }
}
