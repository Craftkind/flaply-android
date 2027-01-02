package com.flaply.focus.ui

import android.graphics.BitmapFactory
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.flaply.focus.BuildConfig
import com.flaply.focus.alarm.TimerOverlayService
import com.flaply.focus.model.AmbientSoundType
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.BackgroundThemePreset
import com.flaply.focus.model.ClockVisualStyle
import com.flaply.focus.model.CustomThemeEntry
import com.flaply.focus.model.DefaultPresets
import com.flaply.focus.model.FlipFontStyle
import com.flaply.focus.model.RotationMode
import com.flaply.focus.model.TimerProgressStyle
import com.flaply.focus.model.WallpaperPreset
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.toFontFamily
import com.flaply.focus.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenSettingsPage(
    state: TimerUiState,
    onApplyTheme: (BackgroundThemePreset) -> Unit,
    onApplyWallpaper: (WallpaperPreset) -> Unit,
    onApplyCustomTheme: (CustomThemeEntry) -> Unit,
    onSaveCustomTheme: (String) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onPickImage: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onToggleAutoCycleThemes: (Boolean) -> Unit,
    onResetClockScale: () -> Unit,
    onResetBrightness: () -> Unit,
    onReplayGestureGuide: () -> Unit,
    onSelectAmbientSound: (AmbientSoundType) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onPreviewSound: (String?) -> Unit,
    onStopSoundPreview: () -> Unit,
    onSelectAlertSound: (String?, String?) -> Unit,
    onBackToClock: () -> Unit,
    updateState: UpdateState = UpdateState.Hidden,
    onCheckForUpdates: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {}
) {
    val appearance = state.appearance
    val textColor = appearance.digitColor
    val cardBg = appearance.cardColor.copy(alpha = 0.92f)
    val accent = appearance.accentColor
    val onAccent = if (accent.luminance() > 0.45f) Color.Black else Color.White
    val dividerColor = textColor.copy(alpha = 0.08f)

    var showSoundPicker by remember { mutableStateOf(false) }
    var showSaveThemeDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotificationPermission by remember {
        mutableStateOf(TimerOverlayService.areNotificationsEnabled(context))
    }
    var hasOverlayPermission by remember {
        mutableStateOf(TimerOverlayService.canDrawOverlays(context))
    }
    var hasFullScreenPermission by remember {
        mutableStateOf(TimerOverlayService.canUseFullScreenIntent(context))
    }
    var ignoringBatteryOpt by remember {
        mutableStateOf(TimerOverlayService.isIgnoringBatteryOptimizations(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = TimerOverlayService.areNotificationsEnabled(context)
                hasOverlayPermission = TimerOverlayService.canDrawOverlays(context)
                hasFullScreenPermission = TimerOverlayService.canUseFullScreenIntent(context)
                ignoringBatteryOpt = TimerOverlayService.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickImage(uri)
    }

    val customColorChoices = listOf(
        0xFF000000L, 0xFF10131A, 0xFF1E1B2E, 0xFF28161C,
        0xFF0E2924, 0xFF162742, 0xFF312214, 0xFFF2EFE9
    )
    val accentChoices = listOf(
        0xFFFF6B4AL, 0xFF56CCF2, 0xFF6FCF97, 0xFFF2C94C,
        0xFFBB6BD9, 0xFFFF85A1, 0xFFFFFFFF
    )

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = accent.copy(alpha = 0.22f),
        selectedLabelColor = textColor,
        containerColor = textColor.copy(alpha = 0.05f),
        labelColor = textColor.copy(alpha = 0.72f)
    )
    val chipBorder = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = false,
        borderColor = textColor.copy(alpha = 0.12f),
        selectedBorderColor = accent.copy(alpha = 0.7f)
    )

    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .safeDrawingPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings",
                color = textColor,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onReplayGestureGuide,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.07f))
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = "Gestures",
                        tint = textColor.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(onClick = onBackToClock)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Clock", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Clock",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 1. Visual Style & Appearance
        SettingsSectionCard(cardBg = cardBg, borderColor = dividerColor, accentColor = accent) {
            SectionHeader(
                icon = Icons.Rounded.Palette,
                title = "Appearance",
                accent = accent,
                textColor = textColor
            )

            Text("Visual Style", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClockVisualStyle.entries.forEach { style ->
                    VisualStyleOptionTile(
                        style = style,
                        selected = appearance.visualStyle == style,
                        accent = accent,
                        cardColor = appearance.cardColor,
                        digitColor = textColor,
                        onClick = { onUpdateAppearance { it.copy(visualStyle = style) } }
                    )
                }
            }

            HorizontalDivider(color = dividerColor)

            Text("Gradient & Solid Themes", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.customThemes.forEach { customTheme ->
                    val selected = appearance.selectedThemeId == customTheme.id
                    CustomThemeSwatchTile(
                        theme = customTheme,
                        selected = selected,
                        textColor = textColor,
                        accent = accent,
                        onSelect = { onApplyCustomTheme(customTheme) },
                        onDelete = { onDeleteCustomTheme(customTheme.id) }
                    )
                }

                DefaultPresets.backgroundThemes.forEach { theme ->
                    val selected = appearance.selectedThemeId == theme.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyTheme(theme) }
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(theme.primaryColorHex),
                                            Color(theme.secondaryColorHex)
                                        )
                                    )
                                )
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color(theme.accentColorHex) else textColor.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "06",
                                color = Color(theme.digitColorHex),
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = theme.name,
                            color = if (selected) accent else textColor.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Text("Wallpapers", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(DefaultPresets.minimalistWallpapers, key = { it.id }) { wp ->
                    val selected = appearance.styleType == BackgroundStyleType.WALLPAPER &&
                        appearance.wallpaperId == wp.id
                    WallpaperThemeTile(
                        wallpaper = wp,
                        selected = selected,
                        textColor = textColor,
                        accent = accent,
                        onClick = { onApplyWallpaper(wp) }
                    )
                }
            }

            SettingsSwitchRow(
                label = "Auto-scroll wallpapers",
                subtitle = "Switch background every 30s",
                textColor = textColor,
                accent = accent,
                onAccent = onAccent,
                checked = appearance.autoCycleThemes,
                onCheckedChange = onToggleAutoCycleThemes
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlaplyGhostButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    accentColor = accent,
                    isPrimary = false,
                    textColor = textColor,
                    cornerRadius = 14.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = textColor.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                    Text("Custom Photo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE ||
                    appearance.selectedThemeId == "custom_solid"
                ) {
                    FlaplyGhostButton(
                        onClick = { showSaveThemeDialog = true },
                        accentColor = accent,
                        isPrimary = true,
                        textColor = accent,
                        cornerRadius = 14.dp
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Save Theme", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
                if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE) {
                    FlaplyGhostButton(
                        onClick = onClearImage,
                        accentColor = accent,
                        isPrimary = false,
                        textColor = textColor,
                        cornerRadius = 14.dp,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text("Reset", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE) {
                LabeledSlider(
                    label = "Dimness",
                    valueText = "${(appearance.imageDimAlpha * 100).toInt()}%",
                    value = appearance.imageDimAlpha,
                    range = 0.05f..0.85f,
                    accent = accent,
                    textColor = textColor,
                    onValueChange = { v -> onUpdateAppearance { it.copy(imageDimAlpha = v) } }
                )
            }

            if (appearance.styleType != BackgroundStyleType.WALLPAPER) {
                LabeledSlider(
                    label = "Card Opacity",
                    valueText = "${(appearance.cardOpacity * 100).toInt()}%",
                    value = appearance.cardOpacity,
                    range = 0.35f..1.0f,
                    accent = accent,
                    textColor = textColor,
                    onValueChange = { v -> onUpdateAppearance { it.copy(cardOpacity = v) } }
                )
            }

            HorizontalDivider(color = dividerColor)

            Text("Background", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                customColorChoices.forEach { hex ->
                    val selected = appearance.styleType == BackgroundStyleType.SOLID &&
                        appearance.customBgColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) accent else textColor.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .clickable {
                                val isLight = hex == 0xFFF2EFE9L
                                onUpdateAppearance {
                                    it.copy(
                                        selectedThemeId = "custom_solid",
                                        styleType = BackgroundStyleType.SOLID,
                                        wallpaperId = null,
                                        customBgColorHex = hex,
                                        customBgSecondaryHex = hex,
                                        customCardColorHex = if (isLight) 0xFFFFFFFF else 0xFF141414,
                                        customDigitColorHex = if (isLight) 0xFF18181B else 0xFFF5F5F7
                                    )
                                }
                            }
                    )
                }
            }

            Text("Accent", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                accentChoices.forEach { hex ->
                    val selected = appearance.customAccentColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) textColor else textColor.copy(alpha = 0.22f),
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateAppearance { it.copy(customAccentColorHex = hex) }
                            }
                    )
                }
            }

            Text("Typography", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlipFontStyle.entries.forEach { style ->
                    val selected = appearance.fontStyle == style
                    Box(
                        modifier = Modifier
                            .bottomGlowGhost(
                                accentColor = accent,
                                isActive = selected,
                                cornerRadius = 11.dp,
                                surfaceAlpha = if (selected) 0.90f else 0.62f,
                                borderAlpha = if (selected) 0.34f else 0.10f,
                                glowStrength = if (selected) 0.95f else 0f
                            )
                            .clickable { onUpdateAppearance { it.copy(fontStyle = style) } }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.label,
                            color = if (selected) accent else textColor.copy(alpha = 0.72f),
                            fontFamily = style.toFontFamily(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Sound & Alerts
        SettingsSectionCard(cardBg = cardBg, borderColor = dividerColor, accentColor = accent) {
            SectionHeader(
                icon = Icons.Rounded.MusicNote,
                title = "Sound & Alerts",
                accent = accent,
                textColor = textColor
            )

            SettingsActionTile(
                icon = Icons.Rounded.NotificationsActive,
                title = "Alert Sound",
                subtitle = appearance.alertSoundTitle,
                badgeText = "Change",
                accent = accent,
                textColor = textColor,
                onClick = { showSoundPicker = true }
            )

            SettingsActionTile(
                icon = Icons.Rounded.NotificationsActive,
                title = "Notifications",
                subtitle = if (hasNotificationPermission) "Allowed" else "Required for lock-screen alerts",
                badgeText = if (hasNotificationPermission) "Active" else "Allow",
                accent = if (hasNotificationPermission) Color(0xFF6FCF97) else accent,
                textColor = textColor,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                    } else {
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            )

            SettingsActionTile(
                icon = Icons.Rounded.Layers,
                title = "Over-App Alert",
                subtitle = if (hasOverlayPermission) "Enabled" else "Off",
                badgeText = if (hasOverlayPermission) "Active" else "Allow",
                accent = if (hasOverlayPermission) Color(0xFF6FCF97) else accent,
                textColor = textColor,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                    } else {
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            )

            SettingsActionTile(
                icon = Icons.Rounded.NotificationsActive,
                title = "Lock-Screen Alerts",
                subtitle = if (hasFullScreenPermission) "Enabled" else "Off (required on Android 14+)",
                badgeText = if (hasFullScreenPermission) "Active" else "Allow",
                accent = if (hasFullScreenPermission) Color(0xFF6FCF97) else accent,
                textColor = textColor,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        Intent(
                            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.parse("package:${context.packageName}")
                        )
                    } else {
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            )

            SettingsActionTile(
                icon = Icons.Rounded.Tune,
                title = "Background Battery",
                subtitle = if (ignoringBatteryOpt) "Unrestricted" else "Optimized (may delay wake)",
                badgeText = if (ignoringBatteryOpt) "Active" else "Allow",
                accent = if (ignoringBatteryOpt) Color(0xFF6FCF97) else accent,
                textColor = textColor,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        Intent(
                            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                        )
                    } else {
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            )

            HorizontalDivider(color = dividerColor)

            Text("Focus Sound", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AmbientSoundType.entries.forEach { sound ->
                    FlaplyGhostChip(
                        label = sound.label,
                        selected = appearance.ambientSound == sound,
                        accentColor = accent,
                        textColor = textColor,
                        onClick = { onSelectAmbientSound(sound) }
                    )
                }
            }

            if (appearance.ambientSound != AmbientSoundType.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = textColor.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = appearance.ambientVolume,
                        onValueChange = onAmbientVolumeChange,
                        valueRange = 0.05f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = textColor.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(appearance.ambientVolume * 100).toInt()}%",
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // 3. Behavior
        SettingsSectionCard(cardBg = cardBg, borderColor = dividerColor, accentColor = accent) {
            SectionHeader(
                icon = Icons.Rounded.Tune,
                title = "Behavior",
                accent = accent,
                textColor = textColor
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = textColor.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Orientation", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RotationMode.entries.forEach { rot ->
                    FlaplyGhostChip(
                        label = rot.label,
                        selected = appearance.rotationMode == rot,
                        accentColor = accent,
                        textColor = textColor,
                        onClick = { onUpdateAppearance { it.copy(rotationMode = rot) } }
                    )
                }
            }

            HorizontalDivider(color = dividerColor)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = textColor.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Progress Style", color = textColor.copy(alpha = 0.78f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TimerProgressStyle.entries.forEach { ps ->
                    FlaplyGhostChip(
                        label = ps.label,
                        selected = appearance.progressStyle == ps,
                        accentColor = accent,
                        textColor = textColor,
                        onClick = { onUpdateAppearance { it.copy(progressStyle = ps) } }
                    )
                }
            }
            if (appearance.progressStyle == TimerProgressStyle.LIQUID ||
                appearance.progressStyle == TimerProgressStyle.SAND
            ) {
                SettingsSwitchRow(
                    label = "Gyro tilt physics",
                    textColor = textColor,
                    accent = accent,
                    onAccent = onAccent,
                    checked = appearance.progressGyroEnabled
                ) { v ->
                    onUpdateAppearance { it.copy(progressGyroEnabled = v) }
                }
            }

            HorizontalDivider(color = dividerColor)

            SettingsSwitchRow(
                label = "Day Left countdown",
                textColor = textColor,
                accent = accent,
                onAccent = onAccent,
                checked = appearance.dayLeftEnabled
            ) { v ->
                onUpdateAppearance { it.copy(dayLeftEnabled = v) }
            }
            if (appearance.dayLeftEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Window",
                        color = textColor.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    FlaplyGhostChip(
                        label = "Start ${appearance.dayLeftStartHour.toString().padStart(2, '0')}:00",
                        selected = false,
                        accentColor = accent,
                        textColor = textColor,
                        onClick = {
                            onUpdateAppearance {
                                it.copy(dayLeftStartHour = (it.dayLeftStartHour + 1) % 24)
                            }
                        }
                    )
                    FlaplyGhostChip(
                        label = "End ${appearance.dayLeftEndHour.toString().padStart(2, '0')}:00",
                        selected = false,
                        accentColor = accent,
                        textColor = textColor,
                        onClick = {
                            onUpdateAppearance {
                                it.copy(dayLeftEndHour = (it.dayLeftEndHour + 1) % 24)
                            }
                        }
                    )
                }
            }

            HorizontalDivider(color = dividerColor)

            SettingsSwitchRow("Animate background", textColor, accent, onAccent, appearance.animateBackground) { v ->
                onUpdateAppearance { it.copy(animateBackground = v, ambientOrbsEnabled = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Flip center crease", textColor, accent, onAccent, appearance.showFlipCrease) { v ->
                onUpdateAppearance { it.copy(showFlipCrease = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Flip click sound", textColor, accent, onAccent, appearance.flipSoundEnabled) { v ->
                onUpdateAppearance { it.copy(flipSoundEnabled = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("24-hour clock", textColor, accent, onAccent, appearance.use24HourClock) { v ->
                onUpdateAppearance { it.copy(use24HourClock = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Show seconds", textColor, accent, onAccent, appearance.showSeconds) { v ->
                onUpdateAppearance { it.copy(showSeconds = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Keep screen awake", textColor, accent, onAccent, appearance.keepScreenOn) { v ->
                onUpdateAppearance { it.copy(keepScreenOn = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("OLED pixel shift", textColor, accent, onAccent, appearance.oledPixelShift) { v ->
                onUpdateAppearance { it.copy(oledPixelShift = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Alert sound", textColor, accent, onAccent, appearance.soundEnabled) { v ->
                onUpdateAppearance { it.copy(soundEnabled = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Alert vibration", textColor, accent, onAccent, appearance.vibrationEnabled) { v ->
                onUpdateAppearance { it.copy(vibrationEnabled = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Tap haptics", textColor, accent, onAccent, appearance.hapticsEnabled) { v ->
                onUpdateAppearance { it.copy(hapticsEnabled = v) }
            }
            HorizontalDivider(color = dividerColor)
            SettingsSwitchRow("Auto-start next phase", textColor, accent, onAccent, appearance.autoStartNextPhase) { v ->
                onUpdateAppearance { it.copy(autoStartNextPhase = v) }
            }
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onReplayGestureGuide)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gesture Guide",
                        color = textColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Replay swipes, pinch & orientation tour",
                        color = textColor.copy(alpha = 0.60f),
                        fontSize = 11.5.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Replay",
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            if (kotlin.math.abs(appearance.clockScale - 1.0f) > 0.02f || appearance.screenBrightness >= 0f) {
                HorizontalDivider(color = dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (kotlin.math.abs(appearance.clockScale - 1.0f) > 0.02f) {
                        FlaplyGhostButton(
                            onClick = onResetClockScale,
                            accentColor = accent,
                            isPrimary = false,
                            textColor = textColor,
                            cornerRadius = 14.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset Size (${(appearance.clockScale * 100).toInt()}%)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    if (appearance.screenBrightness >= 0f) {
                        FlaplyGhostButton(
                            onClick = onResetBrightness,
                            accentColor = accent,
                            isPrimary = false,
                            textColor = textColor,
                            cornerRadius = 14.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Auto Brightness", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 4. Focus Momentum
        SettingsSectionCard(cardBg = cardBg, borderColor = dividerColor, accentColor = accent) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Momentum",
                    accent = accent,
                    textColor = textColor,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${state.streakDays}d streak", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }

            val goal = appearance.dailyGoalSessions.coerceAtLeast(1)
            val progress = (state.todayFocus.completedSessions.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(64.dp)) {
                        drawArc(
                            color = textColor.copy(alpha = 0.14f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text("${state.todayFocus.completedSessions}/$goal", color = textColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("${state.todayFocus.focusMinutes} min today", color = textColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${state.completedPomodoros} total sessions", color = textColor.copy(alpha = 0.68f), fontSize = 12.sp)
                }
            }

            val maxMin = (state.last7DaysFocus.maxOfOrNull { it.focusMinutes } ?: 0).coerceAtLeast(30)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                state.last7DaysFocus.forEach { day ->
                    val frac = if (day.focusMinutes == 0) 0.08f else (day.focusMinutes.toFloat() / maxMin.toFloat()).coerceIn(0.1f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .fillMaxHeight(frac * 0.72f)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(if (day.focusMinutes > 0) accent else textColor.copy(alpha = 0.14f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(day.shortLabel.take(3), color = textColor.copy(alpha = 0.72f), fontSize = 10.sp)
                    }
                }
            }
        }

        // 5. Developer Credit & App Updates
        SettingsSectionCard(cardBg = cardBg, borderColor = dividerColor, accentColor = accent) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Flaply v${BuildConfig.VERSION_NAME}",
                        color = textColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Flip Clock & Focus • Craftkind · Built by Yahya",
                        color = textColor.copy(alpha = 0.64f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(Modifier.height(10.dp))
            val updateLabel = when (updateState) {
                is UpdateState.Checking -> "Checking GitHub Releases…"
                is UpdateState.UpToDate -> "You're up to date"
                is UpdateState.Available -> "Update ${updateState.info.tagName} available"
                is UpdateState.Downloading -> "Downloading ${updateState.info.tagName}…"
                is UpdateState.ReadyToInstall -> "${updateState.info.tagName} ready to install"
                is UpdateState.Error -> updateState.message
                UpdateState.Hidden -> "Check for updates"
            }
            val updateActionText = when (updateState) {
                is UpdateState.Checking -> "…"
                is UpdateState.Downloading -> "${(updateState.progress * 100f).toInt()}%"
                is UpdateState.Available -> "Update"
                is UpdateState.ReadyToInstall -> "Install"
                else -> "Check"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading) {
                        onCheckForUpdates()
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = if (updateState is UpdateState.Available || updateState is UpdateState.ReadyToInstall) accent else textColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = updateLabel,
                    color = textColor.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .bottomGlowGhost(
                            accentColor = accent,
                            isActive = true,
                            cornerRadius = 50.dp,
                            surfaceAlpha = 0.85f,
                            borderAlpha = 0.34f,
                            glowStrength = 0.85f
                        )
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = updateActionText,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenWhatsNew)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "What's New in v${BuildConfig.VERSION_NAME}",
                    color = textColor.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

            Spacer(Modifier.height(48.dp))
        }

        if (scrollState.value > 140) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .safeDrawingPadding()
                    .padding(end = 18.dp, bottom = 14.dp)
                    .bottomGlowGhost(
                        accentColor = accent,
                        isActive = true,
                        cornerRadius = 50.dp,
                        surfaceColor = cardBg,
                        surfaceAlpha = 0.94f,
                        borderAlpha = 0.34f,
                        glowStrength = 0.95f
                    )
                    .clickable(onClick = onBackToClock)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Clock", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Back to Clock",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    if (showSoundPicker) {
        SystemSoundPickerSheet(
            title = "Alert Sound",
            currentUri = appearance.alertSoundUri,
            systemSounds = state.systemSounds,
            accentColor = accent,
            onPreview = onPreviewSound,
            onStopPreview = onStopSoundPreview,
            onSelectSound = onSelectAlertSound,
            onDismiss = { showSoundPicker = false }
        )
    }

    if (showSaveThemeDialog) {
        SaveCustomThemeDialog(
            accentColor = accent,
            onAccent = onAccent,
            onSave = { name ->
                onSaveCustomTheme(name)
                showSaveThemeDialog = false
            },
            onDismiss = { showSaveThemeDialog = false }
        )
    }
}

private val wallpaperThumbCache = android.util.LruCache<Int, ImageBitmap>(16)
private val customThumbCache = android.util.LruCache<String, ImageBitmap>(16)

internal fun clearSettingsThumbCaches() {
    wallpaperThumbCache.evictAll()
    customThumbCache.evictAll()
}

private fun computeThumbnailSampleSize(outWidth: Int, outHeight: Int, maxEdgePx: Int = 320): Int {
    val maxEdge = maxOf(outWidth, outHeight)
    var sample = 1
    while (maxEdge / sample > maxEdgePx && sample < 64) {
        sample *= 2
    }
    return sample
}

@Composable
private fun WallpaperThemeTile(
    wallpaper: WallpaperPreset,
    selected: Boolean,
    textColor: Color,
    accent: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val drawableId = wallpaperDrawableId(wallpaper.drawableName)
    val thumb by produceState<ImageBitmap?>(
        initialValue = wallpaperThumbCache.get(drawableId),
        drawableId
    ) {
        wallpaperThumbCache.get(drawableId)?.let {
            value = it
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, drawableId, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeThumbnailSampleSize(bounds.outWidth, bounds.outHeight, 320)
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeResource(context.resources, drawableId, opts)?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null) {
            wallpaperThumbCache.put(drawableId, decoded)
            value = decoded
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 80.dp, height = 54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(wallpaper.primaryColorHex), Color(wallpaper.secondaryColorHex))
                    )
                )
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) Color(wallpaper.accentColorHex) else textColor.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = wallpaper.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(wallpaper.accentColorHex))
                    .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = wallpaper.name,
            color = if (selected) accent else textColor.copy(alpha = 0.84f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(80.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun CustomThemeSwatchTile(
    theme: CustomThemeEntry,
    selected: Boolean,
    textColor: Color,
    accent: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb by produceState<ImageBitmap?>(
        initialValue = theme.imagePath?.let { customThumbCache.get(it) },
        theme.imagePath
    ) {
        val path = theme.imagePath ?: return@produceState
        customThumbCache.get(path)?.let {
            value = it
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeThumbnailSampleSize(bounds.outWidth, bounds.outHeight, 320)
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null) {
            customThumbCache.put(path, decoded)
            value = decoded
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(theme.primaryColorHex), Color(theme.secondaryColorHex))
                    )
                )
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) Color(theme.accentColorHex) else textColor.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = theme.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                )
            }
            Text(
                text = "06",
                color = Color(theme.digitColorHex),
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Delete theme",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = theme.name,
            color = if (selected) accent else textColor.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(58.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun SaveCustomThemeDialog(
    accentColor: Color,
    onAccent: Color,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var themeName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Save Custom Theme", fontWeight = FontWeight.Bold)
        },
        text = {
            OutlinedTextField(
                value = themeName,
                onValueChange = { themeName = it },
                label = { Text("Theme name") },
                placeholder = { Text("e.g., Night Desk") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            FlaplyGhostButton(
                onClick = { onSave(themeName) },
                accentColor = accentColor,
                isPrimary = true,
                textColor = accentColor,
                cornerRadius = 12.dp
            ) {
                Text("Save", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            FlaplyGhostButton(
                onClick = onDismiss,
                accentColor = accentColor,
                isPrimary = false,
                textColor = MaterialTheme.colorScheme.onSurface,
                cornerRadius = 12.dp
            ) {
                Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun VisualStyleOptionTile(
    style: ClockVisualStyle,
    selected: Boolean,
    accent: Color,
    cardColor: Color,
    digitColor: Color,
    onClick: () -> Unit
) {
    val previewBg = when (style) {
        ClockVisualStyle.SPLIT_FLAP -> cardColor
        ClockVisualStyle.FROSTED_GLASS -> cardColor.copy(alpha = 0.34f)
        ClockVisualStyle.LIQUID_GLASS -> Color.Black.copy(alpha = 0.42f)
        ClockVisualStyle.BRUTALIST -> cardColor
        ClockVisualStyle.AIRY_MINIMAL -> Color.Transparent
        ClockVisualStyle.HERITAGE_IVORY -> Color(0xFFF4ECDB)
    }
    val previewFg = when (style) {
        ClockVisualStyle.HERITAGE_IVORY -> Color(0xFF211B16)
        else -> digitColor
    }
    val corner = when (style) {
        ClockVisualStyle.BRUTALIST -> 2.dp
        ClockVisualStyle.LIQUID_GLASS -> 18.dp
        ClockVisualStyle.HERITAGE_IVORY -> 12.dp
        else -> 15.dp
    }
    val borderMod = when {
        selected -> Modifier.border(2.2.dp, accent, RoundedCornerShape(corner))
        style == ClockVisualStyle.FROSTED_GLASS -> Modifier.border(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.62f),
                0.4f to accent.copy(alpha = 0.24f),
                1.0f to Color.White.copy(alpha = 0.08f)
            ),
            shape = RoundedCornerShape(corner)
        )
        style == ClockVisualStyle.LIQUID_GLASS -> Modifier.border(
            width = 1.4.dp,
            brush = Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.85f),
                0.35f to Color(0xFF7BEBFF).copy(alpha = 0.62f),
                0.70f to Color(0xFFFFCA82).copy(alpha = 0.55f),
                1.0f to Color.White.copy(alpha = 0.38f)
            ),
            shape = RoundedCornerShape(corner)
        )
        style == ClockVisualStyle.BRUTALIST -> Modifier.border(
            width = 1.8.dp,
            color = digitColor.copy(alpha = 0.84f),
            shape = RoundedCornerShape(corner)
        )
        style == ClockVisualStyle.HERITAGE_IVORY -> Modifier.border(
            width = 2.dp,
            color = Color(0xFF2A1F16),
            shape = RoundedCornerShape(corner)
        )
        style == ClockVisualStyle.AIRY_MINIMAL -> Modifier.border(
            width = 1.dp,
            color = digitColor.copy(alpha = 0.12f),
            shape = RoundedCornerShape(corner)
        )
        else -> Modifier.border(1.2.dp, digitColor.copy(alpha = 0.16f), RoundedCornerShape(corner))
    }

    val shadowMod = if (style == ClockVisualStyle.BRUTALIST) {
        Modifier.drawBehind {
            val offsetPx = 3.5.dp.toPx()
            val cr = corner.toPx()
            drawRoundRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset(offsetPx, offsetPx),
                size = size,
                cornerRadius = CornerRadius(cr, cr)
            )
        }
    } else Modifier

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 68.dp, height = 56.dp)
                .then(shadowMod)
                .clip(RoundedCornerShape(corner))
                .background(previewBg)
                .then(borderMod),
            contentAlignment = Alignment.Center
        ) {
            when (style) {
                ClockVisualStyle.FROSTED_GLASS -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.46f), Color.Transparent),
                                center = Offset(size.width * 0.28f, size.height * 0.28f),
                                radius = size.maxDimension * 0.65f
                            ),
                            center = Offset(size.width * 0.28f, size.height * 0.28f),
                            radius = size.maxDimension * 0.65f
                        )
                        drawRect(
                            brush = Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.28f),
                                0.45f to Color.White.copy(alpha = 0.05f),
                                1.0f to Color.White.copy(alpha = 0.10f)
                            )
                        )
                    }
                }
                ClockVisualStyle.LIQUID_GLASS -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF7CEBFF).copy(alpha = 0.45f), Color.Transparent),
                                center = Offset(size.width * 0.25f, size.height * 0.22f),
                                radius = size.maxDimension * 0.62f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFC97C).copy(alpha = 0.34f), Color.Transparent),
                                center = Offset(size.width * 0.80f, size.height * 0.82f),
                                radius = size.maxDimension * 0.52f
                            )
                        )
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.72f),
                                0.5f to Color.Transparent,
                                1.0f to Color.White.copy(alpha = 0.24f)
                            ),
                            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                            size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                            cornerRadius = CornerRadius(corner.toPx() - 2.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
                ClockVisualStyle.HERITAGE_IVORY -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color(0xFFFBF5E8),
                                0.5f to Color(0xFFF2E6CE),
                                1.0f to Color(0xFFE5D4B6)
                            )
                        )
                        // Subtle brass hinge pins
                        val pinColor = Color(0xFFC89B4B)
                        drawRoundRect(
                            color = pinColor,
                            topLeft = Offset(2.dp.toPx(), size.height * 0.5f - 4.dp.toPx()),
                            size = Size(2.5.dp.toPx(), 8.dp.toPx()),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                        drawRoundRect(
                            color = pinColor,
                            topLeft = Offset(size.width - 4.5.dp.toPx(), size.height * 0.5f - 4.dp.toPx()),
                            size = Size(2.5.dp.toPx(), 8.dp.toPx()),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }
                ClockVisualStyle.SPLIT_FLAP -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.06f),
                                0.49f to Color.Transparent,
                                0.51f to Color.Black.copy(alpha = 0.16f),
                                1.0f to Color.Black.copy(alpha = 0.08f)
                            )
                        )
                    }
                }
                ClockVisualStyle.BRUTALIST -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val m = 4.dp.toPx()
                        val t = 4.dp.toPx()
                        val c = previewFg.copy(alpha = 0.6f)
                        drawLine(c, Offset(m, m), Offset(m + t, m), 1.dp.toPx())
                        drawLine(c, Offset(m, m), Offset(m, m + t), 1.dp.toPx())
                        drawLine(c, Offset(size.width - m, size.height - m), Offset(size.width - m - t, size.height - m), 1.dp.toPx())
                        drawLine(c, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - t), 1.dp.toPx())
                        drawRect(
                            color = accent,
                            topLeft = Offset((size.width - 8.dp.toPx()) * 0.5f, 3.dp.toPx()),
                            size = Size(8.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }
                ClockVisualStyle.AIRY_MINIMAL -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = size.minDimension * 0.6f
                            )
                        )
                        drawLine(
                            color = accent.copy(alpha = 0.65f),
                            start = Offset(size.width * 0.35f, size.height - 4.dp.toPx()),
                            end = Offset(size.width * 0.65f, size.height - 4.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
            }

            Text(
                text = "06",
                color = previewFg,
                style = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = if (style == ClockVisualStyle.AIRY_MINIMAL) FontWeight.Bold else FontWeight.Black,
                    fontFamily = if (style == ClockVisualStyle.BRUTALIST) JetBrainsMonoFontFamily
                    else com.flaply.focus.ui.theme.OutfitFontFamily,
                    shadow = when (style) {
                        ClockVisualStyle.AIRY_MINIMAL, ClockVisualStyle.LIQUID_GLASS -> Shadow(color = Color.Black.copy(alpha = 0.40f), blurRadius = 10f)
                        else -> null
                    }
                )
            )
            if (style == ClockVisualStyle.SPLIT_FLAP || style == ClockVisualStyle.BRUTALIST ||
                style == ClockVisualStyle.HERITAGE_IVORY || style == ClockVisualStyle.FROSTED_GLASS ||
                style == ClockVisualStyle.LIQUID_GLASS
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .height(1.2.dp)
                        .background(previewFg.copy(alpha = 0.24f))
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = style.label,
            color = if (selected) accent else digitColor.copy(alpha = 0.78f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun SettingsActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    accent: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(textColor.copy(alpha = 0.055f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = textColor.copy(alpha = 0.65f),
                fontSize = 12.sp
            )
        }
        Text(
            text = badgeText,
            color = accent,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
        Spacer(Modifier.width(2.dp))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = accent.copy(alpha = 0.8f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    textColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = textColor.copy(alpha = 0.84f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = textColor.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    accent: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = textColor,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun SettingsSectionCard(
    cardBg: Color,
    borderColor: Color,
    accentColor: Color = borderColor,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bottomGlowGhost(
                accentColor = accentColor,
                isActive = false,
                cornerRadius = 24.dp,
                surfaceColor = cardBg,
                surfaceAlpha = cardBg.alpha.coerceAtLeast(0.88f),
                borderAlpha = 0.10f,
                glowStrength = 0.24f
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    textColor: Color,
    accent: Color,
    onAccent: Color,
    checked: Boolean,
    subtitle: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = textColor, fontSize = 14.sp)
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    color = textColor.copy(alpha = 0.62f),
                    fontSize = 12.sp
                )
            }
        }
        FlaplyGhostSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentColor = accent
        )
    }
}
