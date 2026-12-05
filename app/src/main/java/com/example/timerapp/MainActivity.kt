package com.example.timerapp

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.timerapp.model.RotationMode
import com.example.timerapp.ui.TimerScreen
import com.example.timerapp.ui.TimerViewModel
import com.example.timerapp.ui.theme.TimerAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: TimerViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            TimerAppTheme(appearance = state.appearance) {
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(state.appearance.hideSystemBars, state.appearance.customBgColorHex) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    val isLightBg = state.appearance.backgroundPrimary.luminance() > 0.5f
                    controller.isAppearanceLightStatusBars = isLightBg
                    controller.isAppearanceLightNavigationBars = isLightBg
                    if (state.appearance.hideSystemBars) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> vm.onAppForegroundChanged(true)
                            Lifecycle.Event.ON_STOP -> vm.onAppForegroundChanged(false)
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(state.appearance.rotationMode) {
                    requestedOrientation = when (state.appearance.rotationMode) {
                        RotationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                        RotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        RotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                }

                DisposableEffect(state.appearance.keepScreenOn) {
                    if (state.appearance.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                TimerScreen(viewModel = vm)
            }
        }
    }
}
