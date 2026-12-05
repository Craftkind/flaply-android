package com.example.timerapp.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.timerapp.alarm.TimerOverlayService
import com.example.timerapp.model.AmbientSoundType
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.BackgroundThemePreset
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.model.FlipFontStyle
import com.example.timerapp.model.RotationMode
import com.example.timerapp.model.WallpaperPreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenSettingsPage(
    state: TimerUiState,
    onApplyTheme: (BackgroundThemePreset) -> Unit,
    onApplyWallpaper: (WallpaperPreset) -> Unit,
    onPickImage: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onSelectAmbientSound: (AmbientSoundType) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onPreviewSound: (String?) -> Unit,
    onStopSoundPreview: () -> Unit,
    onSelectAlertSound: (String?, String?) -> Unit,
    onBackToClock: () -> Unit
) {
    val appearance = state.appearance
    val textColor = appearance.digitColor
    val cardBg = appearance.cardColor.copy(alpha = 0.90f)
    val accent = appearance.accentColor

    var showSoundPicker by remember { mutableStateOf(false) }
    var showGestureTips by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasOverlayPermission by remember {
        mutableStateOf(TimerOverlayService.canDrawOverlays(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = TimerOverlayService.canDrawOverlays(context)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Playful yet crisp header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Studio & Settings",
                    color = textColor,
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "Dial in your desk vibe, sounds & gestures",
                    color = textColor.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showGestureTips = true }) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = "Gestures guide",
                        tint = textColor.copy(alpha = 0.78f)
                    )
                }
                TextButton(onClick = onBackToClock) {
                    Text("Clock", color = accent, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Back to Clock",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 1. Sound & Vibe
        SettingsSectionCard(cardBg = cardBg) {
            SectionHeader(
                icon = Icons.Rounded.MusicNote,
                title = "Sound & Vibe",
                subtitle = "Pick any system ringtone or focus soundscape",
                accent = accent,
                textColor = textColor
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(textColor.copy(alpha = 0.08f))
                    .clickable { showSoundPicker = true }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Going-Off Alert Sound",
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = appearance.alertSoundTitle,
                        color = textColor.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
                Text("Browse", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(textColor.copy(alpha = 0.08f))
                    .clickable {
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
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (hasOverlayPermission) Color(0xFF6FCF97).copy(alpha = 0.18f)
                            else accent.copy(alpha = 0.18f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = if (hasOverlayPermission) Color(0xFF6FCF97) else accent
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Floating Stop Button (Over Apps)",
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = if (hasOverlayPermission) "Active — pops up over other apps when ringing"
                        else "Tap to allow \"Display over other apps\"",
                        color = textColor.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = if (hasOverlayPermission) "On" else "Enable",
                    color = if (hasOverlayPermission) Color(0xFF6FCF97) else accent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Text(
                text = "Background Focus Soundscape",
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AmbientSoundType.entries.forEach { sound ->
                    FilterChip(
                        selected = appearance.ambientSound == sound,
                        onClick = { onSelectAmbientSound(sound) },
                        label = { Text(sound.label) }
                    )
                }
            }

            if (appearance.ambientSound != AmbientSoundType.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = textColor)
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = appearance.ambientVolume,
                        onValueChange = onAmbientVolumeChange,
                        valueRange = 0.05f..1.0f,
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

        // 2. Make It Yours (Themes & Background)
        SettingsSectionCard(cardBg = cardBg) {
            SectionHeader(
                icon = Icons.Rounded.Palette,
                title = "Make It Yours",
                subtitle = "Themes, custom photo wallpaper & digit fonts",
                accent = Color(0xFF56CCF2),
                textColor = textColor
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DefaultPresets.backgroundThemes.forEach { theme ->
                    val selected = appearance.selectedThemeId == theme.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyTheme(theme) }
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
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
                                    color = if (selected) Color(theme.accentColorHex) else textColor.copy(alpha = 0.25f),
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
                        Spacer(Modifier.height(4.dp))
                        Text(theme.name, color = textColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Text("Minimalist Wallpapers (Auto-Accent)", color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DefaultPresets.minimalistWallpapers.forEach { wp ->
                    val selected = appearance.styleType == BackgroundStyleType.WALLPAPER &&
                        appearance.wallpaperId == wp.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyWallpaper(wp) }
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 78.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color(wp.accentColorHex) else textColor.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            Image(
                                painter = painterResource(id = wallpaperDrawableId(wp.drawableName)),
                                contentDescription = wp.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(5.dp)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(wp.accentColorHex))
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(wp.name, color = textColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Custom Photo (Auto-Matches UI)")
                }
                if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE ||
                    appearance.styleType == BackgroundStyleType.WALLPAPER
                ) {
                    TextButton(onClick = onClearImage) {
                        Text("Reset", color = accent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE ||
                appearance.styleType == BackgroundStyleType.WALLPAPER
            ) {
                Text("Wallpaper Dimness: ${(appearance.imageDimAlpha * 100).toInt()}%", color = textColor, fontSize = 13.sp)
                Slider(
                    value = appearance.imageDimAlpha,
                    onValueChange = { v -> onUpdateAppearance { it.copy(imageDimAlpha = v) } },
                    valueRange = 0.05f..0.85f
                )
            }

            Text("Card Opacity: ${(appearance.cardOpacity * 100).toInt()}%", color = textColor, fontSize = 13.sp)
            Slider(
                value = appearance.cardOpacity,
                onValueChange = { v -> onUpdateAppearance { it.copy(cardOpacity = v) } },
                valueRange = 0.35f..1.0f
            )

            Text("Solid Background Color", color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                customColorChoices.forEach { hex ->
                    val selected = appearance.styleType == BackgroundStyleType.SOLID &&
                        appearance.customBgColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) accent else textColor.copy(alpha = 0.3f),
                                shape = CircleShape
                            )
                            .clickable {
                                val isLight = hex == 0xFFF2EFE9L
                                onUpdateAppearance {
                                    it.copy(
                                        selectedThemeId = "custom_solid",
                                        styleType = BackgroundStyleType.SOLID,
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

            Text("Accent Highlight", color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                accentChoices.forEach { hex ->
                    val selected = appearance.customAccentColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) textColor else textColor.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateAppearance { it.copy(customAccentColorHex = hex) }
                            }
                    )
                }
            }

            Text("Flip Digit Font", color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlipFontStyle.entries.forEach { style ->
                    FilterChip(
                        selected = appearance.fontStyle == style,
                        onClick = { onUpdateAppearance { it.copy(fontStyle = style) } },
                        label = { Text(style.label) }
                    )
                }
            }
        }

        // 3. Orientation & Desk Behavior
        SettingsSectionCard(cardBg = cardBg) {
            SectionHeader(
                icon = Icons.Rounded.Tune,
                title = "Desk Behavior",
                subtitle = "Rotation, screen-on lock & flip feel",
                accent = Color(0xFF6FCF97),
                textColor = textColor
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = textColor.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Screen Orientation", color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RotationMode.entries.forEach { rot ->
                    FilterChip(
                        selected = appearance.rotationMode == rot,
                        onClick = { onUpdateAppearance { it.copy(rotationMode = rot) } },
                        label = { Text(rot.label) }
                    )
                }
            }

            SettingsSwitchRow("Animate gradient & ambient glow", textColor, appearance.animateBackground) { v ->
                onUpdateAppearance { it.copy(animateBackground = v, ambientOrbsEnabled = v) }
            }
            SettingsSwitchRow("Classic flip-card center crease", textColor, appearance.showFlipCrease) { v ->
                onUpdateAppearance { it.copy(showFlipCrease = v) }
            }
            SettingsSwitchRow("Mechanical flip click sound", textColor, appearance.flipSoundEnabled) { v ->
                onUpdateAppearance { it.copy(flipSoundEnabled = v) }
            }
            SettingsSwitchRow("24-hour clock format", textColor, appearance.use24HourClock) { v ->
                onUpdateAppearance { it.copy(use24HourClock = v) }
            }
            SettingsSwitchRow("Show seconds on Clock", textColor, appearance.showSeconds) { v ->
                onUpdateAppearance { it.copy(showSeconds = v) }
            }
            SettingsSwitchRow("Keep screen awake on desk", textColor, appearance.keepScreenOn) { v ->
                onUpdateAppearance { it.copy(keepScreenOn = v) }
            }
            SettingsSwitchRow("OLED burn-in pixel shift", textColor, appearance.oledPixelShift) { v ->
                onUpdateAppearance { it.copy(oledPixelShift = v) }
            }
            SettingsSwitchRow("Alert sound when finished", textColor, appearance.soundEnabled) { v ->
                onUpdateAppearance { it.copy(soundEnabled = v) }
            }
            SettingsSwitchRow("Vibrate on alert", textColor, appearance.vibrationEnabled) { v ->
                onUpdateAppearance { it.copy(vibrationEnabled = v) }
            }
            SettingsSwitchRow("Tactile haptics on taps", textColor, appearance.hapticsEnabled) { v ->
                onUpdateAppearance { it.copy(hapticsEnabled = v) }
            }
            SettingsSwitchRow("Auto-start next Pomodoro phase", textColor, appearance.autoStartNextPhase) { v ->
                onUpdateAppearance { it.copy(autoStartNextPhase = v) }
            }
        }

        // 4. Focus Insights
        SettingsSectionCard(cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Your Momentum",
                    subtitle = "Daily focus progress & 7-day history",
                    accent = Color(0xFFF2C94C),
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
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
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
                Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(66.dp)) {
                        drawArc(
                            color = textColor.copy(alpha = 0.15f),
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
                    Text("${state.todayFocus.focusMinutes} min focused today", color = textColor, fontWeight = FontWeight.Bold)
                    Text("Total completed sessions: ${state.completedPomodoros}", color = textColor.copy(alpha = 0.7f), fontSize = 12.sp)
                }
            }

            val maxMin = (state.last7DaysFocus.maxOfOrNull { it.focusMinutes } ?: 0).coerceAtLeast(30)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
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
                                .background(if (day.focusMinutes > 0) accent else textColor.copy(alpha = 0.15f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(day.shortLabel.take(3), color = textColor.copy(alpha = 0.75f), fontSize = 10.sp)
                    }
                }
            }
        }

        // 5. Developer Credit
        SettingsSectionCard(cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = accent)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Built by Yahya",
                        color = textColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Tock • Minimalist Desk Clock, Focus & Alarms • 100% Ad-Free",
                        color = textColor.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showSoundPicker) {
        SystemSoundPickerSheet(
            title = "Timer & Pomodoro Alert Sound",
            currentUri = appearance.alertSoundUri,
            systemSounds = state.systemSounds,
            accentColor = accent,
            onPreview = onPreviewSound,
            onStopPreview = onStopSoundPreview,
            onSelectSound = onSelectAlertSound,
            onDismiss = { showSoundPicker = false }
        )
    }

    if (showGestureTips) {
        GestureTipsDialog(
            accentColor = accent,
            onDismiss = { showGestureTips = false }
        )
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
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
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = textColor,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = subtitle,
                color = textColor.copy(alpha = 0.65f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    cardBg: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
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
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = textColor, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
