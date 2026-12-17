package com.jarvis.ai.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import com.jarvis.ai.ui.components.JarvisCoreOrb
import com.jarvis.ai.ui.components.JarvisCoreState
import com.jarvis.ai.ui.components.JarvisHudDivider
import com.jarvis.ai.ui.components.JarvisSymmetricWaveform
import com.jarvis.ai.ui.navigation.JarvisDrawerContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun JarvisDashboardScreen(
    onNavigate: (String) -> Unit
) {
    val cyan = Color(0xFF00E5FF)
    val bgTop = Color(0xFF020712)
    val bgMid = Color(0xFF041022)
    val bgBot = Color(0xFF01040A)

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var systemMode by remember { mutableStateOf("ONLINE") }
    var coreState by remember { mutableStateOf(JarvisCoreState.IDLE) }
    var commandInput by remember { mutableStateOf("") }
    var assistantSubtitle by remember { mutableStateOf("How may I assist you today, Sir?") }

    LaunchedEffect(coreState) {
        if (coreState == JarvisCoreState.THINKING) {
            delay(1400)
            coreState = JarvisCoreState.SPEAKING
        } else if (coreState == JarvisCoreState.SPEAKING) {
            delay(2800)
            coreState = JarvisCoreState.IDLE
        } else if (coreState == JarvisCoreState.EXECUTING) {
            delay(1800)
            coreState = JarvisCoreState.IDLE
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            JarvisDrawerContent(
                currentSystemMode = systemMode,
                onSystemModeChange = { newMode ->
                    systemMode = newMode
                    assistantSubtitle = "System switched to $newMode MODE, Sir."
                },
                onSelectRoute = { route ->
                    scope.launch { drawerState.close() }
                    onNavigate(route)
                }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgMid, bgBot)))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cyan.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w / 2f, 0f),
                        radius = w * 0.8f
                    ),
                    center = Offset(w / 2f, 0f),
                    radius = w * 0.8f
                )
                val traceColor = cyan.copy(alpha = 0.14f)
                drawLine(traceColor, Offset(w * 0.08f, h * 0.14f), Offset(w * 0.08f, h * 0.42f), 1.5.dp.toPx())
                drawLine(traceColor, Offset(w * 0.08f, h * 0.42f), Offset(w * 0.16f, h * 0.48f), 1.5.dp.toPx())
                drawLine(traceColor, Offset(w * 0.92f, h * 0.14f), Offset(w * 0.92f, h * 0.42f), 1.5.dp.toPx())
                drawLine(traceColor, Offset(w * 0.92f, h * 0.42f), Offset(w * 0.84f, h * 0.48f), 1.5.dp.toPx())
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open Drawer",
                                tint = cyan,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Image(
                            painter = painterResource(id = R.drawable.ic_jarvis_logo),
                            contentDescription = "JARVIS Badge",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.dp, cyan.copy(alpha = 0.8f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "J.A.R.V.I.S. AI",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.8.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00FF66))
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "$systemMode • DEMO MODE",
                                    color = Color(0xFF00FF66),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onNavigate("notifications") }) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = cyan
                            )
                        }
                        IconButton(onClick = { onNavigate("settings") }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = cyan
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    JarvisCoreOrb(
                        coreState = coreState,
                        modifier = Modifier
                            .size(310.dp)
                            .clickable {
                                coreState = when (coreState) {
                                    JarvisCoreState.IDLE -> JarvisCoreState.LISTENING
                                    JarvisCoreState.LISTENING -> JarvisCoreState.THINKING
                                    JarvisCoreState.THINKING -> JarvisCoreState.SPEAKING
                                    JarvisCoreState.SPEAKING -> JarvisCoreState.EXECUTING
                                    JarvisCoreState.EXECUTING -> JarvisCoreState.IDLE
                                }
                            }
                    )
                }

                val stateAccent = when (coreState) {
                    JarvisCoreState.IDLE -> cyan
                    JarvisCoreState.LISTENING -> Color(0xFF00FFA3)
                    JarvisCoreState.THINKING -> Color(0xFF38BDF8)
                    JarvisCoreState.SPEAKING -> Color(0xFF00F0FF)
                    JarvisCoreState.EXECUTING -> Color(0xFFFFB703)
                }

                JarvisHudDivider(
                    statusLabel = coreState.name,
                    stateColor = stateAccent,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = assistantSubtitle,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                JarvisSymmetricWaveform(
                    isActive = coreState != JarvisCoreState.IDLE,
                    stateColor = stateAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF061629))
                            .border(
                                2.dp,
                                if (coreState == JarvisCoreState.LISTENING) Color(0xFF00FFA3) else cyan,
                                CircleShape
                            )
                            .clickable {
                                if (coreState == JarvisCoreState.LISTENING) {
                                    coreState = JarvisCoreState.IDLE
                                    assistantSubtitle = "Voice capture paused, Sir."
                                } else {
                                    coreState = JarvisCoreState.LISTENING
                                    assistantSubtitle = "Listening for your command, Sir..."
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (coreState == JarvisCoreState.LISTENING) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Microphone",
                            tint = if (coreState == JarvisCoreState.LISTENING) Color(0xFF00FFA3) else cyan,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        placeholder = {
                            Text(
                                text = "Command JARVIS...",
                                color = Color.Gray,
                                fontSize = 14.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cyan,
                            unfocusedBorderColor = cyan.copy(alpha = 0.55f),
                            focusedContainerColor = Color(0xFF040D1A).copy(alpha = 0.85f),
                            unfocusedContainerColor = Color(0xFF040D1A).copy(alpha = 0.75f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = cyan
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF061629))
                            .border(1.5.dp, cyan, CircleShape)
                            .clickable {
                                val cmd = commandInput.trim()
                                if (cmd.isNotEmpty()) {
                                    assistantSubtitle = "Processing \"$cmd\" — Full AI Engine connects in Phase 3."
                                    commandInput = ""
                                    coreState = JarvisCoreState.THINKING
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = cyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgMid, bgBot)))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cyan.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w / 2f, 0f),
                        radius = w * 0.8f
                    ),
                    center = Offset(w / 2f, 0f),
                    radius = w * 0.8f
                )
                val traceColor = cyan.copy(alpha = 0.14f)
                drawLine(traceColor, Offset(w * 0.08f, h * 0.14f), Offset(w * 0.08f, h * 0.42f), 1.5.dp.toPx())
                drawLine(traceColor, Offset(w * 0.08f, h * 0.42f), Offset(w * 0.16f, h * 0.48f), 1.5.dp.toPx())
                drawLine(traceColor, Offset(w * 0.92f, h * 0.14f), Offset(w * 0.92f, h * 0.42f), 1.5.dp.toPx())
                drawLine(traceColor, Offset(w * 0.92f, h * 0.42f), Offset(w * 0.84f, h * 0.48f), 1.5.dp.toPx())
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open Drawer",
                                tint = cyan,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Image(
                            painter = painterResource(id = R.drawable.ic_jarvis_logo),
                            contentDescription = "JARVIS Badge",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.dp, cyan.copy(alpha = 0.8f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "J.A.R.V.I.S. AI",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.8.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00FF66))
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (prefs.hasApiKey()) "$systemMode • GEMINI ACTIVE" else "$systemMode • LOCAL CORE",
                                    color = Color(0xFF00FF66),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onNavigate("notifications") }) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = cyan
                            )
                        }
                        IconButton(onClick = { onNavigate("settings") }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = cyan
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    JarvisCoreOrb(
                        coreState = coreState,
                        modifier = Modifier
                            .size(310.dp)
                            .clickable {
                                coreState = when (coreState) {
                                    JarvisCoreState.IDLE -> JarvisCoreState.LISTENING
                                    JarvisCoreState.LISTENING -> JarvisCoreState.THINKING
                                    JarvisCoreState.THINKING -> JarvisCoreState.SPEAKING
                                    JarvisCoreState.SPEAKING -> JarvisCoreState.EXECUTING
                                    JarvisCoreState.EXECUTING -> JarvisCoreState.IDLE
                                }
                            }
                    )
                }

                val stateAccent = when (coreState) {
                    JarvisCoreState.IDLE -> cyan
                    JarvisCoreState.LISTENING -> Color(0xFF00FFA3)
                    JarvisCoreState.THINKING -> Color(0xFF38BDF8)
                    JarvisCoreState.SPEAKING -> Color(0xFF00F0FF)
                    JarvisCoreState.EXECUTING -> Color(0xFFFFB703)
                }

                JarvisHudDivider(
                    statusLabel = coreState.name,
                    stateColor = stateAccent,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 24.dp)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = assistantSubtitle,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                JarvisSymmetricWaveform(
                    isActive = coreState != JarvisCoreState.IDLE,
                    stateColor = stateAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF061629))
                            .border(
                                2.dp,
                                if (coreState == JarvisCoreState.LISTENING) Color(0xFF00FFA3) else cyan,
                                CircleShape
                            )
                            .clickable {
                                if (coreState == JarvisCoreState.LISTENING) {
                                    coreState = JarvisCoreState.IDLE
                                    assistantSubtitle = "Voice capture paused, Sir."
                                } else {
                                    coreState = JarvisCoreState.LISTENING
                                    assistantSubtitle = "Listening for your command, Sir..."
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (coreState == JarvisCoreState.LISTENING) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Microphone",
                            tint = if (coreState == JarvisCoreState.LISTENING) Color(0xFF00FFA3) else cyan,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        placeholder = {
                            Text(
                                text = "Command JARVIS...",
                                color = Color.Gray,
                                fontSize = 14.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cyan,
                            unfocusedBorderColor = cyan.copy(alpha = 0.55f),
                            focusedContainerColor = Color(0xFF040D1A).copy(alpha = 0.85f),
                            unfocusedContainerColor = Color(0xFF040D1A).copy(alpha = 0.75f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = cyan
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF061629))
                            .border(1.5.dp, cyan, CircleShape)
                            .clickable {
                                val cmd = commandInput.trim()
                                if (cmd.isNotEmpty()) {
                                    commandInput = ""
                                    coreState = JarvisCoreState.THINKING
                                    assistantSubtitle = "Analyzing \"$cmd\"..."
                                    scope.launch {
                                        if (prefs.hasApiKey()) {
                                            val reply = brainRepository.askJarvis(cmd)
                                            assistantSubtitle = reply.getOrElse { "Notice: ${it.message}" }
                                        } else {
                                            delay(700)
                                            assistantSubtitle = generateLocalSmartReply(cmd)
                                        }
                                        coreState = JarvisCoreState.SPEAKING
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = cyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun generateLocalSmartReply(input: String): String {
    val q = input.lowercase()
    return when {
        q.contains("hello") || q.contains("hi") || q.contains("jarvis") ->
            "At your service, Sir. All local systems are online and operational."
        q.contains("time") || q.contains("somoy") || q.contains("সময়") ->
            "Current system time is ${java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())}, Sir."
        q.contains("date") || q.contains("tarikh") || q.contains("তারিখ") ->
            "Today is ${java.text.SimpleDateFormat("EEEE, dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())}, Sir."
        q.contains("who are you") || q.contains("ke tumi") || q.contains("কে তুমি") ->
            "I am J.A.R.V.I.S., your personal Android AI assistant built for Redmi Note 14 5G, Sir."
        else ->
            "Command \"$input\" acknowledged, Sir. Local Core is active (add free Gemini API key anytime in Drawer -> API Configuration for deep cloud AI)."
    }
}
