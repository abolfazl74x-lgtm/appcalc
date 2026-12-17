package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.settings.ThemePreferencesRepository
import com.example.ui.LabCalculatorApp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val pendingOpenRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingOpenRouteState.value = intent?.getStringExtra("open_route")

        val themeRepository = ThemePreferencesRepository.getInstance(this)

        enableEdgeToEdge()
        setContent {
            val themeMode by themeRepository.themeMode.collectAsStateWithLifecycle()
            val selectedPalette by themeRepository.selectedPalette.collectAsStateWithLifecycle()
            val enableSurfaceTexture by themeRepository.enableSurfaceTexture.collectAsStateWithLifecycle()
            val pendingOpenRoute by pendingOpenRouteState
            MyApplicationTheme(
                themeMode = themeMode,
                scientificPalette = selectedPalette,
                enableSurfaceTexture = enableSurfaceTexture
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LabCalculatorApp(
                        pendingOpenRoute = pendingOpenRoute,
                        onConsumePendingRoute = { pendingOpenRouteState.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("open_route")?.let { route ->
            pendingOpenRouteState.value = route
        }
    }
}
