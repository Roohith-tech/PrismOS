package com.prismos.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*

class MainActivity : ComponentActivity() {
    private var homeSignal by mutableIntStateOf(0)
    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val repo = AppRepository(applicationContext)
        // Launching needs no activity context: AppRepository sets NEW_TASK.
        val engine = ThemeEngine(applicationContext)
        setContent {
            var apps by remember { mutableStateOf(AppList()) }
            LaunchedEffect(resumes) { apps = repo.load() } // picks up installs/uninstalls
            LauncherUI(apps, repo, engine, homeSignal)
        }
    }

    override fun onResume() {
        super.onResume()
        resumes++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeSignal++
    }
}
