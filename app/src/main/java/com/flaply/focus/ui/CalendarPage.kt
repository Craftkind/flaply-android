package com.flaply.focus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.CalendarReminder
import com.flaply.focus.model.ClockVisualStyle
import com.flaply.focus.model.DailyFocusDay
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.model.readableAccentOnSurface
import com.flaply.focus.nativecore.FlaplyNative
import com.flaply.focus.ui.theme.toFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

@Immutable
data class DayLeftSnapshot(
    val status: Int,
    val remainingSeconds: Long,
    val totalSeconds: Long,
    val progress: Float
) {
    companion object {
        const val STATUS_BEFORE = 0
        const val STATUS_ACTIVE = 1
        const val STATUS_DONE = 2
    }
}

object DayLeftHelper {
    private val outLongs = LongArray(4)

    fun compute(epochMillis: Long, appearance: AppearanceSettings): DayLeftSnapshot {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600L +
            cal.get(Calendar.MINUTE) * 60L +
            cal.get(Calendar.SECOND)
        val startSec = appearance.dayLeftStartHour * 3600L + appearance.dayLeftStartMinute * 60L
        val endSec = appearance.dayLeftEndHour * 3600L + appearance.dayLeftEndMinute * 60L

        if (FlaplyNative.computeDayLeft(nowSec, startSec, endSec, outLongs)) {
            return DayLeftSnapshot(
                status = outLongs[0].toInt(),
                remainingSeconds = outLongs[1],
                totalSeconds = outLongs[2],
                progress = (outLongs[3] / 1000f).coerceIn(0f, 1f)
            )
        }
        return computeJvmFallback(nowSec, startSec, endSec)
    }

