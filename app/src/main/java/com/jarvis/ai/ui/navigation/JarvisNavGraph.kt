package com.jarvis.ai.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jarvis.ai.ui.screens.dashboard.JarvisDashboardScreen
import com.jarvis.ai.ui.screens.modules.ApiConfigScreen
import com.jarvis.ai.ui.screens.splash.JarvisSplashScreen

@Composable
fun JarvisNavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "splash"
    ) {
        composable("splash") {
            JarvisSplashScreen(
                onBootComplete = {
                    navController.navigate("dashboard") {
                        popUpTo("splash") { inclusive = true }
                    }
                }
            )
        }

        composable("dashboard") {
            JarvisDashboardScreen(
                onNavigate = { route ->
                    if (route == "api_config") {
                        navController.navigate("api_config")
                    } else {
                        navController.navigate("module/$route")
                    }
                }
            )
        }

        composable("api_config") {
            ApiConfigScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "module/{moduleName}",
            arguments = listOf(navArgument("moduleName") { type = NavType.StringType })
        ) { backStackEntry ->
            val rawName = backStackEntry.arguments?.getString("moduleName") ?: "MODULE"
            val formattedTitle = rawName.replace("_", " ").uppercase()
            ModuleScreenShell(
                moduleTitle = formattedTitle,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun ModuleScreenShell(
    moduleTitle: String,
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
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to HUD",
                    tint = cyan
                )
            }
            Text(
                text = moduleTitle,
                color = cyan,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .background(cardDark, RoundedCornerShape(18.dp))
                    .border(1.dp, cyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = moduleTitle,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "STATUS: UI SHELL VERIFIED\nFull engine logic will be activated in its dedicated phase.",
                    color = Color.LightGray,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = cyan)
                ) {
                    Text(
                        text = "RETURN TO AI CORE",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
