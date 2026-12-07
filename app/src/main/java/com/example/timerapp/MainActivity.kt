package com.example.timerapp

import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
    private var currentIsLightBackground: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        configureDisplayCutoutMode()
        applySystemBarPolicy()

        setContent {
            val vm: TimerViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            val isLightBg = state.appearance.backgroundPrimary.luminance() > 0.5f

            currentIsLightBackground = isLightBg

            TimerAppTheme(appearance = state.appearance) {
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(isLightBg) {
                    applySystemBarPolicy()
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> vm.onAppForegroundChanged(true)
                            Lifecycle.Event.ON_RESUME -> applySystemBarPolicy()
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

                LaunchedEffect(state.appearance.screenBrightness) {
                    val target = state.appearance.screenBrightness
                    val value = if (target < 0f) {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    } else {
                        target.coerceIn(0.02f, 1.0f)
                    }
                    window.attributes = window.attributes.apply {
                        screenBrightness = value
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBarPolicy()
            // Re-apply after dialog/sheet teardown completes on the next frame.
            window.decorView.post {
                if (!isFinishing && !isDestroyed && hasWindowFocus()) {
                    applySystemBarPolicy()
                }
            }
        }
    }

    private fun configureDisplayCutoutMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun applySystemBarPolicy() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = currentIsLightBackground
        controller.isAppearanceLightNavigationBars = currentIsLightBackground
        // Hide only the status bar and keep navigation bars active & transparent so
        // ColorOS/Android never triggers "Swipe/do back again to exit" on single swipe.
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        controller.hide(WindowInsetsCompat.Type.statusBars())
        controller.show(WindowInsetsCompat.Type.navigationBars())
    }
}