    internal fun computeJvmFallback(nowSec: Long, startSec: Long, endSec: Long): DayLeftSnapshot {
        val daySec = 86_400L
        val now = Math.floorMod(nowSec, daySec)
        val start = Math.floorMod(startSec, daySec)
        val end = Math.floorMod(endSec, daySec)
        if (start == end) {
            return DayLeftSnapshot(
                status = DayLeftSnapshot.STATUS_ACTIVE,
                remainingSeconds = daySec - now,
                totalSeconds = daySec,
                progress = (now.toFloat() / daySec.toFloat()).coerceIn(0f, 1f)
            )
        }
        return if (start < end) {
            val total = end - start
            when {
                now < start -> DayLeftSnapshot(DayLeftSnapshot.STATUS_BEFORE, start - now, total, 0f)
                now < end -> DayLeftSnapshot(
                    DayLeftSnapshot.STATUS_ACTIVE,
                    end - now,
                    total,
                    ((now - start).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                )
                else -> DayLeftSnapshot(DayLeftSnapshot.STATUS_DONE, 0L, total, 1f)
            }
        } else {
            val total = (daySec - start) + end
            when {
                now >= start -> {
                    val elapsed = now - start
                    DayLeftSnapshot(
                        DayLeftSnapshot.STATUS_ACTIVE,
                        total - elapsed,
                        total,
                        (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    )
                }
                now < end -> {
                    val elapsed = (daySec - start) + now
                    DayLeftSnapshot(
                        DayLeftSnapshot.STATUS_ACTIVE,
                        end - now,
                        total,
                        (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    )
                }
                else -> DayLeftSnapshot(DayLeftSnapshot.STATUS_BEFORE, start - now, total, 0f)
            }
        }
    }

    fun formatDurationHm(remainingSeconds: Long): String {
        val clamped = remainingSeconds.coerceAtLeast(0L)
        val totalMinutes = (clamped + 59L) / 60L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return String.format(Locale.US, "%02dH %02dM", hours, mins)
    }

    fun formatClockPillText(snap: DayLeftSnapshot): String = when (snap.status) {
        DayLeftSnapshot.STATUS_BEFORE -> "DAY STARTS · ${formatDurationHm(snap.remainingSeconds)}"
        DayLeftSnapshot.STATUS_DONE -> "DAY COMPLETE"
        else -> "DAY LEFT · ${formatDurationHm(snap.remainingSeconds)}"
    }

    fun formatSheetLabel(snap: DayLeftSnapshot): String = when (snap.status) {
        DayLeftSnapshot.STATUS_BEFORE -> "STARTS IN ${formatDurationHm(snap.remainingSeconds)}"
        DayLeftSnapshot.STATUS_DONE -> "WINDOW COMPLETE"
        else -> "${formatDurationHm(snap.remainingSeconds)} LEFT"
    }

    fun formatRange(appearance: AppearanceSettings): String {
        val sh = appearance.dayLeftStartHour.toString().padStart(2, '0')
        val sm = appearance.dayLeftStartMinute.toString().padStart(2, '0')
        val eh = appearance.dayLeftEndHour.toString().padStart(2, '0')
        val em = appearance.dayLeftEndMinute.toString().padStart(2, '0')
        return "$sh:$sm – $eh:$em"
    }

    fun formatDayKey(year: Int, monthZeroBased: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)
}

private class FallingPagesSampler {
    val buffer = FloatArray(FlaplyNative.FALLING_PAGE_OUT_LEN)
    private var lastProgress = -1f
    private var lastW = -1f
    private var lastH = -1f

    fun ensureSampled(progress: Float, width: Float, height: Float) {
        if (progress == lastProgress && width == lastW && height == lastH) return
        lastProgress = progress
        lastW = width
        lastH = height
        if (!FlaplyNative.sampleFallingPages(progress, width, height, buffer)) {
            sampleFallingPagesJvmFallback(progress, width, height, buffer)
        }
    }
}

private fun hashF32(seed: UInt): Float {
    var x = seed * 747796405u + 2891336453u
    val shift = ((x shr 28) + 4u).toInt()
    x = ((x shr shift) xor x) * 277803737u
    x = x xor (x shr 22)
    return x.toFloat() * (1f / UInt.MAX_VALUE.toFloat())
}

private fun sampleFallingPagesJvmFallback(
    progress: Float,
    width: Float,
    height: Float,
    out: FloatArray
) {
    val pGlobal = progress.coerceIn(0f, 1f)
    val w = width.coerceAtLeast(100f)
    val h = height.coerceAtLeast(100f)
    val twoPi = (PI * 2.0).toFloat()
    val piF = PI.toFloat()
    val count = FlaplyNative.FALLING_PAGE_COUNT
    for (i in 0 until count) {
        val baseSeed = (i.toUInt() + 1u) * 97u
        val delay = i * 0.015f
        val u = ((pGlobal - delay) / 0.72f).coerceIn(0f, 1f)
        val fan = (i.toFloat() / (count - 1).toFloat() - 0.5f) * 2f
        val dirX = (fan * 0.68f + (hashF32(baseSeed + 1u) - 0.5f) * 1.1f).coerceIn(-1.15f, 1.15f)
        val flutterFreq = 5.2f + hashF32(baseSeed + 2u) * 5.6f
        val flutterPhase = hashF32(baseSeed + 3u) * twoPi
        val rotXTotal = (hashF32(baseSeed + 4u) - 0.5f) * 185f
        val rotYTotal = (hashF32(baseSeed + 5u) - 0.5f) * 145f
        val rotZTotal = fan * 46f + (hashF32(baseSeed + 6u) - 0.5f) * 44f
        val driftSpeed = 0.84f + hashF32(baseSeed + 7u) * 0.58f
        val startScale = 0.99f - i * 0.010f
        val lift = -h * 0.115f * sin(min(u * piF * 1.12f, piF)) * (1f - u * 0.5f)
        val fallEased = u * u * (1.28f - 0.28f * u)
        val flutter = sin(u * flutterFreq + flutterPhase) * (w * 0.105f) * u
        val tx = dirX * (w * 0.64f) * u.pow(0.82f) + flutter
        val ty = lift + h * 1.18f * driftSpeed * fallEased
        val rotX = rotXTotal * u + sin(u * flutterFreq * 0.55f) * 18f * u
        val rotY = rotYTotal * u + cos(u * flutterFreq * 0.72f + flutterPhase) * 20f * u
        val rotZ = rotZTotal * u + dirX * 20f * u
        val scale = (startScale * (1f - 0.16f * u)).coerceAtLeast(0.68f)
        val alpha = when {
            u <= 0f -> 1f
            u < 0.70f -> 1f
            else -> ((1f - u) / 0.30f).coerceIn(0f, 1f)
        }
        val o = i * FlaplyNative.FALLING_PAGE_STRIDE
        out[o] = tx
        out[o + 1] = ty
        out[o + 2] = rotX
        out[o + 3] = rotY
        out[o + 4] = rotZ
        out[o + 5] = scale
        out[o + 6] = alpha
    }
}

private fun buildMonthGridJvmFallback(
    year: Int,
    monthOneBased: Int,
    weekStartsMonday: Boolean,
    outCells: IntArray
) {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthOneBased - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val dim = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstSun0 = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val leading = if (weekStartsMonday) (firstSun0 + 6) % 7 else firstSun0
    cal.add(Calendar.MONTH, -1)
    val prevDim = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    for (i in 0 until 42) {
        val (d, tag) = when {
            i < leading -> (prevDim - leading + 1 + i) to 0
            i < leading + dim -> (i - leading + 1) to 1
            else -> (i - leading - dim + 1) to 2
        }
        outCells[i] = (d and 0xFF) or (tag shl 8)
    }
}

@Immutable
private data class CalendarSheetDate(
    val year: Int,
    val monthZeroBased: Int,
    val dayOfMonth: Int,
    val dayOfWeek: Int,
    val monthName: String,
    val weekdayName: String,
    val dayKey: String
)

private fun Calendar.toSheetDate(): CalendarSheetDate {
    val symbols = DateFormatSymbols.getInstance(Locale.getDefault())
    val m = get(Calendar.MONTH)
    val d = get(Calendar.DAY_OF_MONTH)
    val y = get(Calendar.YEAR)
    val dow = get(Calendar.DAY_OF_WEEK)
    return CalendarSheetDate(
        year = y,
        monthZeroBased = m,
        dayOfMonth = d,
        dayOfWeek = dow,
        monthName = symbols.months[m].uppercase(Locale.getDefault()),
        weekdayName = symbols.weekdays[dow].uppercase(Locale.getDefault()),
        dayKey = DayLeftHelper.formatDayKey(y, m, d)
    )
}

private fun countAlarmsForWeekday(alarms: List<AlarmEntry>, dayOfWeek: Int, isToday: Boolean): Int {
    var count = 0
    for (alarm in alarms) {
        if (!alarm.enabled) continue
        if (alarm.repeatDays.isEmpty()) {
            if (isToday) count++
        } else if (dayOfWeek in alarm.repeatDays) {
            count++
        }
    }
    return count
}

private fun shiftDayKey(baseEpochMs: Long, offsetDays: Int): String {
    val c = Calendar.getInstance().apply {
        timeInMillis = baseEpochMs
        add(Calendar.DAY_OF_YEAR, offsetDays)
    }
    return DayLeftHelper.formatDayKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullScreenCalendarPage(
    state: TimerUiState,
    isActivePage: Boolean,
    onMarkTornToday: (String) -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onAddReminder: (title: String, dateKey: String, hour: Int, minute: Int) -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit
) {
    val appearance = state.appearance
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val todayMinuteKey = remember(state.clockEpochMs / 60_000L) {
        val c = Calendar.getInstance().apply { timeInMillis = state.clockEpochMs }
        "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH)}-${c.get(Calendar.DAY_OF_MONTH)}"
    }
    val todayDate = remember(todayMinuteKey) {
        Calendar.getInstance().apply { timeInMillis = state.clockEpochMs }.toSheetDate()
    }
    val yesterdayDate = remember(todayMinuteKey) {
        Calendar.getInstance().apply {
            timeInMillis = state.clockEpochMs
            add(Calendar.DAY_OF_YEAR, -1)
        }.toSheetDate()
    }
    val last7OpenFlags = remember(todayDate.dayKey, state.appOpenDays) {
        (6 downTo 0).map { back -> shiftDayKey(state.clockEpochMs, -back) in state.appOpenDays }
    }

    val dayLeftSnap = remember(
        state.clockEpochMs / 15_000L,
        appearance.dayLeftEnabled,
        appearance.dayLeftStartHour,
        appearance.dayLeftStartMinute,
        appearance.dayLeftEndHour,
        appearance.dayLeftEndMinute
    ) {
        if (appearance.dayLeftEnabled) DayLeftHelper.compute(state.clockEpochMs, appearance) else null
    }

    val fontFamily = appearance.fontStyle.toFontFamily()
    val isLightCard = appearance.cardColor.luminance() > 0.45f
    val sheetBg = if (appearance.styleType == BackgroundStyleType.WALLPAPER) {
        appearance.cardColor.copy(alpha = (appearance.cardOpacity + 0.34f).coerceIn(0.68f, 0.94f))
    } else {
        appearance.cardColor.copy(alpha = appearance.cardOpacity.coerceIn(0.88f, 1f))
    }
    val solidSheetBg = lerp(appearance.backgroundPrimary, appearance.cardColor, 0.94f)
    val sheetText = appearance.digitColor
    val mutedText = sheetText.copy(alpha = 0.62f)
    val accent = readableAccentOnSurface(appearance.accentColor, isLightCard)
    val cardRadius = if (appearance.visualStyle == ClockVisualStyle.BRUTALIST) 8.dp else 26.dp

    var showMonthView by remember { mutableStateOf(false) }
    var showDayLeftSettings by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var reminderInitialDateKey by remember { mutableStateOf(todayDate.dayKey) }
    var isTearing by remember { mutableStateOf(false) }
    var isBursting by remember { mutableStateOf(false) }
    var tearReplayCounter by remember { mutableIntStateOf(0) }
    val tearProgress = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val sampler = remember { FallingPagesSampler() }

    val sheetInteraction = remember { MutableInteractionSource() }
    val isSheetPressed by sheetInteraction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isSheetPressed && !isBursting) 0.968f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "sheetPressScale"
    )
    val pressTilt by animateFloatAsState(
        targetValue = if (isSheetPressed && !isBursting) -2.2f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 520f),
        label = "sheetPressTilt"
    )

    var displayYear by remember { mutableIntStateOf(todayDate.year) }
    var displayMonth0 by remember { mutableIntStateOf(todayDate.monthZeroBased) }
    var selectedDayKey by remember { mutableStateOf(todayDate.dayKey) }
    var selectedYear by remember { mutableIntStateOf(todayDate.year) }
    var selectedMonth0 by remember { mutableIntStateOf(todayDate.monthZeroBased) }
    var selectedDayOfMonth by remember { mutableIntStateOf(todayDate.dayOfMonth) }
    var selectedDayOfWeek by remember { mutableIntStateOf(todayDate.dayOfWeek) }

    BackHandler(enabled = showMonthView || showReminderDialog || showDayLeftSettings) {
        when {
            showReminderDialog -> showReminderDialog = false
            showDayLeftSettings -> showDayLeftSettings = false
            showMonthView -> showMonthView = false
        }
    }

    LaunchedEffect(isActivePage, todayDate.dayKey, state.lastCalendarTearDayKey, tearReplayCounter) {
        if (!isActivePage || showMonthView) return@LaunchedEffect
        val shouldAutoTear = state.lastCalendarTearDayKey != todayDate.dayKey
        val isManualReplay = tearReplayCounter > 0
        if (!shouldAutoTear && !isManualReplay) return@LaunchedEffect

        isTearing = true
        tearProgress.snapTo(0f)
        delay(220L)
        if (appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        tearProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
        )
        isTearing = false
        tearProgress.snapTo(0f)
        if (shouldAutoTear) {
            onMarkTornToday(todayDate.dayKey)
        }
    }

    fun triggerMonthBurst() {
        if (isBursting || showMonthView) return
        if (appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        showDayLeftSettings = false
        displayYear = todayDate.year
        displayMonth0 = todayDate.monthZeroBased
        selectedDayKey = todayDate.dayKey
        selectedYear = todayDate.year
        selectedMonth0 = todayDate.monthZeroBased
        selectedDayOfMonth = todayDate.dayOfMonth
        selectedDayOfWeek = todayDate.dayOfWeek
        isTearing = false
        showMonthView = true
        isBursting = true
        scope.launch {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 840, easing = LinearEasing)
            )
            isBursting = false
            burstProgress.snapTo(0f)
        }
    }

