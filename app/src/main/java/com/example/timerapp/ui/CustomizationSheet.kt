package com.example.timerapp.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timerapp.model.AppPage
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.BackgroundThemePreset
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.model.FlipFontStyle
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.TimerFormatter
import com.example.timerapp.model.TimerPreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsBottomSheet(
    mode: AppPage,
    pomodoroPresets: List<PomodoroPreset>,
    selectedPomodoro: PomodoroPreset,
    timerPresets: List<TimerPreset>,
    selectedTimer: TimerPreset,
    onSelectPomodoro: (PomodoroPreset) -> Unit,
    onAddPomodoro: (name: String, focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) -> Unit,
    onDeletePomodoro: (String) -> Unit,
    onSelectTimer: (TimerPreset) -> Unit,
    onSetCustomTimer: (hours: Int, minutes: Int, seconds: Int, saveName: String?) -> Unit,
    onDeleteTimer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (mode == AppPage.POMODORO) {
                Text(
                    text = "Pomodoro Presets",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                pomodoroPresets.forEach { preset ->
                    val selected = preset.id == selectedPomodoro.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                            .clickable {
                                onSelectPomodoro(preset)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Focus ${preset.focusMinutes}m • Short ${preset.shortBreakMinutes}m • Long ${preset.longBreakMinutes}m (${preset.cyclesBeforeLongBreak}x)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preset.isCustom) {
                            IconButton(onClick = { onDeletePomodoro(preset.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset")
                            }
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected")
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                CustomPomodoroCreator(
                    onCreate = { name, focus, shortB, longB, cycles ->
                        onAddPomodoro(name, focus, shortB, longB, cycles)
                        onDismiss()
                    }
                )
            } else {
                Text(
                    text = "Timer Presets",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    timerPresets.forEach { preset ->
                        val selected = preset.id == selectedTimer.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSelectTimer(preset)
                                onDismiss()
                            },
                            label = { Text(preset.label) },
                            trailingIcon = if (preset.isCustom) {
                                {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteTimer(preset.id) }
                                    )
                                }
                            } else null
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                CustomTimerCreator(
                    onApply = { h, m, s, saveName ->
                        onSetCustomTimer(h, m, s, saveName)
                        onDismiss()
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun CustomPomodoroCreator(
    onCreate: (String, Int, Int, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var focus by remember { mutableIntStateOf(30) }
    var shortBreak by remember { mutableIntStateOf(5) }
    var longBreak by remember { mutableIntStateOf(15) }
    var cycles by remember { mutableIntStateOf(4) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Create Custom Pomodoro",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Preset name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        StepperRow("Focus (min)", focus, 1..180) { focus = it }
        StepperRow("Short break (min)", shortBreak, 1..60) { shortBreak = it }
        StepperRow("Long break (min)", longBreak, 1..90) { longBreak = it }
        StepperRow("Sessions per cycle", cycles, 1..10) { cycles = it }

        Button(
            onClick = { onCreate(name, focus, shortBreak, longBreak, cycles) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save & Use Preset")
        }
    }
}

@Composable
private fun CustomTimerCreator(
    onApply: (Int, Int, Int, String?) -> Unit
) {
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(10) }
    var seconds by remember { mutableIntStateOf(0) }
    var saveAsPreset by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Custom Duration",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CompactNumberStepper("Hours", hours, 0..23) { hours = it }
            CompactNumberStepper("Minutes", minutes, 0..59) { minutes = it }
            CompactNumberStepper("Seconds", seconds, 0..59) { seconds = it }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Save to presets")
            Switch(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it })
        }
        if (saveAsPreset) {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                label = { Text("Preset label (e.g., Tea 4m)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        val total = hours * 3600 + minutes * 60 + seconds
        Button(
            onClick = {
                val label = if (saveAsPreset) {
                    presetName.ifBlank { TimerFormatter.formatDurationReadable(total) }
                } else null
                onApply(hours, minutes, seconds, label)
            },
            enabled = total > 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (saveAsPreset) "Save & Set Timer" else "Set Timer")
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { if (value > range.first) onChange(value - 1) },
                modifier = Modifier.size(38.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) { Text("-") }
            Text(
                text = "$value",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            OutlinedButton(
                onClick = { if (value < range.last) onChange(value + 1) },
                modifier = Modifier.size(38.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) { Text("+") }
        }
    }
}

@Composable
private fun CompactNumberStepper(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = { onChange(if (value >= range.last) range.first else value + 1) },
            modifier = Modifier.size(width = 64.dp, height = 34.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) { Text("+") }
        Text(
            text = TimerFormatter.formatTwoDigits(value),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        OutlinedButton(
            onClick = { onChange(if (value <= range.first) range.last else value - 1) },
            modifier = Modifier.size(width = 64.dp, height = 34.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) { Text("-") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizationBottomSheet(
    appearance: AppearanceSettings,
    onApplyTheme: (BackgroundThemePreset) -> Unit,
    onPickImage: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickImage(uri)
        }
    }

    val customColorChoices = listOf(
        0xFF000000L, 0xFF10131A, 0xFF1E1B2E, 0xFF28161C,
        0xFF0E2924, 0xFF162742, 0xFF312214, 0xFFF2EFE9
    )
    val accentChoices = listOf(
        0xFFFF6B4AL, 0xFF56CCF2, 0xFF6FCF97, 0xFFF2C94C,
        0xFFBB6BD9, 0xFFFF85A1, 0xFFFFFFFF
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Customize Style & Desk Mode",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text("Themes", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DefaultPresets.backgroundThemes.forEach { theme ->
                    val selected = appearance.selectedThemeId == theme.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onApplyTheme(theme) }
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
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
                                    color = if (selected) Color(theme.accentColorHex) else Color.Gray.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "06",
                                color = Color(theme.digitColorHex),
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(theme.name, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Digit Typography", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlipFontStyle.entries.forEach { style ->
                    FilterChip(
                        selected = appearance.fontStyle == style,
                        onClick = { onUpdateAppearance { it.copy(fontStyle = style) } },
                        label = { Text(style.label) }
                    )
                }
            }

            // Custom Photo Background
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Choose Photo")
                }
                if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE) {
                    TextButton(onClick = onClearImage) {
                        Text("Remove")
                    }
                }
            }

            if (appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE) {
                Text("Photo Dimness: ${(appearance.imageDimAlpha * 100).toInt()}%")
                Slider(
                    value = appearance.imageDimAlpha,
                    onValueChange = { v -> onUpdateAppearance { it.copy(imageDimAlpha = v) } },
                    valueRange = 0.05f..0.85f
                )
            }

            Text("Card Opacity: ${(appearance.cardOpacity * 100).toInt()}%")
            Slider(
                value = appearance.cardOpacity,
                onValueChange = { v -> onUpdateAppearance { it.copy(cardOpacity = v) } },
                valueRange = 0.35f..1.0f
            )

            Text("Custom Solid Background", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                color = if (selected) appearance.accentColor else Color.Gray.copy(alpha = 0.5f),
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

            Text("Accent Color", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                accentChoices.forEach { hex ->
                    val selected = appearance.customAccentColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateAppearance { it.copy(customAccentColorHex = hex) }
                            }
                    )
                }
            }

            HorizontalDivider()

            SettingToggleRow(
                label = "Animate gradient & ambient glow",
                checked = appearance.animateBackground
            ) { v -> onUpdateAppearance { it.copy(animateBackground = v, ambientOrbsEnabled = v) } }

            SettingToggleRow(
                label = "Show flip-card center crease",
                checked = appearance.showFlipCrease
            ) { v -> onUpdateAppearance { it.copy(showFlipCrease = v) } }

            SettingToggleRow(
                label = "Mechanical flip click sound",
                checked = appearance.flipSoundEnabled
            ) { v -> onUpdateAppearance { it.copy(flipSoundEnabled = v) } }

            SettingToggleRow(
                label = "24-hour clock format",
                checked = appearance.use24HourClock
            ) { v -> onUpdateAppearance { it.copy(use24HourClock = v) } }

            SettingToggleRow(
                label = "Show seconds in clock mode",
                checked = appearance.showSeconds
            ) { v -> onUpdateAppearance { it.copy(showSeconds = v) } }

            SettingToggleRow(
                label = "Keep screen awake (desk mode)",
                checked = appearance.keepScreenOn
            ) { v -> onUpdateAppearance { it.copy(keepScreenOn = v) } }

            SettingToggleRow(
                label = "OLED burn-in pixel shift",
                checked = appearance.oledPixelShift
            ) { v -> onUpdateAppearance { it.copy(oledPixelShift = v) } }

            SettingToggleRow(
                label = "Alarm sound & vibration",
                checked = appearance.soundEnabled && appearance.vibrationEnabled
            ) { v -> onUpdateAppearance { it.copy(soundEnabled = v, vibrationEnabled = v) } }

            SettingToggleRow(
                label = "Haptic feedback on taps",
                checked = appearance.hapticsEnabled
            ) { v -> onUpdateAppearance { it.copy(hapticsEnabled = v) } }

            SettingToggleRow(
                label = "Auto-start next Pomodoro phase",
                checked = appearance.autoStartNextPhase
            ) { v -> onUpdateAppearance { it.copy(autoStartNextPhase = v) } }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
