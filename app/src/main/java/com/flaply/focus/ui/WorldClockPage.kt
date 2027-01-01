package com.flaply.focus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.ClockVisualStyle
import com.flaply.focus.model.OnlineCitySearchService
import com.flaply.focus.model.SolarTimes
import com.flaply.focus.model.WorldCity
import com.flaply.focus.model.WorldCityCatalog
import com.flaply.focus.model.WorldClockSolarHelper
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.model.readableAccentOnSurface
import com.flaply.focus.ui.theme.toFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private const val MAX_SCRUB_MINUTES = 720 // +/- 12 hours

private enum class PickerTarget {
    REMOTE,
    LOCAL
}

private data class CityClockSnapshot(
    val hourDigits: String,
    val minuteDigits: String,
    val meridiem: String,
    val weekdayShort: String,
    val dateShort: String,
    val minuteOfDay: Int,
    val tzOffsetMinutes: Int,
    val solar: SolarTimes,
    val calendar: Calendar
)

private fun buildCitySnapshot(
    city: WorldCity,
    epochMillis: Long,
    use24Hour: Boolean,
    symbols: DateFormatSymbols
): CityClockSnapshot {
    val zone = TimeZone.getTimeZone(city.zoneId)
    val cal = Calendar.getInstance(zone).apply { timeInMillis = epochMillis }
    val h24 = cal.get(Calendar.HOUR_OF_DAY)
    val m = cal.get(Calendar.MINUTE)
    val (hourStr, meridiem) = if (use24Hour) {
        h24.toString().padStart(2, '0') to "24H"
    } else {
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        h12.toString().padStart(2, '0') to if (h24 < 12) "AM" else "PM"
    }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val mon = cal.get(Calendar.MONTH)
    val dom = cal.get(Calendar.DAY_OF_MONTH)
    return CityClockSnapshot(
        hourDigits = hourStr,
        minuteDigits = m.toString().padStart(2, '0'),
        meridiem = meridiem,
        weekdayShort = symbols.shortWeekdays[dow].uppercase(Locale.getDefault()),
        dateShort = "${symbols.shortMonths[mon].uppercase(Locale.getDefault())} $dom",
        minuteOfDay = h24 * 60 + m,
        tzOffsetMinutes = zone.getOffset(epochMillis) / 60_000,
        solar = WorldClockSolarHelper.compute(city, epochMillis, zone),
        calendar = cal
    )
}

