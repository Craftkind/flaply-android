package com.example.timerapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.timerapp.R
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.FlipFontStyle

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_extrabold, FontWeight.Bold),
    Font(R.font.outfit_extrabold, FontWeight.ExtraBold),
    Font(R.font.outfit_extrabold, FontWeight.Black)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_medium, FontWeight.Normal),
    Font(R.font.plus_jakarta_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_bold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_bold, FontWeight.ExtraBold),
    Font(R.font.plus_jakarta_bold, FontWeight.Black)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk_bold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
    Font(R.font.space_grotesk_bold, FontWeight.Black)
)

val InstrumentSerifFontFamily = FontFamily(
    Font(R.font.instrument_serif_regular, FontWeight.Normal),
    Font(R.font.instrument_serif_regular, FontWeight.Bold),
    Font(R.font.instrument_serif_regular, FontWeight.Black)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono_bold, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
    Font(R.font.jetbrains_mono_bold, FontWeight.Black)
)

fun FlipFontStyle.toFontFamily(): FontFamily = when (this) {
    FlipFontStyle.OUTFIT -> OutfitFontFamily
    FlipFontStyle.PLUS_JAKARTA -> PlusJakartaFontFamily
    FlipFontStyle.SPACE_GROTESK -> SpaceGroteskFontFamily
    FlipFontStyle.INSTRUMENT_SERIF -> InstrumentSerifFontFamily
    FlipFontStyle.JETBRAINS_MONO -> JetBrainsMonoFontFamily
}

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun TimerAppTheme(
    appearance: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    val accent = appearance.accentColor
    val onAccent = if (accent.luminance() > 0.45f) Color.Black else Color.White
    val isLight = appearance.cardColor.luminance() > 0.55f

    val scheme = if (isLight) {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            onSecondary = onAccent,
            primaryContainer = accent.copy(alpha = 0.18f),
            onPrimaryContainer = Color(0xFF18181B),
            secondaryContainer = accent.copy(alpha = 0.18f),
            onSecondaryContainer = Color(0xFF18181B),
            surface = Color(0xFFF6F4EE),
            onSurface = Color(0xFF18181B),
            surfaceVariant = Color(0xFFE7E3DA),
            onSurfaceVariant = Color(0xFF52525B),
            background = appearance.backgroundPrimary,
            onBackground = appearance.digitColor,
            outline = Color(0xFF18181B).copy(alpha = 0.2f)
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            onSecondary = onAccent,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = appearance.digitColor,
            secondaryContainer = accent.copy(alpha = 0.22f),
            onSecondaryContainer = appearance.digitColor,
            surface = appearance.cardColor,
            onSurface = appearance.digitColor,
            surfaceVariant = appearance.digitColor.copy(alpha = 0.09f),
            onSurfaceVariant = appearance.digitColor.copy(alpha = 0.68f),
            background = appearance.backgroundPrimary,
            onBackground = appearance.digitColor,
            outline = appearance.digitColor.copy(alpha = 0.22f)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        content = content
    )
}
