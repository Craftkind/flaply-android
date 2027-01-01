package com.flaply.focus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.flaply.focus.model.contrastContentColor
import kotlinx.coroutines.launch

@Composable
fun PomodoroIntroDialog(
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val popScale = remember { Animatable(0.93f) }
    val popAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            popAlpha.animateTo(1f, animationSpec = tween(200, easing = FastOutSlowInEasing))
        }
        launch {
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 420.dp)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                    alpha = popAlpha.value
                }
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF14161C))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = 0.16f))
                            .padding(horizontal = 11.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "FOCUS CONTROLS",
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.0.sp
                        )
                    }
                    Text(
                        text = "Pomodoro",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Visual 2-card control diagram matching the real Flaply board
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniFlipCardGuideTile(
                        digits = "25",
                        title = "Tap to Reset",
                        subtitle = "Minutes card",
                        accentColor = Color.White.copy(alpha = 0.65f),
                        highlighted = false,
                        modifier = Modifier.weight(1f)
                    )
                    MiniFlipCardGuideTile(
                        digits = "00",
                        title = "Tap · Start / Pause",
                        subtitle = "Hold · Presets",
                        accentColor = accentColor,
                        highlighted = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Scannable focus rhythm strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RhythmStepPill("25m", "Focus", accentColor, Modifier.weight(1f))
                    Text("→", color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp)
                    RhythmStepPill("5m", "Break", Color(0xFF56CCF2), Modifier.weight(1f))
                    Text("→", color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp)
                    RhythmStepPill("15m", "4th Round", Color(0xFF6FCF97), Modifier.weight(1f))
                }

                FlaplyGhostButton(
                    onClick = onDismiss,
                    accentColor = accentColor,
                    isPrimary = true,
                    textColor = accentColor,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Start Focusing", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun MiniFlipCardGuideTile(
    digits: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1D2028))
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accentColor.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E1015)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = digits,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(Color.Black.copy(alpha = 0.75f))
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = if (highlighted) accentColor else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RhythmStepPill(
    duration: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = duration,
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun GestureTipsDialog(
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val popScale = remember { Animatable(0.88f) }
    LaunchedEffect(Unit) {
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            tonalElevation = 10.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Swipe & Tap Guide",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Flaply stays completely full-screen—everything works with smooth gestures:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("• Swipe from left on Clock → Settings", style = MaterialTheme.typography.bodyMedium)
                Text("• Swipe right-to-left → Pomodoro → Timer → Alarms", style = MaterialTheme.typography.bodyMedium)
                Text("• Tap the seconds box → Start or Pause", style = MaterialTheme.typography.bodyMedium)
                Text("• Tap the minutes box → Reset", style = MaterialTheme.typography.bodyMedium)
                Text("• Hold the seconds box → Open Presets", style = MaterialTheme.typography.bodyMedium)
                Text("• Hold & drag preset chips → Reorder anytime", style = MaterialTheme.typography.bodyMedium)
                Text("• Switching back to Clock keeps timers running!", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)

                Spacer(Modifier.height(4.dp))
                FlaplyGhostButton(
                    onClick = onDismiss,
                    accentColor = accentColor,
                    isPrimary = true,
                    textColor = accentColor,
                    cornerRadius = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Nice, got it", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun OverlayPermissionDialog(
    accentColor: Color,
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    val popScale = remember { Animatable(0.88f) }
    LaunchedEffect(Unit) {
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            tonalElevation = 10.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Floating Stop Button",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Allow \"Display over other apps\" so when a timer finishes while you're using another app, a sleek Stop button floats right on screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlaplyGhostButton(
                        onClick = onDismiss,
                        accentColor = accentColor,
                        isPrimary = false,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Not now", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    FlaplyGhostButton(
                        onClick = onAllow,
                        accentColor = accentColor,
                        isPrimary = true,
                        textColor = accentColor,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Allow", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
