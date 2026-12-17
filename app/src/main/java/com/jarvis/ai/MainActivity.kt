package com.jarvis.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.jarvis.ai.ui.navigation.JarvisNavGraph
import com.jarvis.ai.ui.theme.JarvisTheme
import com.jarvis.ai.ui.theme.JarvisThemeType

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisTheme(themeType = JarvisThemeType.CYAN_CORE) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    JarvisNavGraph()
                }
            }
        }
    }
}
