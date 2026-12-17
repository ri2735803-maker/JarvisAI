package com.jarvis.ai.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R

data class DrawerModuleItem(
    val title: String,
    val route: String,
    val icon: ImageVector,
    val category: String,
    val isEmergency: Boolean = false
)

@Composable
fun JarvisDrawerContent(
    currentSystemMode: String,
    onSystemModeChange: (String) -> Unit,
    onSelectRoute: (String) -> Unit
) {
    val cyan = Color(0xFF00E5FF)
    val darkBg = Color(0xFF040A14)
    val cardBg = Color(0xFF0A1424)

    val modules = listOf(
        DrawerModuleItem("AI Chat & History", "chat_history", Icons.AutoMirrored.Filled.Chat, "CORE INTELLIGENCE"),
        DrawerModuleItem("Voice Settings", "voice_settings", Icons.Default.RecordVoiceOver, "CORE INTELLIGENCE"),
        DrawerModuleItem("Memory", "memory", Icons.Default.History, "CORE INTELLIGENCE"),
        DrawerModuleItem("API Configuration", "api_config", Icons.Default.Key, "CORE INTELLIGENCE"),

        DrawerModuleItem("Camera Vision", "camera_vision", Icons.Default.CameraAlt, "SMART ASSISTANTS"),
        DrawerModuleItem("Translator", "translator", Icons.Default.Translate, "SMART ASSISTANTS"),
        DrawerModuleItem("Study Mode", "study_mode", Icons.Default.School, "SMART ASSISTANTS"),
        DrawerModuleItem("File Assistant", "file_assistant", Icons.Default.Folder, "SMART ASSISTANTS"),

        DrawerModuleItem("Phone Control", "phone_control", Icons.Default.Smartphone, "DEVICE & AUTOMATION"),
        DrawerModuleItem("Device Dashboard", "device_dashboard", Icons.Default.BatteryChargingFull, "DEVICE & AUTOMATION"),
        DrawerModuleItem("Reminders & Automation", "automation", Icons.Default.Schedule, "DEVICE & AUTOMATION"),
        DrawerModuleItem("Network Monitor", "network_monitor", Icons.Default.Wifi, "DEVICE & AUTOMATION"),

        DrawerModuleItem("Security Center", "security_center", Icons.Default.Security, "SECURITY & SYSTEM"),
        DrawerModuleItem("Emergency SOS", "emergency_sos", Icons.Default.Sos, "SECURITY & SYSTEM", isEmergency = true),
        DrawerModuleItem("Notification Center", "notifications", Icons.Default.Notifications, "SECURITY & SYSTEM"),
        DrawerModuleItem("Diagnostics", "diagnostics", Icons.Default.Build, "SECURITY & SYSTEM"),
        DrawerModuleItem("Rest / Online / Offline Mode", "system_modes", Icons.Default.PowerSettingsNew, "SECURITY & SYSTEM")
    )

    val groupedModules = modules.groupBy { it.category }

    ModalDrawerSheet(
        drawerContainerColor = darkBg,
        modifier = Modifier
            .fillMaxHeight()
            .width(305.dp)
            .border(1.dp, cyan.copy(alpha = 0.25f), RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_jarvis_logo),
                        contentDescription = "JARVIS Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, cyan, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "J.A.R.V.I.S. AI",
                            color = cyan,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "COMMAND MATRIX • 17 MODULES",
                            color = Color.LightGray,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ONLINE", "OFFLINE", "REST").forEach { mode ->
                        val selected = currentSystemMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) cyan.copy(alpha = 0.22f) else darkBg)
                                .border(
                                    1.dp,
                                    if (selected) cyan else cyan.copy(alpha = 0.25f),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSystemModeChange(mode) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode,
                                color = if (selected) cyan else Color.Gray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = cyan.copy(alpha = 0.2f))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                groupedModules.forEach { (category, itemsList) ->
                    item {
                        Text(
                            text = category,
                            color = cyan.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 6.dp)
                        )
                    }
                    items(itemsList) { item ->
                        val itemColor = if (item.isEmergency) Color(0xFFFF4D4D) else cyan
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (item.isEmergency) Color(0xFF2A0808) else cardBg.copy(alpha = 0.55f))
                                .clickable { onSelectRoute(item.route) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = itemColor,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item.title,
                                color = if (item.isEmergency) Color(0xFFFF8080) else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = cyan.copy(alpha = 0.25f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DrawerFooterButton(
                    icon = Icons.Default.Settings,
                    label = "Settings",
                    tint = cyan,
                    onClick = { onSelectRoute("settings") }
                )
                DrawerFooterButton(
                    icon = Icons.Default.Lock,
                    label = "Permissions",
                    tint = cyan,
                    onClick = { onSelectRoute("permissions") }
                )
                DrawerFooterButton(
                    icon = Icons.Default.Info,
                    label = "About",
                    tint = cyan,
                    onClick = { onSelectRoute("about") }
                )
            }
        }
    }
}

@Composable
private fun DrawerFooterButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
