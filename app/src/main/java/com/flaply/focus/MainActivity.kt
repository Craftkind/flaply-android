package com.flaply.focus

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flaply.focus.model.AppPage
import com.flaply.focus.model.RotationMode
import com.flaply.focus.ui.TimerScreen
import com.flaply.focus.ui.TimerViewModel
import com.flaply.focus.ui.clearWallpaperBitmapCache
import com.flaply.focus.ui.theme.TimerAppTheme
import com.flaply.focus.widget.FlaplyWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    private var currentIsLightBackground: Boolean = false
    private val requestedPageFlow = MutableStateFlow<AppPage?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* Live status shown in Settings */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureDisplayCutoutMode()
        applySystemBarPolicy()
        requestNotificationPermissionIfNeeded()
        handleOpenPageIntent(intent)

        setContent {
            val vm: TimerViewModel = viewModel()
            val appearanceFlow = remember(vm) {
                vm.uiState.map { it.appearance }.distinctUntilChanged()
            }
            val appearance by appearanceFlow.collectAsState(initial = vm.uiState.value.appearance)
            val requestedPage by requestedPageFlow.collectAsState()
            val isLightBg = appearance.backgroundPrimary.luminance() > 0.5f

            currentIsLightBackground = isLightBg

            TimerAppTheme(appearance = appearance) {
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

                val isGuideShowing = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

                LaunchedEffect(appearance.rotationMode, isGuideShowing.value) {
                    requestedOrientation = if (isGuideShowing.value) {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        when (appearance.rotationMode) {
                            // 3-way only: Portrait, Landscape 1, Landscape 2 (no upside-down portrait)
                            RotationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                            RotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            RotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        }
                    }
                }

                LaunchedEffect(appearance.screenBrightness) {
                    val target = appearance.screenBrightness
                    val value = if (target < 0f) {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    } else {
                        target.coerceIn(0.02f, 1.0f)
                    }
                    window.attributes = window.attributes.apply {
                        screenBrightness = value
                    }
                }

                DisposableEffect(appearance.keepScreenOn) {
                    if (appearance.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                TimerScreen(
                    viewModel = vm,
                    requestedPage = requestedPage,
                    onConsumeRequestedPage = { requestedPageFlow.value = null },
                    onGuideVisibilityChanged = { visible -> isGuideShowing.value = visible }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenPageIntent(intent)
    }

    private fun handleOpenPageIntent(intent: Intent?) {
        val raw = intent?.getStringExtra(FlaplyWidgetUpdater.EXTRA_OPEN_PAGE) ?: return
        val target = AppPage.entries.firstOrNull { it.name == raw } ?: return
        requestedPageFlow.value = target
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            clearWallpaperBitmapCache()
            com.flaply.focus.ui.clearSettingsThumbCaches()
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
        // Hide only the top status bar; leave navigation bars completely untouched.
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
