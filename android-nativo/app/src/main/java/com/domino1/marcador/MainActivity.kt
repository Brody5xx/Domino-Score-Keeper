package com.domino1.marcador

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    private val gameVm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Voice.init(applicationContext)
        C.pal = PALETTES.getValue(gameVm.state.value.colorTheme)
        tapSoundOn = gameVm.state.value.tapSound
        Perf.low = gameVm.state.value.lowFx
        lifecycleScope.launch {
            gameVm.state.collect {
                C.pal = PALETTES.getValue(it.colorTheme)
                tapSoundOn = it.tapSound
                Perf.low = it.lowFx
                val bars = if (C.pal.light) SystemBarStyle.light(0x00FFFFFF, 0x00FFFFFF) else SystemBarStyle.dark(0xFF0F0F14.toInt())
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val dark = SystemBarStyle.dark(0xFF0F0F14.toInt())
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        setContent {
            MaterialTheme(
                colorScheme = (if (C.pal.light) lightColorScheme() else darkColorScheme()).copy(
                    primary = C.primary,
                    background = C.bg,
                    surface = C.card,
                    onSurface = C.fg,
                ),
            ) {
                val vm: GameViewModel = viewModel()
                val tvm: TournamentViewModel = viewModel()
                val st by vm.state.collectAsState()
                val base = LocalDensity.current
                val mult = when (st.textSize) {
                    "small" -> 0.9f
                    "large" -> 1.16f
                    else -> 1f
                }
                CompositionLocalProvider(LocalDensity provides Density(base.density, base.fontScale * mult)) {
                    androidx.compose.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = InterFont)) {
                        DominoApp(vm, tvm)
                    }
                }
            }
        }
    }
}
