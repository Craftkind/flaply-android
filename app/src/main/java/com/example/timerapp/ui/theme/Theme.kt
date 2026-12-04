package com.example.timerapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF6B4A),
    onPrimary = Color.Black,
    surface = Color(0xFF141414),
    background = Color.Black,
    onSurface = Color(0xFFF5F5F7),
    onBackground = Color(0xFFF5F5F7)
)

@Composable
fun TimerAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
