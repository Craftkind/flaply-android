package com.example.timerapp

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.timerapp.model.RotationMode
import com.example.timerapp.model.shouldHideSystemBars
import com.example.timerapp.ui.TimerScreen
import com.example.timerapp.ui.TimerViewModel
import com.example.timerapp.ui.theme.TimerAppTheme

class MainActivity : ComponentActivity() {
    private var currentShouldHideSystemBars: Boolean = false
    private var currentIsLightBackground: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureDisplayCutoutMode()

        currentShouldHideSystemBars =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (currentShouldHideSystemBars) {
            applySystemBarPolicy()
        }

        setContent {
            val vm: TimerViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            val isLandscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val hideBars = shouldHideSystemBars(
                isLandscape = isLandscape,
                hideSystemBarsInPortrait = state.appearance.hideSystemBars
            )
            val isLightBg = state.appearance.backgroundPrimary.luminance() > 0.5f

            currentShouldHideSystemBars = hideBars
            currentIsLightBackground = isLightBg

            TimerAppTheme(appearance = state.appearance) {
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(hideBars, isLightBg) {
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
        if (currentShouldHideSystemBars) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