@Composable
fun FullScreenWorldClockPage(
    state: TimerUiState,
    onSelectRemoteCity: (String) -> Unit,
    onSelectLocalCity: (String) -> Unit,
    onAddCustomCity: (WorldCity, selectAsLocal: Boolean) -> Unit,
    onRemoveCustomCity: (String) -> Unit,
    onDigitFlip: () -> Unit
) {
    val appearance = state.appearance
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val symbols = remember { DateFormatSymbols.getInstance(Locale.getDefault()) }

    var scrubMinutes by remember { mutableIntStateOf(0) }
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }

    val previewEpochMs = state.clockEpochMs + scrubMinutes * 60_000L
    val previewMinuteBucket = previewEpochMs / 60_000L
    val allCities = remember(state.customWorldCities) {
        WorldCityCatalog.allCities(state.customWorldCities)
    }

    val localCity = remember(state.worldClockLocalCityId, state.customWorldCities, previewMinuteBucket / 60L) {
        WorldCityCatalog.resolveLocalCity(
            savedLocalCityId = state.worldClockLocalCityId,
            nowEpochMs = previewEpochMs,
            customCities = state.customWorldCities
        )
    }
    val remoteCity = remember(state.worldClockCityId, state.customWorldCities, localCity.id, localCity.zoneId) {
        WorldCityCatalog.resolveRemoteCity(
            savedCityId = state.worldClockCityId,
            localCity = localCity,
            customCities = state.customWorldCities
        )
    }

    val localSnap = remember(localCity, previewMinuteBucket, appearance.use24HourClock) {
        buildCitySnapshot(localCity, previewEpochMs, appearance.use24HourClock, symbols)
    }
    val remoteSnap = remember(remoteCity, previewMinuteBucket, appearance.use24HourClock) {
        buildCitySnapshot(remoteCity, previewEpochMs, appearance.use24HourClock, symbols)
    }
    val diffMinutes = remoteSnap.tzOffsetMinutes - localSnap.tzOffsetMinutes
    val dayShiftLabel = remember(localSnap.calendar, remoteSnap.calendar) {
        WorldClockSolarHelper.formatDayShift(localSnap.calendar, remoteSnap.calendar)
    }

    val fontFamily = appearance.fontStyle.toFontFamily()
    val isLightCard = appearance.cardColor.luminance() > 0.45f
    val panelBg = if (appearance.styleType == BackgroundStyleType.WALLPAPER) {
        appearance.cardColor.copy(alpha = (appearance.cardOpacity + 0.30f).coerceIn(0.64f, 0.92f))
    } else {
        appearance.cardColor.copy(alpha = appearance.cardOpacity.coerceIn(0.84f, 1f))
    }
    val digitCardColor = if (appearance.styleType == BackgroundStyleType.WALLPAPER) {
        appearance.cardColor.copy(alpha = (appearance.cardOpacity + 0.14f).coerceIn(0.46f, 0.85f))
    } else {
        lerp(appearance.cardColor, appearance.digitColor, if (isLightCard) 0.04f else 0.06f)
    }
    val hingeColor = appearance.backgroundPrimary.copy(alpha = 0.82f)
    val textColor = appearance.digitColor
    val mutedText = textColor.copy(alpha = 0.62f)
    val accent = readableAccentOnSurface(appearance.accentColor, isLightCard)
    val panelRadius = if (appearance.visualStyle == ClockVisualStyle.BRUTALIST) 8.dp else 24.dp
    val flipCornerRadius = if (appearance.visualStyle == ClockVisualStyle.BRUTALIST) 4.dp else 16.dp
    val flipDurationMs = when (appearance.visualStyle) {
        ClockVisualStyle.HERITAGE_IVORY -> 400
        ClockVisualStyle.BRUTALIST -> 300
        else -> 360
    }

    // Riffle-to-set city cycling helper
    val riffleStepPx = with(density) { 48.dp.toPx() }
    var riffleAccumPx by remember { mutableFloatStateOf(0f) }
    fun stepRemoteCity(delta: Int) {
        if (allCities.isEmpty()) return
        val idx = allCities.indexOfFirst { it.id == remoteCity.id }.takeIf { it >= 0 } ?: 0
        val nextCity = allCities[Math.floorMod(idx + delta, allCities.size)]
        if (appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onSelectRemoteCity(nextCity.id)
    }

    BackHandler(enabled = pickerTarget != null) {
        pickerTarget = null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val isLandscape = maxWidth > maxHeight

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp)
        ) {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorldCityBoardCard(
                        city = localCity,
                        snapshot = localSnap,
                        badgeText = "HOME",
                        subBadge = if (state.worldClockLocalCityId.isEmpty()) "AUTO" else "",
                        showRiffleHint = false,
                        panelBg = panelBg,
                        digitCardColor = digitCardColor,
                        hingeColor = hingeColor,
                        textColor = textColor,
                        mutedText = mutedText,
                        accentColor = accent,
                        appearance = appearance,
                        fontFamily = fontFamily,
                        panelRadius = panelRadius,
                        flipCornerRadius = flipCornerRadius,
                        flipDurationMs = flipDurationMs,
                        onOpenPicker = { pickerTarget = PickerTarget.LOCAL },
                        onDigitFlip = onDigitFlip,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    WorldCityBoardCard(
                        city = remoteCity,
                        snapshot = remoteSnap,
                        badgeText = WorldClockSolarHelper.formatOffsetDiff(diffMinutes),
                        subBadge = dayShiftLabel,
                        showRiffleHint = true,
                        panelBg = panelBg,
                        digitCardColor = digitCardColor,
                        hingeColor = hingeColor,
                        textColor = textColor,
                        mutedText = mutedText,
                        accentColor = accent,
                        appearance = appearance,
                        fontFamily = fontFamily,
                        panelRadius = panelRadius,
                        flipCornerRadius = flipCornerRadius,
                        flipDurationMs = flipDurationMs,
                        onOpenPicker = { pickerTarget = PickerTarget.REMOTE },
                        onDigitFlip = onDigitFlip,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(remoteCity.id, allCities.size, riffleStepPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { riffleAccumPx = 0f },
                                    onDragEnd = { riffleAccumPx = 0f },
                                    onDragCancel = { riffleAccumPx = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        riffleAccumPx += dragAmount
                                        if (riffleAccumPx <= -riffleStepPx) {
                                            riffleAccumPx += riffleStepPx
                                            stepRemoteCity(+1)
                                        } else if (riffleAccumPx >= riffleStepPx) {
                                            riffleAccumPx -= riffleStepPx
                                            stepRemoteCity(-1)
                                        }
                                    }
                                )
                            }
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorldCityBoardCard(
                        city = localCity,
                        snapshot = localSnap,
                        badgeText = "HOME",
                        subBadge = if (state.worldClockLocalCityId.isEmpty()) "AUTO" else "",
                        showRiffleHint = false,
                        panelBg = panelBg,
                        digitCardColor = digitCardColor,
                        hingeColor = hingeColor,
                        textColor = textColor,
                        mutedText = mutedText,
                        accentColor = accent,
                        appearance = appearance,
                        fontFamily = fontFamily,
                        panelRadius = panelRadius,
                        flipCornerRadius = flipCornerRadius,
                        flipDurationMs = flipDurationMs,
                        onOpenPicker = { pickerTarget = PickerTarget.LOCAL },
                        onDigitFlip = onDigitFlip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    WorldCityBoardCard(
                        city = remoteCity,
                        snapshot = remoteSnap,
                        badgeText = WorldClockSolarHelper.formatOffsetDiff(diffMinutes),
                        subBadge = dayShiftLabel,
                        showRiffleHint = true,
                        panelBg = panelBg,
                        digitCardColor = digitCardColor,
                        hingeColor = hingeColor,
                        textColor = textColor,
                        mutedText = mutedText,
                        accentColor = accent,
                        appearance = appearance,
                        fontFamily = fontFamily,
                        panelRadius = panelRadius,
                        flipCornerRadius = flipCornerRadius,
                        flipDurationMs = flipDurationMs,
                        onOpenPicker = { pickerTarget = PickerTarget.REMOTE },
                        onDigitFlip = onDigitFlip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pointerInput(remoteCity.id, allCities.size, riffleStepPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { riffleAccumPx = 0f },
                                    onDragEnd = { riffleAccumPx = 0f },
                                    onDragCancel = { riffleAccumPx = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        riffleAccumPx += dragAmount
                                        if (riffleAccumPx <= -riffleStepPx) {
                                            riffleAccumPx += riffleStepPx
                                            stepRemoteCity(+1)
                                        } else if (riffleAccumPx >= riffleStepPx) {
                                            riffleAccumPx -= riffleStepPx
                                            stepRemoteCity(-1)
                                        }
                                    }
                                )
                            }
                    )
                }
            }

            TimeZoneScrubberBar(
                scrubMinutes = scrubMinutes,
                panelBg = panelBg,
                textColor = textColor,
                mutedText = mutedText,
                accentColor = accent,
                panelRadius = panelRadius,
                isLandscape = isLandscape,
                onScrubChange = { next ->
                    val prevHour = scrubMinutes / 60
                    val nextHour = next / 60
                    if (prevHour != nextHour && appearance.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scrubMinutes = next
                },
                onResetNow = {
                    if (appearance.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scrubMinutes = 0
                }
            )
        }

        AnimatedVisibility(
            visible = pickerTarget != null,
            enter = fadeIn(tween(200)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.96f),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.97f)
        ) {
            val activeTarget = pickerTarget ?: PickerTarget.REMOTE
            SolariCityPickerOverlay(
                initialTarget = activeTarget,
                localCity = localCity,
                remoteCity = remoteCity,
                localSavedId = state.worldClockLocalCityId,
                customCities = state.customWorldCities,
                previewEpochMs = previewEpochMs,
                use24Hour = appearance.use24HourClock,
                cardColor = lerp(appearance.backgroundPrimary, appearance.cardColor, 0.96f),
                textColor = textColor,
                mutedText = mutedText,
                accentColor = accent,
                fontFamily = fontFamily,
                hapticsEnabled = appearance.hapticsEnabled,
                panelRadius = panelRadius,
                onSelectCity = { target, cityId ->
                    if (target == PickerTarget.REMOTE) {
                        onSelectRemoteCity(cityId)
                    } else {
                        onSelectLocalCity(cityId)
                    }
                    pickerTarget = null
                },
                onAddCustomCity = { target, city ->
                    onAddCustomCity(city, target == PickerTarget.LOCAL)
                    pickerTarget = null
                },
                onRemoveCustomCity = onRemoveCustomCity,
                onDismiss = { pickerTarget = null }
            )
        }
    }
}