    val todayFocus = state.focusHistory[todayDate.dayKey] ?: state.todayFocus
    val todayAlarmCount = remember(state.alarms, todayDate.dayOfWeek) {
        countAlarmsForWeekday(state.alarms, todayDate.dayOfWeek, isToday = true)
    }
    val remindersByDate = remember(state.calendarReminders) {
        state.calendarReminders.groupBy { it.dateKey }
    }
    val todayReminders = remindersByDate[todayDate.dayKey].orEmpty()
    val upcomingCount = remember(state.calendarReminders, todayDate.dayKey) {
        state.calendarReminders.count { it.enabled && it.dateKey >= todayDate.dayKey }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Use ~95% of available viewport cleanly in both portrait & landscape
        val containerW = maxWidth
        val containerH = maxHeight
        val isLandscape = containerW > containerH
        val sheetW = containerW * 0.96f
        val sheetH = containerH * 0.95f
        val rootWidthPx = with(density) { containerW.toPx() }
        val rootHeightPx = with(density) { containerH.toPx() }
        val sheetHeightPx = with(density) { sheetH.toPx() }
        val burstCameraDistance = ((sheetHeightPx * 1.25f) / 72f).coerceIn(14f, 28f)

        AnimatedContent(
            targetState = showMonthView,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.92f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(200), targetScale = 0.96f))
            },
            label = "calendarMode"
        ) { monthOpen ->
            if (!monthOpen) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // Stacked paper block depth edges (zero FBO/blur)
                    Box(
                        modifier = Modifier
                            .size(sheetW, sheetH)
                            .offset(y = 8.dp)
                            .graphicsLayer { scaleX = 0.955f }
                            .clip(RoundedCornerShape(cardRadius))
                            .background(solidSheetBg.copy(alpha = 0.42f))
                            .border(1.dp, sheetText.copy(alpha = 0.10f), RoundedCornerShape(cardRadius))
                    )
                    Box(
                        modifier = Modifier
                            .size(sheetW, sheetH)
                            .offset(y = 4.dp)
                            .graphicsLayer { scaleX = 0.978f }
                            .clip(RoundedCornerShape(cardRadius))
                            .background(solidSheetBg.copy(alpha = 0.68f))
                            .border(1.dp, sheetText.copy(alpha = 0.14f), RoundedCornerShape(cardRadius))
                    )

                    // Active daily sheet (unclipped outer wrapper so yesterday peels freely past edge)
                    Box(
                        modifier = Modifier
                            .size(sheetW, sheetH)
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                                rotationX = pressTilt
                            }
                            .combinedClickable(
                                interactionSource = sheetInteraction,
                                indication = null,
                                onClick = {},
                                onLongClick = { triggerMonthBurst() }
                            )
                    ) {
                        DailyTearSheet(
                            date = todayDate,
                            sheetWidth = sheetW,
                            sheetHeight = sheetH,
                            cardRadius = cardRadius,
                            bgColor = sheetBg,
                            textColor = sheetText,
                            mutedTextColor = mutedText,
                            accentColor = accent,
                            fontFamily = fontFamily,
                            isLightCard = isLightCard,
                            isLandscape = isLandscape,
                            appearance = appearance,
                            focusSessions = todayFocus.completedSessions,
                            focusMinutes = todayFocus.focusMinutes,
                            alarmCount = todayAlarmCount,
                            streakDays = state.appOpenStreakDays,
                            last7OpenFlags = last7OpenFlags,
                            todayReminders = todayReminders,
                            upcomingReminderCount = upcomingCount,
                            dayLeftSnap = dayLeftSnap,
                            showDayLeftSettings = showDayLeftSettings,
                            showHeaderActions = true,
                            onToggleDayLeftSettings = {
                                if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showDayLeftSettings = !showDayLeftSettings
                            },
                            onUpdateAppearance = onUpdateAppearance,
                            onAddReminderClick = {
                                if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                reminderInitialDateKey = todayDate.dayKey
                                showReminderDialog = true
                            },
                            onToggleReminder = onToggleReminder,
                            onDeleteReminder = onDeleteReminder,
                            onReplayTear = {
                                if (!isTearing) tearReplayCounter++
                            },
                            onOpenMonth = { triggerMonthBurst() }
                        )

                        if (isTearing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(cardRadius))
                                    .graphicsLayer {
                                        alpha = (1f - tearProgress.value).coerceIn(0f, 1f) * 0.30f
                                    }
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Black.copy(alpha = 0.68f),
                                            0.55f to Color.Black.copy(alpha = 0.20f),
                                            1f to Color.Transparent
                                        )
                                    )
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = tearProgress.value
                                        val accel = p * p
                                        cameraDistance = ((sheetHeightPx * 1.38f) / 72f).coerceIn(14f, 28f)
                                        transformOrigin = TransformOrigin(0.5f, 0.08f)
                                        rotationX = -34f * p
                                        rotationZ = 11f * accel
                                        translationX = sheetHeightPx * 0.16f * accel
                                        translationY = sheetHeightPx * 1.38f * accel
                                        alpha = if (p < 0.72f) 1f else ((1f - p) / 0.28f).coerceIn(0f, 1f)
                                    }
                            ) {
                                DailyTearSheet(
                                    date = yesterdayDate,
                                    sheetWidth = sheetW,
                                    sheetHeight = sheetH,
                                    cardRadius = cardRadius,
                                    bgColor = solidSheetBg,
                                    textColor = sheetText,
                                    mutedTextColor = mutedText,
                                    accentColor = accent,
                                    fontFamily = fontFamily,
                                    isLightCard = isLightCard,
                                    isLandscape = isLandscape,
                                    appearance = appearance,
                                    focusSessions = 0,
                                    focusMinutes = 0,
                                    alarmCount = 0,
                                    streakDays = 0,
                                    last7OpenFlags = emptyList(),
                                    todayReminders = emptyList(),
                                    upcomingReminderCount = 0,
                                    dayLeftSnap = null,
                                    showDayLeftSettings = false,
                                    showHeaderActions = false,
                                    onToggleDayLeftSettings = {},
                                    onUpdateAppearance = {},
                                    onAddReminderClick = {},
                                    onToggleReminder = {},
                                    onDeleteReminder = {},
                                    onReplayTear = {},
                                    onOpenMonth = {}
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(cardRadius))
                                        .graphicsLayer {
                                            alpha = (sin(tearProgress.value * PI).toFloat() * 0.45f).coerceIn(0f, 0.45f)
                                        }
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color.Black.copy(alpha = 0.58f),
                                                0.45f to Color.Transparent,
                                                1f to Color.Black.copy(alpha = 0.28f)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            } else {
                MonthCalendarView(
                    displayYear = displayYear,
                    displayMonth0 = displayMonth0,
                    todayDate = todayDate,
                    selectedDayKey = selectedDayKey,
                    selectedYear = selectedYear,
                    selectedMonth0 = selectedMonth0,
                    selectedDayOfMonth = selectedDayOfMonth,
                    selectedDayOfWeek = selectedDayOfWeek,
                    focusHistory = state.focusHistory,
                    alarms = state.alarms,
                    remindersByDate = remindersByDate,
                    streakDays = state.appOpenStreakDays,
                    appearance = appearance,
                    cardRadius = cardRadius,
                    bgColor = sheetBg,
                    textColor = sheetText,
                    mutedTextColor = mutedText,
                    accentColor = accent,
                    fontFamily = fontFamily,
                    isLandscape = isLandscape,
                    showDayLeftSettings = showDayLeftSettings,
                    onToggleDayLeftSettings = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDayLeftSettings = !showDayLeftSettings
                    },
                    onUpdateAppearance = onUpdateAppearance,
                    onAddReminderClick = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        reminderInitialDateKey = selectedDayKey
                        showReminderDialog = true
                    },
                    onToggleReminder = onToggleReminder,
                    onDeleteReminder = onDeleteReminder,
                    onPrevMonth = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (displayMonth0 == 0) {
                            displayMonth0 = 11
                            displayYear -= 1
                        } else displayMonth0 -= 1
                    },
                    onNextMonth = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (displayMonth0 == 11) {
                            displayMonth0 = 0
                            displayYear += 1
                        } else displayMonth0 += 1
                    },
                    onJumpToday = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        displayYear = todayDate.year
                        displayMonth0 = todayDate.monthZeroBased
                        selectedDayKey = todayDate.dayKey
                        selectedYear = todayDate.year
                        selectedMonth0 = todayDate.monthZeroBased
                        selectedDayOfMonth = todayDate.dayOfMonth
                        selectedDayOfWeek = todayDate.dayOfWeek
                    },
                    onSelectDay = { y, m0, d, dow ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedYear = y
                        selectedMonth0 = m0
                        selectedDayOfMonth = d
                        selectedDayOfWeek = dow
                        selectedDayKey = DayLeftHelper.formatDayKey(y, m0, d)
                    },
                    onReturnToSheet = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showMonthView = false
                    }
                )
            }
        }

        // Enhanced 18-sheet GPU falling-pages burst (unmounted automatically when done)
        if (isBursting) {
            val burstCardW = sheetW * 0.56f
            val burstCardH = sheetH * 0.50f
            val dayBase = todayDate.dayOfMonth
            val paperBase = lerp(solidSheetBg, Color.White, if (isLightCard) 0.25f else 0.08f)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                for (i in 0 until FlaplyNative.FALLING_PAGE_COUNT) {
                    val sheetNum = ((dayBase + i) % 28) + 1
                    val shade = if (i % 2 == 0) paperBase else lerp(paperBase, accent, 0.07f)
                    Box(
                        modifier = Modifier
                            .size(burstCardW, burstCardH)
                            .graphicsLayer {
                                val p = burstProgress.value
                                sampler.ensureSampled(p, rootWidthPx, rootHeightPx)
                                val o = i * FlaplyNative.FALLING_PAGE_STRIDE
                                val b = sampler.buffer
                                cameraDistance = burstCameraDistance
                                translationX = b[o]
                                translationY = b[o + 1]
                                rotationX = b[o + 2]
                                rotationY = b[o + 3]
                                rotationZ = b[o + 4]
                                scaleX = b[o + 5]
                                scaleY = b[o + 5]
                                alpha = b[o + 6]
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .background(shade)
                            .border(1.dp, sheetText.copy(alpha = 0.20f), RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Mini tear-sheet header bar with punch holes
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .background(accent.copy(alpha = 0.24f))
                                    .padding(horizontal = 14.dp)
                            ) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                )
                            }
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sheetNum.toString().padStart(2, '0'),
                                    color = sheetText.copy(alpha = 0.72f),
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 56.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add "Someday" / Date Reminder Dialog Overlay
        AnimatedVisibility(
            visible = showReminderDialog,
            enter = fadeIn(tween(180)) + scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.94f),
            exit = fadeOut(tween(150)) + scaleOut(tween(160), targetScale = 0.96f)
        ) {
            AddReminderOverlay(
                initialDateKey = reminderInitialDateKey,
                baseEpochMs = state.clockEpochMs,
                cardColor = solidSheetBg,
                textColor = sheetText,
                mutedText = mutedText,
                accentColor = accent,
                fontFamily = fontFamily,
                cardRadius = cardRadius,
                hapticsEnabled = appearance.hapticsEnabled,
                onSave = { title, dateKey, hour, minute ->
                    onAddReminder(title, dateKey, hour, minute)
                    showReminderDialog = false
                },
                onDismiss = { showReminderDialog = false }
            )
        }
    }
}

