package com.jarvis.ai.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.jarvis.ai.ui.screens.modules.AboutScreen
import com.jarvis.ai.ui.screens.modules.ApiConfigScreen
import com.jarvis.ai.ui.screens.modules.VoiceSettingsScreen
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
                    when (route) {
                        "api_config" -> navController.navigate("api_config")
                        "voice_settings" -> navController.navigate("voice_settings")
                        "about" -> navController.navigate("about")
                        else -> navController.navigate("module/$route")
                    }
                }
            )
        }

        composable("api_config") {
            ApiConfigScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable("voice_settings") {
            VoiceSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable("about") {
            AboutScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "module/{moduleRoute}",
            arguments = listOf(navArgument("moduleRoute") { type = NavType.StringType })
        ) { backStackEntry ->
            val moduleRoute = backStackEntry.arguments?.getString("moduleRoute") ?: "module"
            val moduleTitle = moduleRoute.replace("_", " ").uppercase()
            val cyan = Color(0xFF00E5FF)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF040A14))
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
                    onClick = { navController.popBackStack() },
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