@Composable
private fun WorldCityBoardCard(
    city: WorldCity,
    snapshot: CityClockSnapshot,
    badgeText: String,
    subBadge: String,
    showRiffleHint: Boolean,
    panelBg: Color,
    digitCardColor: Color,
    hingeColor: Color,
    textColor: Color,
    mutedText: Color,
    accentColor: Color,
    appearance: AppearanceSettings,
    fontFamily: FontFamily,
    panelRadius: Dp,
    flipCornerRadius: Dp,
    flipDurationMs: Int,
    onOpenPicker: () -> Unit,
    onDigitFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDaylight = snapshot.solar.isDaylightAt(snapshot.minuteOfDay)
    val daylightColor = if (isDaylight) Color(0xFFFFB74D) else Color(0xFF7FA6E8)
    val sunFraction = snapshot.solar.sunFractionAt(snapshot.minuteOfDay)
    val daylightDurMin = snapshot.solar.daylightDurationMinutes()
    val daylightText = when {
        snapshot.solar.isPolarDay -> "24H DAYLIGHT"
        snapshot.solar.isPolarNight -> "POLAR NIGHT"
        isDaylight -> "DAY · ${daylightDurMin / 60}H ${daylightDurMin % 60}M"
        else -> "NIGHT · ${daylightDurMin / 60}H DAY"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(panelRadius))
            .background(panelBg)
            .border(1.dp, textColor.copy(alpha = 0.14f), RoundedCornerShape(panelRadius))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenPicker)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = city.code,
                        color = accentColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                }
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = city.name.uppercase(Locale.getDefault()),
                        color = textColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${snapshot.weekdayShort} · ${snapshot.dateShort}" +
                            if (subBadge.isNotEmpty() && subBadge != "TODAY") " · $subBadge" else "",
                        color = if (subBadge == "TOMORROW" || subBadge == "YESTERDAY") accentColor else mutedText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (showRiffleHint) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = "Swipe vertically to cycle cities",
                        tint = mutedText,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(textColor.copy(alpha = 0.08f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = textColor.copy(alpha = 0.88f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlipCard(
                value = snapshot.hourDigits,
                cardColor = digitCardColor,
                digitColor = textColor,
                hingeColor = hingeColor,
                fontFamily = fontFamily,
                showFlipCrease = appearance.showFlipCrease,
                flipDurationMs = flipDurationMs,
                cornerTextColor = mutedText,
                accentColor = accentColor,
                isFinished = false,
                onFlipStarted = onDigitFlip,
                visualStyle = appearance.visualStyle,
                topLeftText = snapshot.meridiem,
                showLabels = true,
                cornerRadius = flipCornerRadius,
                onTapCard = onOpenPicker,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            FlipCard(
                value = snapshot.minuteDigits,
                cardColor = digitCardColor,
                digitColor = textColor,
                hingeColor = hingeColor,
                fontFamily = fontFamily,
                showFlipCrease = appearance.showFlipCrease,
                flipDurationMs = flipDurationMs,
                cornerTextColor = mutedText,
                accentColor = accentColor,
                isFinished = false,
                onFlipStarted = onDigitFlip,
                visualStyle = appearance.visualStyle,
                topRightText = if (isDaylight) "DAY" else "NIGHT",
                showLabels = true,
                cornerRadius = flipCornerRadius,
                onTapCard = onOpenPicker,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        SolarDaylightStrip(
            solar = snapshot.solar,
            minuteOfDay = snapshot.minuteOfDay,
            sunFraction = sunFraction,
            isDaylight = isDaylight,
            daylightColor = daylightColor,
            statusLabel = daylightText,
            use24Hour = appearance.use24HourClock,
            textColor = textColor,
            mutedText = mutedText
        )
    }
}

@Composable
private fun SolarDaylightStrip(
    solar: SolarTimes,
    minuteOfDay: Int,
    sunFraction: Float?,
    isDaylight: Boolean,
    daylightColor: Color,
    statusLabel: String,
    use24Hour: Boolean,
    textColor: Color,
    mutedText: Color
) {
    val sunriseStr = if (solar.isPolarDay || solar.isPolarNight) "--:--"
    else WorldClockSolarHelper.formatMinutesOfDay(solar.sunriseMin, use24Hour)
    val sunsetStr = if (solar.isPolarDay || solar.isPolarNight) "--:--"
    else WorldClockSolarHelper.formatMinutesOfDay(solar.sunsetMin, use24Hour)
    val dayProgress24h = (Math.floorMod(minuteOfDay, 1440) / 1440f).coerceIn(0f, 1f)
    val srFrac = (solar.sunriseMin / 1440f).coerceIn(0f, 1f)
    val ssFrac = (solar.sunsetMin / 1440f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LightMode,
                    contentDescription = "Sunrise",
                    tint = Color(0xFFFFB74D).copy(alpha = if (isDaylight) 0.95f else 0.58f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = sunriseStr,
                    color = mutedText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Text(
                text = statusLabel,
                color = daylightColor.copy(alpha = 0.95f),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = sunsetStr,
                    color = mutedText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = "Sunset",
                    tint = Color(0xFF8AB4F8).copy(alpha = if (!isDaylight) 0.95f else 0.58f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val h = size.height
            val trackH = 4.dp.toPx()
            val trackY = (h - trackH) * 0.5f
            val r = CornerRadius(trackH * 0.5f, trackH * 0.5f)
            drawRoundRect(
                color = textColor.copy(alpha = 0.14f),
                topLeft = Offset(0f, trackY),
                size = Size(size.width, trackH),
                cornerRadius = r
            )
            if (solar.isPolarDay) {
                drawRoundRect(
                    color = Color(0xFFFFB74D).copy(alpha = 0.72f),
                    topLeft = Offset(0f, trackY),
                    size = Size(size.width, trackH),
                    cornerRadius = r
                )
            } else if (!solar.isPolarNight) {
                val startX = srFrac * size.width
                val endX = ssFrac * size.width
                if (endX > startX) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            0f to Color(0xFFFF9A44).copy(alpha = 0.55f),
                            0.5f to Color(0xFFFFD166).copy(alpha = 0.85f),
                            1f to Color(0xFFFF7A59).copy(alpha = 0.55f),
                            startX = startX,
                            endX = endX
                        ),
                        topLeft = Offset(startX, trackY),
                        size = Size(endX - startX, trackH),
                        cornerRadius = r
                    )
                }
            }
            val markerX = (dayProgress24h * size.width).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
            val markerColor = if (sunFraction != null) Color(0xFFFFE082) else Color(0xFF9AC2FF)
            drawCircle(color = markerColor.copy(alpha = 0.30f), radius = 5.5.dp.toPx(), center = Offset(markerX, h * 0.5f))
            drawCircle(color = markerColor, radius = 3.2.dp.toPx(), center = Offset(markerX, h * 0.5f))
        }
    }
}

@Composable
private fun TimeZoneScrubberBar(
    scrubMinutes: Int,
    panelBg: Color,
    textColor: Color,
    mutedText: Color,
    accentColor: Color,
    panelRadius: Dp,
    isLandscape: Boolean,
    onScrubChange: (Int) -> Unit,
    onResetNow: () -> Unit
) {
    var trackWidthPx by remember { mutableIntStateOf(1) }
    val isLive = scrubMinutes == 0
    val offsetLabel = if (isLive) {
        "LIVE · SCRUB ±12H"
    } else {
        "PREVIEW ${WorldClockSolarHelper.formatOffsetDiff(scrubMinutes)}"
    }

    fun updateFromX(xPx: Float) {
        val frac = (xPx / trackWidthPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val rawMinutes = ((frac * 2f - 1f) * MAX_SCRUB_MINUTES).roundToInt()
        val snapped = ((rawMinutes + (if (rawMinutes >= 0) 7 else -7)) / 15) * 15
        onScrubChange(snapped.coerceIn(-MAX_SCRUB_MINUTES, MAX_SCRUB_MINUTES))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(panelRadius))
            .background(panelBg)
            .border(
                1.dp,
                if (isLive) textColor.copy(alpha = 0.14f) else accentColor.copy(alpha = 0.48f),
                RoundedCornerShape(panelRadius)
            )
            .padding(horizontal = 14.dp, vertical = if (isLandscape) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isLive) Color(0xFF4ADE80) else accentColor)
                )
                Text(
                    text = offsetLabel,
                    color = if (isLive) mutedText else accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
            }
            if (!isLive) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .clickable(onClick = onResetNow)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Reset to live time",
                        tint = accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "NOW",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = "−12H   0   +12H",
                    color = mutedText.copy(alpha = 0.72f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 26.dp else 32.dp)
                .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) { detectTapGestures { offset -> updateFromX(offset.x) } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val thumbFrac = (scrubMinutes.toFloat() / MAX_SCRUB_MINUTES.toFloat()) * 0.5f + 0.5f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cy = h * 0.5f
                val padX = 8.dp.toPx()
                val usableW = (w - padX * 2f).coerceAtLeast(1f)
                drawLine(
                    color = textColor.copy(alpha = 0.14f),
                    start = Offset(padX, cy),
                    end = Offset(padX + usableW, cy),
                    strokeWidth = 1.4.dp.toPx()
                )
                val centerX = padX + usableW * 0.5f
                val thumbX = padX + usableW * thumbFrac
                if (!isLive) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.85f),
                        start = Offset(centerX, cy),
                        end = Offset(thumbX, cy),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                for (i in 0..24) {
                    val tx = padX + (i / 24f) * usableW
                    val isCenter = i == 12
                    val isMajor = i % 6 == 0
                    val tickHalfH = when {
                        isCenter -> 10.dp.toPx()
                        isMajor -> 7.dp.toPx()
                        else -> 4.dp.toPx()
                    }
                    val tickColor = when {
                        isCenter -> accentColor
                        isMajor -> textColor.copy(alpha = 0.48f)
                        else -> textColor.copy(alpha = 0.22f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(tx, cy - tickHalfH),
                        end = Offset(tx, cy + tickHalfH),
                        strokeWidth = if (isCenter) 2.2.dp.toPx() else 1.2.dp.toPx()
                    )
                }
                drawCircle(color = accentColor.copy(alpha = 0.24f), radius = 11.dp.toPx(), center = Offset(thumbX, cy))
                drawCircle(color = if (isLive) textColor else accentColor, radius = 6.dp.toPx(), center = Offset(thumbX, cy))
            }
        }
    }
}