@Composable
private fun DailyTearSheet(
    date: CalendarSheetDate,
    sheetWidth: Dp,
    sheetHeight: Dp,
    cardRadius: Dp,
    bgColor: Color,
    textColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    isLightCard: Boolean,
    isLandscape: Boolean,
    appearance: AppearanceSettings,
    focusSessions: Int,
    focusMinutes: Int,
    alarmCount: Int,
    streakDays: Int,
    last7OpenFlags: List<Boolean>,
    todayReminders: List<CalendarReminder>,
    upcomingReminderCount: Int,
    dayLeftSnap: DayLeftSnapshot?,
    showDayLeftSettings: Boolean,
    showHeaderActions: Boolean,
    onToggleDayLeftSettings: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onAddReminderClick: () -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onReplayTear: () -> Unit,
    onOpenMonth: () -> Unit
) {
    val headerBg = if (isLightCard) accentColor.copy(alpha = 0.13f) else accentColor.copy(alpha = 0.20f)
    val holeColor = if (isLightCard) Color.Black.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.58f)
    val dayFontSp = if (isLandscape) {
        (sheetHeight.value * 0.34f).coerceIn(64f, 118f).sp
    } else {
        minOf(sheetWidth.value * 0.42f, sheetHeight.value * 0.30f).coerceIn(84f, 164f).sp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cardRadius))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.16f), RoundedCornerShape(cardRadius))
    ) {
        // Header bar with punch hole, Month/Year, Day Left settings button, and Replay tear button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .drawBehind {
                    val y = size.height - 1f
                    drawLine(
                        color = textColor.copy(alpha = 0.18f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                    )
                }
                .padding(horizontal = 14.dp, vertical = if (isLandscape) 9.dp else 13.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(holeColor)
                    .border(0.8.dp, textColor.copy(alpha = 0.18f), CircleShape)
            )
            Text(
                text = "${date.monthName} ${date.year}",
                color = accentColor,
                fontFamily = fontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isLandscape) 13.sp else 14.sp,
                letterSpacing = 1.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 76.dp)
            )
            if (showHeaderActions) {
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (showDayLeftSettings) accentColor else textColor.copy(alpha = 0.08f))
                            .clickable(onClick = onToggleDayLeftSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Day Left settings",
                            tint = if (showDayLeftSettings) contrastContentColor(accentColor) else textColor.copy(alpha = 0.80f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(textColor.copy(alpha = 0.08f))
                            .clickable(onClick = onReplayTear),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Replay tear animation",
                            tint = textColor.copy(alpha = 0.80f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(holeColor)
                        .border(0.8.dp, textColor.copy(alpha = 0.18f), CircleShape)
                )
            }
        }

        // Expandable inline Day Left settings strip
        AnimatedVisibility(
            visible = showHeaderActions && showDayLeftSettings,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            InlineDayLeftSettings(
                appearance = appearance,
                accentColor = accentColor,
                textColor = textColor,
                mutedText = mutedTextColor,
                onUpdateAppearance = onUpdateAppearance
            )
        }

        // Main sheet face
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = if (isLandscape) 10.dp else 16.dp)
                .animateContentSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Weekday + Daily Use Streak Tracker
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = date.weekdayName,
                    color = mutedTextColor,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isLandscape) 12.sp else 14.sp,
                    letterSpacing = 3.sp,
                    maxLines = 1
                )
                if (showHeaderActions && streakDays > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Daily streak",
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (streakDays == 1) "1 DAY STREAK" else "$streakDays DAY STREAK",
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            maxLines = 1
                        )
                        if (last7OpenFlags.size == 7) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                last7OpenFlags.forEach { active ->
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (active) accentColor else textColor.copy(alpha = 0.18f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Giant Day Numeral
            Text(
                text = date.dayOfMonth.toString().padStart(2, '0'),
                color = textColor,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Black,
                fontSize = dayFontSp,
                lineHeight = dayFontSp * 0.94f,
                letterSpacing = (-2).sp,
                maxLines = 1
            )

            // Bottom telemetry + reminders + action row
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 9.dp)
            ) {
                if (focusSessions > 0 || alarmCount > 0 || upcomingReminderCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (focusSessions > 0) {
                            MiniStatusDot(accentColor, "${focusMinutes}m focus", textColor)
                        }
                        if (alarmCount > 0) {
                            MiniStatusDot(textColor.copy(alpha = 0.55f), if (alarmCount == 1) "1 alarm" else "$alarmCount alarms", textColor)
                        }
                        if (upcomingReminderCount > 0) {
                            MiniStatusDot(Color(0xFFFFB74D), "$upcomingReminderCount planned", textColor)
                        }
                    }
                }

                // Today's reminder chip (compact, max 2 lines)
                if (showHeaderActions && todayReminders.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        todayReminders.take(2).forEach { rem ->
                            ReminderRowCompact(
                                reminder = rem,
                                accentColor = accentColor,
                                textColor = textColor,
                                mutedText = mutedTextColor,
                                onToggle = { onToggleReminder(rem.id) },
                                onDelete = { onDeleteReminder(rem.id) }
                            )
                        }
                    }
                }

                if (dayLeftSnap != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DayLeftHelper.formatSheetLabel(dayLeftSnap),
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                                maxLines = 1
                            )
                            Text(
                                text = DayLeftHelper.formatRange(appearance),
                                color = mutedTextColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(textColor.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(dayLeftSnap.progress.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(50))
                                    .background(accentColor)
                            )
                        }
                    }
                }

                if (showHeaderActions) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(textColor.copy(alpha = 0.08f))
                                .clickable(onClick = onOpenMonth)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Open full month",
                                tint = mutedTextColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Hold for month",
                                color = mutedTextColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accentColor.copy(alpha = 0.18f))
                                .border(1.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(50))
                                .clickable(onClick = onAddReminderClick)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add reminder",
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Remind me",
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineDayLeftSettings(
    appearance: AppearanceSettings,
    accentColor: Color,
    textColor: Color,
    mutedText: Color,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(textColor.copy(alpha = 0.06f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DAY LEFT WINDOW",
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
                Text(
                    text = "Shows on Clock, Calendar & Widgets",
                    color = mutedText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = appearance.dayLeftEnabled,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(dayLeftEnabled = enabled) } },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = contrastContentColor(accentColor),
                    checkedTrackColor = accentColor
                )
            )
        }
        if (appearance.dayLeftEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HourStepperPill(
                    label = "START",
                    hour = appearance.dayLeftStartHour,
                    accentColor = accentColor,
                    textColor = textColor,
                    mutedText = mutedText,
                    onDec = { onUpdateAppearance { it.copy(dayLeftStartHour = Math.floorMod(it.dayLeftStartHour - 1, 24)) } },
                    onInc = { onUpdateAppearance { it.copy(dayLeftStartHour = (it.dayLeftStartHour + 1) % 24) } },
                    modifier = Modifier.weight(1f)
                )
                HourStepperPill(
                    label = "END",
                    hour = appearance.dayLeftEndHour,
                    accentColor = accentColor,
                    textColor = textColor,
                    mutedText = mutedText,
                    onDec = { onUpdateAppearance { it.copy(dayLeftEndHour = Math.floorMod(it.dayLeftEndHour - 1, 24)) } },
                    onInc = { onUpdateAppearance { it.copy(dayLeftEndHour = (it.dayLeftEndHour + 1) % 24) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HourStepperPill(
    label: String,
    hour: Int,
    accentColor: Color,
    textColor: Color,
    mutedText: Color,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(textColor.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = Icons.Rounded.Remove,
            contentDescription = "Decrease $label hour",
            tint = textColor,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onDec)
                .padding(4.dp)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = mutedText, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            Text(
                "${hour.toString().padStart(2, '0')}:00",
                color = accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Increase $label hour",
            tint = textColor,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onInc)
                .padding(4.dp)
        )
    }
}

@Composable
private fun MiniStatusDot(dotColor: Color, label: String, textColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
        Text(
            text = label,
            color = textColor.copy(alpha = 0.80f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ReminderRowCompact(
    reminder: CalendarReminder,
    accentColor: Color,
    textColor: Color,
    mutedText: Color,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val timeStr = String.format(Locale.US, "%02d:%02d", reminder.hour, reminder.minute)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(textColor.copy(alpha = 0.06f))
            .border(1.dp, textColor.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (reminder.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
            contentDescription = "Toggle reminder",
            tint = if (reminder.enabled) accentColor else mutedText,
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onToggle)
        )
        Text(
            text = reminder.title,
            color = if (reminder.enabled) textColor else mutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = timeStr,
            color = if (reminder.enabled) accentColor else mutedText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete reminder",
            tint = mutedText,
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onDelete)
        )
    }
}

@Composable
private fun MonthCalendarView(
    displayYear: Int,
    displayMonth0: Int,
    todayDate: CalendarSheetDate,
    selectedDayKey: String,
    selectedYear: Int,
    selectedMonth0: Int,
    selectedDayOfMonth: Int,
    selectedDayOfWeek: Int,
    focusHistory: Map<String, DailyFocusDay>,
    alarms: List<AlarmEntry>,
    remindersByDate: Map<String, List<CalendarReminder>>,
    streakDays: Int,
    appearance: AppearanceSettings,
    cardRadius: Dp,
    bgColor: Color,
    textColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    isLandscape: Boolean,
    showDayLeftSettings: Boolean,
    onToggleDayLeftSettings: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onAddReminderClick: () -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectDay: (year: Int, month0: Int, day: Int, dayOfWeek: Int) -> Unit,
    onReturnToSheet: () -> Unit
) {
    val symbols = remember { DateFormatSymbols.getInstance(Locale.getDefault()) }
    val monthTitle = remember(displayYear, displayMonth0) {
        "${symbols.months[displayMonth0].uppercase(Locale.getDefault())} $displayYear"
    }
    val gridCells = remember(displayYear, displayMonth0) {
        val cells = IntArray(42)
        if (!FlaplyNative.buildMonthGrid(displayYear, displayMonth0 + 1, false, cells)) {
            buildMonthGridJvmFallback(displayYear, displayMonth0 + 1, false, cells)
        }
        cells
    }
    val isCurrentMonth = displayYear == todayDate.year && displayMonth0 == todayDate.monthZeroBased
    val weekHeaders = remember { listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT") }
    val onAccent = contrastContentColor(accentColor)

    val selectedFocus = focusHistory[selectedDayKey]
    val selectedIsToday = selectedDayKey == todayDate.dayKey
    val selectedAlarmCount = remember(alarms, selectedDayOfWeek, selectedIsToday) {
        countAlarmsForWeekday(alarms, selectedDayOfWeek, selectedIsToday)
    }
    val selectedReminders = remindersByDate[selectedDayKey].orEmpty()
    val selectedSummaryDate = remember(selectedYear, selectedMonth0, selectedDayOfMonth, selectedDayOfWeek) {
        "${symbols.shortWeekdays[selectedDayOfWeek]}, ${symbols.shortMonths[selectedMonth0]} $selectedDayOfMonth"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth(0.96f)
            .fillMaxHeight(0.95f)
            .clip(RoundedCornerShape(cardRadius))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.14f), RoundedCornerShape(cardRadius))
            .padding(horizontal = 12.dp, vertical = if (isLandscape) 8.dp else 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.08f))
                        .clickable(onClick = onPrevMonth),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = textColor, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = monthTitle,
                    color = textColor,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isLandscape) 14.sp else 15.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp).weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.08f))
                        .clickable(onClick = onNextMonth),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = textColor, modifier = Modifier.size(20.dp))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (streakDays > 0) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Streak", tint = accentColor, modifier = Modifier.size(13.dp))
                        Text("${streakDays}d", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (showDayLeftSettings) accentColor else textColor.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleDayLeftSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Day Left settings",
                        tint = if (showDayLeftSettings) onAccent else textColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (!isCurrentMonth) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = 0.16f))
                            .clickable(onClick = onJumpToday)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Today", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = 30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(textColor.copy(alpha = 0.09f))
                        .clickable(onClick = onReturnToSheet)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Today, contentDescription = "Daily sheet", tint = textColor, modifier = Modifier.size(14.dp))
                    Text("Sheet", color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        AnimatedVisibility(
            visible = showDayLeftSettings,
            enter = expandVertically(tween(200)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            InlineDayLeftSettings(
                appearance = appearance,
                accentColor = accentColor,
                textColor = textColor,
                mutedText = mutedTextColor,
                onUpdateAppearance = onUpdateAppearance
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 3.dp)
        ) {
            weekHeaders.forEach { label ->
                Text(
                    text = label,
                    color = mutedTextColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            for (row in 0 until 6) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0 until 7) {
                        val packed = gridCells[row * 7 + col]
                        val day = packed and 0xFF
                        val tag = packed shr 8
                        val inMonth = tag == 1
                        val (cellY, cellM0) = when (tag) {
                            0 -> if (displayMonth0 == 0) (displayYear - 1) to 11 else displayYear to (displayMonth0 - 1)
                            2 -> if (displayMonth0 == 11) (displayYear + 1) to 0 else displayYear to (displayMonth0 + 1)
                            else -> displayYear to displayMonth0
                        }
                        val cellKey = DayLeftHelper.formatDayKey(cellY, cellM0, day)
                        val isToday = cellKey == todayDate.dayKey
                        val isSelected = cellKey == selectedDayKey
                        val dayOfWeek = Calendar.SUNDAY + col
                        val hasFocus = focusHistory[cellKey]?.let { it.completedSessions > 0 || it.focusMinutes > 0 } == true
                        val hasAlarm = inMonth && countAlarmsForWeekday(alarms, dayOfWeek, isToday) > 0
                        val hasReminder = remindersByDate[cellKey]?.isNotEmpty() == true

                        val cellFg = when {
                            isToday -> onAccent
                            inMonth -> textColor
                            else -> textColor.copy(alpha = 0.28f)
                        }
                        val cellBg = when {
                            isToday -> accentColor
                            isSelected -> textColor.copy(alpha = 0.12f)
                            else -> Color.Transparent
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cellBg)
                                .then(
                                    if (isSelected && !isToday) {
                                        Modifier.border(1.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                                    } else Modifier
                                )
                                .clickable { onSelectDay(cellY, cellM0, day, dayOfWeek) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = day.toString(),
                                    color = cellFg,
                                    fontFamily = fontFamily,
                                    fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = if (isLandscape) 12.sp else 14.sp,
                                    maxLines = 1
                                )
                                if (hasFocus || hasAlarm || hasReminder) {
                                    Spacer(Modifier.height(2.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        if (hasFocus) {
                                            Box(Modifier.size(4.dp).clip(CircleShape).background(if (isToday) onAccent else accentColor))
                                        }
                                        if (hasReminder) {
                                            Box(Modifier.size(4.dp).clip(CircleShape).background(if (isToday) onAccent else Color(0xFFFFB74D)))
                                        }
                                        if (hasAlarm) {
                                            Box(Modifier.size(4.dp).clip(CircleShape).background(if (isToday) onAccent.copy(alpha = 0.7f) else textColor.copy(alpha = 0.45f)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected day summary + inline reminder list + Add reminder button
        val summaryParts = buildList {
            if (selectedFocus != null && (selectedFocus.completedSessions > 0 || selectedFocus.focusMinutes > 0)) {
                add("${selectedFocus.completedSessions} sess · ${selectedFocus.focusMinutes}m")
            }
            if (selectedAlarmCount > 0) {
                add(if (selectedAlarmCount == 1) "1 alarm" else "$selectedAlarmCount alarms")
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(textColor.copy(alpha = 0.06f))
                .padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedSummaryDate,
                        color = textColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                    Text(
                        text = if (summaryParts.isEmpty() && selectedReminders.isEmpty()) "Clear day"
                        else summaryParts.ifEmpty { listOf("${selectedReminders.size} reminder(s)") }.joinToString(" · "),
                        color = if (summaryParts.isEmpty() && selectedReminders.isEmpty()) mutedTextColor else accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(50))
                        .clickable(onClick = onAddReminderClick)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add reminder", tint = accentColor, modifier = Modifier.size(14.dp))
                    Text("Add", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            selectedReminders.take(2).forEach { rem ->
                ReminderRowCompact(
                    reminder = rem,
                    accentColor = accentColor,
                    textColor = textColor,
                    mutedText = mutedTextColor,
                    onToggle = { onToggleReminder(rem.id) },
                    onDelete = { onDeleteReminder(rem.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddReminderOverlay(
    initialDateKey: String,
    baseEpochMs: Long,
    cardColor: Color,
    textColor: Color,
    mutedText: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    cardRadius: Dp,
    hapticsEnabled: Boolean,
    onSave: (title: String, dateKey: String, hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var title by remember { mutableStateOf("") }
    var dateKey by remember(initialDateKey) { mutableStateOf(initialDateKey) }
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(0) }
    val onAccent = contrastContentColor(accentColor)

    val quickDates = remember(baseEpochMs / 60_000L) {
        listOf(
            "Today" to shiftDayKey(baseEpochMs, 0),
            "Tomorrow" to shiftDayKey(baseEpochMs, 1),
            "+1 Wk" to shiftDayKey(baseEpochMs, 7),
            "+1 Mo" to shiftDayKey(baseEpochMs, 30)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(cardRadius))
                .background(cardColor)
                .border(1.dp, textColor.copy(alpha = 0.16f), RoundedCornerShape(cardRadius))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "NEW REMINDER",
                    color = accentColor,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    letterSpacing = 1.2.sp
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = textColor, modifier = Modifier.size(16.dp))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(textColor.copy(alpha = 0.07f))
                    .border(1.dp, textColor.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (title.isEmpty()) {
                    Text(
                        text = "Something you want to do on this day…",
                        color = mutedText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    textStyle = TextStyle(color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickDates.forEach { (label, key) ->
                    val selected = dateKey == key
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) accentColor else textColor.copy(alpha = 0.08f))
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                dateKey = key
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) onAccent else textColor.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = "Scheduled date: $dateKey",
                color = mutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HourStepperPill(
                    label = "HOUR",
                    hour = hour,
                    accentColor = accentColor,
                    textColor = textColor,
                    mutedText = mutedText,
                    onDec = { hour = Math.floorMod(hour - 1, 24) },
                    onInc = { hour = (hour + 1) % 24 },
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        val sel = minute == m
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) accentColor else textColor.copy(alpha = 0.08f))
                                .clickable {
                                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    minute = m
                                }
                                .padding(horizontal = 9.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                ":${m.toString().padStart(2, '0')}",
                                color = if (sel) onAccent else textColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (title.trim().isNotEmpty()) {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave(title.trim(), dateKey, hour, minute)
                    }
                },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
            ) {
                Text("Save Reminder", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
        }
    }
}
