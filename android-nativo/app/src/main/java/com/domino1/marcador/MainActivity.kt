package com.domino1.marcador

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(0xFF0F0F14.toInt())
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = C.primary,
                    background = C.bg,
                    surface = C.card,
                    onSurface = C.fg,
                ),
            ) {
                val vm: GameViewModel = viewModel()
                DominoApp(vm)
            }
        }
    }
}