@Composable
private fun SolariCityPickerOverlay(
    initialTarget: PickerTarget,
    localCity: WorldCity,
    remoteCity: WorldCity,
    localSavedId: String,
    customCities: List<WorldCity>,
    previewEpochMs: Long,
    use24Hour: Boolean,
    cardColor: Color,
    textColor: Color,
    mutedText: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    hapticsEnabled: Boolean,
    panelRadius: Dp,
    onSelectCity: (PickerTarget, String) -> Unit,
    onAddCustomCity: (PickerTarget, WorldCity) -> Unit,
    onRemoveCustomCity: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val symbols = remember { DateFormatSymbols.getInstance(Locale.getDefault()) }
    var activeTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var query by remember { mutableStateOf("") }
    val filteredCities = remember(query, customCities) {
        WorldCityCatalog.filterCities(query, customCities)
    }

    var isSearchingOnline by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    var onlineResults by remember { mutableStateOf<List<WorldCity>>(emptyList()) }
    var hasSearchedOnline by remember { mutableStateOf(false) }
    val onAccent = contrastContentColor(accentColor)

    fun triggerOnlineSearch() {
        val q = query.trim()
        if (q.length < 2 || isSearchingOnline) return
        isSearchingOnline = true
        onlineError = null
        hasSearchedOnline = true
        scope.launch {
            OnlineCitySearchService.search(q)
                .onSuccess { list ->
                    onlineResults = list
                    if (list.isEmpty()) onlineError = "No cities found online for \"$q\""
                }
                .onFailure {
                    onlineResults = emptyList()
                    onlineError = "Offline or unreachable — showing built-in cities"
                }
            isSearchingOnline = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.64f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(panelRadius))
                .background(cardColor)
                .border(1.dp, textColor.copy(alpha = 0.16f), RoundedCornerShape(panelRadius))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(14.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "DEPARTURE BOARD",
                        color = textColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = 1.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close city picker",
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PickerModeChip(
                    label = "World · ${remoteCity.code}",
                    selected = activeTarget == PickerTarget.REMOTE,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    textColor = textColor,
                    onClick = { activeTarget = PickerTarget.REMOTE },
                    modifier = Modifier.weight(1f)
                )
                PickerModeChip(
                    label = "Home · ${localCity.code}",
                    selected = activeTarget == PickerTarget.LOCAL,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    textColor = textColor,
                    onClick = { activeTarget = PickerTarget.LOCAL },
                    modifier = Modifier.weight(1f)
                )
                if (activeTarget == PickerTarget.LOCAL && localSavedId.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(textColor.copy(alpha = 0.08f))
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectCity(PickerTarget.LOCAL, "")
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Auto-detect home city",
                            tint = textColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Auto", color = textColor.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(textColor.copy(alpha = 0.07f))
                    .border(1.dp, textColor.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = mutedText,
                    modifier = Modifier.size(17.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "City, country (KSA, UAE, Japan), or code…",
                            color = mutedText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            hasSearchedOnline = false
                            onlineResults = emptyList()
                            onlineError = null
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerOnlineSearch() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = mutedText,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                query = ""
                                hasSearchedOnline = false
                                onlineResults = emptyList()
                                onlineError = null
                            }
                    )
                }
            }

            // Online search trigger bar when query >= 2 chars
            if (query.trim().length >= 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                        .clickable {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            triggerOnlineSearch()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isSearchingOnline) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (isSearchingOnline) "Searching worldwide…"
                        else "Search online & add \"${query.trim()}\"",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (onlineError != null) {
                Text(
                    text = onlineError ?: "",
                    color = mutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            val localOffsetMin = TimeZone.getTimeZone(localCity.zoneId).getOffset(previewEpochMs) / 60_000
            val activeSelectedId = if (activeTarget == PickerTarget.REMOTE) remoteCity.id else localCity.id

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Online search results section (tap to save & select)
                if (hasSearchedOnline && onlineResults.isNotEmpty()) {
                    item(key = "header_online") {
                        Text(
                            text = "ONLINE RESULTS · TAP TO ADD",
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    itemsIndexed(items = onlineResults, key = { _, c -> "online_${c.id}" }) { _, city ->
                        val snap = remember(city.id, previewEpochMs / 60_000L, use24Hour) {
                            buildCitySnapshot(city, previewEpochMs, use24Hour, symbols)
                        }
                        val offsetDiff = snap.tzOffsetMinutes - localOffsetMin
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = 0.10f))
                                .border(1.dp, accentColor.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                                .clickable {
                                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAddCustomCity(activeTarget, city)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(accentColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add city",
                                        tint = onAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = city.name,
                                        color = textColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${city.country} · ${city.zoneId}",
                                        color = mutedText,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${snap.hourDigits}:${snap.minuteDigits}" +
                                        if (!use24Hour) " ${snap.meridiem}" else "",
                                    color = accentColor,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = WorldClockSolarHelper.formatOffsetDiff(offsetDiff),
                                    color = mutedText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (hasSearchedOnline && onlineResults.isNotEmpty() && filteredCities.isNotEmpty()) {
                    item(key = "header_saved") {
                        Text(
                            text = "SAVED & BUILT-IN CITIES",
                            color = mutedText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }

                itemsIndexed(
                    items = filteredCities,
                    key = { _, city -> city.id }
                ) { index, city ->
                    val snap = remember(city.id, previewEpochMs / 60_000L, use24Hour) {
                        buildCitySnapshot(city, previewEpochMs, use24Hour, symbols)
                    }
                    val offsetDiff = snap.tzOffsetMinutes - localOffsetMin
                    val isSelected = city.id == activeSelectedId

                    val settle = remember(city.id, activeTarget) { Animatable(if (index < 10) 0f else 1f) }
                    LaunchedEffect(city.id, activeTarget) {
                        if (index < 10) {
                            delay(index * 22L)
                            settle.animateTo(
                                1f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val t = settle.value
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                rotationX = -32f * (1f - t)
                                translationY = 10f * (1f - t)
                                alpha = 0.25f + 0.75f * t
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) accentColor.copy(alpha = 0.16f)
                                else textColor.copy(alpha = 0.05f)
                            )
                            .border(
                                1.dp,
                                if (isSelected) accentColor.copy(alpha = 0.6f)
                                else textColor.copy(alpha = 0.09f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectCity(activeTarget, city.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) accentColor else textColor.copy(alpha = 0.10f))
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = city.code,
                                    color = if (isSelected) onAccent else textColor,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    color = textColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = city.country,
                                    color = mutedText,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${snap.hourDigits}:${snap.minuteDigits}" +
                                        if (!use24Hour) " ${snap.meridiem}" else "",
                                    color = if (isSelected) accentColor else textColor,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = WorldClockSolarHelper.formatOffsetDiff(offsetDiff),
                                    color = mutedText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            if (city.isCustom) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove saved city",
                                    tint = mutedText,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onRemoveCustomCity(city.id)
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerModeChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onAccent: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) accentColor else textColor.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) onAccent else textColor.copy(alpha = 0.88f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
