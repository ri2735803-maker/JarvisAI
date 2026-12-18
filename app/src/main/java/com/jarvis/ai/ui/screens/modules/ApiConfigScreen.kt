package com.jarvis.ai.ui.screens.modules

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.data.local.JarvisPreferences
import com.jarvis.ai.data.remote.GeminiBrainRepository
import kotlinx.coroutines.launch

@Composable
fun ApiConfigScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { JarvisPreferences(context) }
    val repository = remember { GeminiBrainRepository(prefs) }
    val scope = rememberCoroutineScope()

    val cyan = Color(0xFF00E5FF)
    val bgDark = Color(0xFF020712)
    val cardDark = Color(0xFF071324)

    var apiKeyInput by remember { mutableStateOf(prefs.getApiKey()) }
    var selectedModel by remember { mutableStateOf(prefs.getModelName()) }
    var isKeyVisible by remember { mutableStateOf(false) }
    var testStatus by remember {
        mutableStateOf(
            if (prefs.hasApiKey()) "STATUS: API KEY STORED IN VAULT (${prefs.getModelName()})"
            else "STATUS: NO API KEY CONFIGURED"
        )
    }
    var isTesting by remember { mutableStateOf(false) }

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
                text = "API CONFIGURATION",
                color = cyan,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .background(cardDark, RoundedCornerShape(16.dp))
                .border(1.dp, cyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Key, contentDescription = null, tint = cyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "GOOGLE GEMINI NEURAL VAULT",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text("Paste Gemini API Key (AIza...)", color = Color.Gray) },
                singleLine = true,
                visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                        Icon(
                            imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle Key Visibility",
                            tint = cyan
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = cyan,
                    unfocusedBorderColor = cyan.copy(alpha = 0.4f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = cyan
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text("SELECT AI MODEL", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("gemini-2.5-flash", "gemini-2.5-pro").forEach { model ->
                    val selected = selectedModel == model
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) cyan.copy(alpha = 0.2f) else bgDark)
                            .border(1.dp, if (selected) cyan else cyan.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .clickable {
                                selectedModel = model
                                prefs.saveModelName(model)
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = model,
                            color = if (selected) cyan else Color.LightGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    val cleanedKey = apiKeyInput.trim()
                    prefs.saveApiKey(cleanedKey)
                    prefs.saveModelName(selectedModel)

                    if (cleanedKey.isEmpty()) {
                        testStatus = "INVALID API KEY: Please enter your Gemini API Key first."
                        return@Button
                    }

                    isTesting = true
                    testStatus = "SENDING LIVE VERIFICATION REQUEST TO $selectedModel..."
                    scope.launch {
                        val result = repository.askJarvis("Reply with exactly: Neural Core Online, Sir.")
                        isTesting = false
                        testStatus = result.fold(
                            onSuccess = { "VERIFIED ($selectedModel): $it" },
                            onFailure = { it.message ?: "Unknown verification failure." }
                        )
                    }
                },
                enabled = !isTesting,
                colors = ButtonDefaults.buttonColors(containerColor = cyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isTesting) "VERIFYING WITH GEMINI..." else "SAVE & TEST GEMINI BRAIN",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val statusColor = when {
                testStatus.startsWith("VERIFIED") -> Color(0xFF00FF66)
                testStatus.startsWith("INVALID") || testStatus.startsWith("Unauthorized") || testStatus.startsWith("Access Denied") || testStatus.startsWith("Model Not Found") || testStatus.startsWith("Quota") || testStatus.startsWith("Network") || testStatus.startsWith("API") || testStatus.startsWith("Gemini Server") -> Color(0xFFFF5252)
                else -> cyan
            }

            Text(
                text = testStatus,
                color = statusColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
