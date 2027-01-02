package com.flaply.focus.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.CalendarNote
import com.flaply.focus.model.CalendarReminder
import com.flaply.focus.model.ClockVisualStyle
import com.flaply.focus.model.DailyFocusDay
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.model.readableAccentOnSurface
import com.flaply.focus.nativecore.FlaplyNative
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.toFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val NoteAmber = Color(0xFFE8A848)
private const val DESK_FAN_SHEET_COUNT = 12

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

    fun formatCompactRange(appearance: AppearanceSettings): String {
        val sh = appearance.dayLeftStartHour.toString().padStart(2, '0')
        val eh = appearance.dayLeftEndHour.toString().padStart(2, '0')
        return "$sh–$eh"
    }

    fun formatDayKey(year: Int, monthZeroBased: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)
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
    val weekOfYear: Int,
    val daysRemainingInYear: Int,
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
    val dayOfYear = get(Calendar.DAY_OF_YEAR)
    val maxDays = getActualMaximum(Calendar.DAY_OF_YEAR)
    // Ordinal year-week avoids locale W53 quirk on Jan 1–3 (e.g. Jan 2, 2027 reads W01 cleanly).
    val week = (((dayOfYear - 1) / 7) + 1).coerceIn(1, 53)
    return CalendarSheetDate(
        year = y,
        monthZeroBased = m,
        dayOfMonth = d,
        dayOfWeek = dow,
        weekOfYear = week,
        daysRemainingInYear = (maxDays - dayOfYear).coerceAtLeast(0),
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

private fun lerpKeyframe(p: Float, k0: Float, v0: Float, k1: Float, v1: Float): Float {
    val t = ((p - k0) / (k1 - k0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    return v0 + (v1 - v0) * t
}

private fun c1Interp(p: Float, v0: Float, v18: Float, v38: Float, v68: Float, v100: Float): Float = when {
    p <= 0.18f -> lerpKeyframe(p, 0f, v0, 0.18f, v18)
    p <= 0.38f -> lerpKeyframe(p, 0.18f, v18, 0.38f, v38)
    p <= 0.68f -> lerpKeyframe(p, 0.38f, v38, 0.68f, v68)
    else -> lerpKeyframe(p, 0.68f, v68, 1f, v100)
}

private fun heatmapAlpha(focusMinutes: Int): Float = when {
    focusMinutes <= 0 -> 0f
    focusMinutes < 25 -> 0.14f
    focusMinutes < 60 -> 0.27f
    focusMinutes < 120 -> 0.42f
    else -> 0.56f
}

private enum class D11Tab { NOTE, REMINDER }

private val DeskFanGlideEasing = CubicBezierEasing(0.14f, 0.78f, 0.24f, 1.0f)

/**
 * Fires a soft, progressively lighter tick pulse for the M14 Desk-Fan sheet flutter.
 * Uses Android 11+ scaled PRIMITIVE_TICK when supported, falling back to TextHandleMove.
 */
@Suppress("DEPRECATION")
private fun performSoftFanTick(
    context: Context,
    haptic: HapticFeedback,
    intensity: Float
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val handled = runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator() &&
                vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
            ) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, intensity.coerceIn(0.10f, 0.60f))
                    .compose()
                vibrator.vibrate(effect)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (handled) return
    }
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

/**
 * Flaply v1.3.10 Calendar:
 * - Day View: True E · Monolith Editorial (big month, W01, upper-right ghost numeral, monumental date,
 *   inline Day Left dot, full-width 7-day bars, quiet "Hold anywhere for month" hint, + Remind me pill)
 * - Tear Animation: C1 · Glue-Bound Block Rip physics + Q6 · Soft Cotton Slip sound
 * - Hold Day -> Open Month: Slower M14 · Desk-Fan Scatter (1180 ms calm 360° matte cards + staged haptics)
 * - Month View: H1 · Heatmap × Watermark with 2-line full-width portrait header (zero ellipsis) & dynamic 5/6 rows
 * - Day Tap: D11 · Physical Corner Dog-Ear Peel (matches Timer DogEarPeelStop) with inline Note / Remind composer
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullScreenCalendarPage(
    state: TimerUiState,
    isActivePage: Boolean,
    onMarkTornToday: (String) -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onAddReminder: (title: String, dateKey: String, hour: Int, minute: Int) -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onAddNote: (text: String, dateKey: String) -> Unit = { _, _ -> },
    onDeleteNote: (String) -> Unit = {},
    onTearOff: () -> Unit = {}
) {
    val appearance = state.appearance
    val context = LocalContext.current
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
    val last7DayKeys = remember(todayDate.dayKey) {
        (6 downTo 0).map { back -> shiftDayKey(state.clockEpochMs, -back) }
    }
    val last7OpenFlags = remember(last7DayKeys, state.appOpenDays) {
        last7DayKeys.map { it in state.appOpenDays }
    }
    val last7FocusMinutes = remember(last7DayKeys, state.focusHistory) {
        last7DayKeys.map { key -> state.focusHistory[key]?.focusMinutes ?: 0 }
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
        appearance.cardColor.copy(alpha = (appearance.cardOpacity + 0.36f).coerceIn(0.76f, 0.96f))
    } else {
        appearance.cardColor.copy(alpha = appearance.cardOpacity.coerceIn(0.92f, 1f))
    }
    val solidSheetBg = lerp(appearance.backgroundPrimary, appearance.cardColor, 0.92f)
    val sheetText = appearance.digitColor
    val mutedText = sheetText.copy(alpha = 0.56f)
    val accent = readableAccentOnSurface(appearance.accentColor, isLightCard)
    val cardRadius = if (appearance.visualStyle == ClockVisualStyle.BRUTALIST) 8.dp else 22.dp

    var showMonthView by remember { mutableStateOf(false) }
    var showDayLeftSettings by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showStreakDialog by remember { mutableStateOf(false) }
    var peekDayKey by remember { mutableStateOf<String?>(null) }
    var reminderInitialDateKey by remember { mutableStateOf(todayDate.dayKey) }
    var isTearing by remember { mutableStateOf(false) }
    var isFanBursting by remember { mutableStateOf(false) }
    val tearProgress = remember { Animatable(0f) }
    val fanProgress = remember { Animatable(0f) }

    val sheetInteraction = remember { MutableInteractionSource() }
    val isSheetPressed by sheetInteraction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isSheetPressed && !isFanBursting) 0.974f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 540f),
        label = "sheetPressScale"
    )

    var displayYear by remember { mutableIntStateOf(todayDate.year) }
    var displayMonth0 by remember { mutableIntStateOf(todayDate.monthZeroBased) }
    var selectedDayKey by remember { mutableStateOf(todayDate.dayKey) }
    var selectedYear by remember { mutableIntStateOf(todayDate.year) }
    var selectedMonth0 by remember { mutableIntStateOf(todayDate.monthZeroBased) }
    var selectedDayOfMonth by remember { mutableIntStateOf(todayDate.dayOfMonth) }
    var selectedDayOfWeek by remember { mutableIntStateOf(todayDate.dayOfWeek) }
    var isD11Peeled by remember { mutableStateOf(false) }

    BackHandler(enabled = showMonthView || showReminderDialog || showDayLeftSettings || showStreakDialog || peekDayKey != null) {
        when {
            showStreakDialog -> showStreakDialog = false
            peekDayKey != null -> peekDayKey = null
            showReminderDialog -> showReminderDialog = false
            isD11Peeled -> isD11Peeled = false
            showDayLeftSettings -> showDayLeftSettings = false
            showMonthView -> showMonthView = false
        }
    }

    // Always play clean C1 glue-bound tear animation whenever entering Calendar Day View
    LaunchedEffect(isActivePage, showMonthView) {
        if (!isActivePage || showMonthView) return@LaunchedEffect
        isTearing = true
        tearProgress.snapTo(0f)
        delay(160L)
        if (appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onTearOff()
        tearProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 960, easing = LinearEasing)
        )
        isTearing = false
        tearProgress.snapTo(0f)
        if (state.lastCalendarTearDayKey != todayDate.dayKey) {
            onMarkTornToday(todayDate.dayKey)
        }
    }

    fun triggerMonthBurst() {
        if (isFanBursting || showMonthView) return
        if (appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        onTearOff()
        showDayLeftSettings = false
        isD11Peeled = false
        displayYear = todayDate.year
        displayMonth0 = todayDate.monthZeroBased
        selectedDayKey = todayDate.dayKey
        selectedYear = todayDate.year
        selectedMonth0 = todayDate.monthZeroBased
        selectedDayOfMonth = todayDate.dayOfMonth
        selectedDayOfWeek = todayDate.dayOfWeek
        isTearing = false
        showMonthView = true
        isFanBursting = true
        if (appearance.hapticsEnabled) {
            scope.launch {
                performSoftFanTick(context, haptic, 0.42f)
                delay(210L)
                performSoftFanTick(context, haptic, 0.36f)
                delay(230L)
                performSoftFanTick(context, haptic, 0.24f)
                delay(280L)
                performSoftFanTick(context, haptic, 0.13f)
            }
        }
        scope.launch {
            fanProgress.snapTo(0f)
            fanProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1550, easing = DeskFanGlideEasing)
            )
            isFanBursting = false
            fanProgress.snapTo(0f)
        }
    }

    val todayFocus = state.focusHistory[todayDate.dayKey] ?: state.todayFocus
    val todayAlarmCount = remember(state.alarms, todayDate.dayOfWeek) {
        countAlarmsForWeekday(state.alarms, todayDate.dayOfWeek, isToday = true)
    }
    val remindersByDate = remember(state.calendarReminders) {
        state.calendarReminders.groupBy { it.dateKey }
    }
    val notesByDate = remember(state.calendarNotes) {
        state.calendarNotes.groupBy { it.dateKey }
    }
    val todayReminders = remindersByDate[todayDate.dayKey].orEmpty()
    val todayNotes = notesByDate[todayDate.dayKey].orEmpty()
    val upcomingCount = remember(state.calendarReminders, todayDate.dayKey) {
        state.calendarReminders.count { it.enabled && it.dateKey >= todayDate.dayKey }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(sheetBg)
    ) {
        val containerW = maxWidth
        val containerH = maxHeight
        val isLandscape = containerW > containerH
        val rootWidthPx = with(density) { containerW.toPx() }
        val rootHeightPx = with(density) { containerH.toPx() }
        val fanCameraDist = ((rootHeightPx * 1.35f) / 72f).coerceIn(14f, 28f)

        AnimatedContent(
            targetState = showMonthView,
            transitionSpec = {
                (fadeIn(tween(460)) + scaleIn(tween(560, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(240)) + scaleOut(tween(260), targetScale = 0.985f))
            },
            label = "calendarMode"
        ) { monthOpen ->
            if (!monthOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .combinedClickable(
                            interactionSource = sheetInteraction,
                            indication = null,
                            onClick = {},
                            onLongClick = { triggerMonthBurst() }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (isTearing) {
                                    val p = tearProgress.value
                                    val s = 0.985f + 0.015f * (p / 0.65f).coerceIn(0f, 1f)
                                    scaleX = s
                                    scaleY = s
                                    alpha = 0.80f + 0.20f * (p / 0.62f).coerceIn(0f, 1f)
                                }
                            }
                    ) {
                        MonolithDaySheet(
                            date = todayDate,
                            sheetWidth = containerW,
                            sheetHeight = containerH,
                            bgColor = sheetBg,
                            solidBg = solidSheetBg,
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
                            last7FocusMinutes = last7FocusMinutes,
                            todayReminders = todayReminders,
                            todayNotes = todayNotes,
                            upcomingReminderCount = upcomingCount,
                            dayLeftSnap = dayLeftSnap,
                            showDayLeftSettings = showDayLeftSettings,
                            showInteractiveChrome = true,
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
                            onDeleteNote = onDeleteNote,
                            onStreakClick = {
                                if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showStreakDialog = true
                            }
                        )
                    }

                    // Clean C1 glue-bound tearing overlay — NO rings, NO staples, NO binding bar
                    if (isTearing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = tearProgress.value
                                    alpha = when {
                                        p <= 0.20f -> lerpKeyframe(p, 0f, 0f, 0.20f, 0.62f)
                                        p <= 0.72f -> lerpKeyframe(p, 0.20f, 0.62f, 0.72f, 0.28f)
                                        else -> lerpKeyframe(p, 0.72f, 0.28f, 1f, 0f)
                                    }
                                    translationY = when {
                                        p <= 0.20f -> lerpKeyframe(p, 0f, 0f, 0.20f, rootHeightPx * 0.04f)
                                        else -> lerpKeyframe(p, 0.20f, rootHeightPx * 0.04f, 1f, rootHeightPx * 0.90f)
                                    }
                                }
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Black.copy(alpha = 0.85f),
                                        0.48f to Color.Black.copy(alpha = 0.36f),
                                        1f to Color.Transparent
                                    )
                                )
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .safeDrawingPadding()
                                .height(2.dp)
                                .graphicsLayer {
                                    val p = tearProgress.value
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    scaleX = when {
                                        p <= 0.18f -> lerpKeyframe(p, 0f, 0f, 0.18f, 0.42f)
                                        p <= 0.42f -> lerpKeyframe(p, 0.18f, 0.42f, 0.42f, 1f)
                                        else -> 1f
                                    }
                                    alpha = when {
                                        p <= 0.18f -> lerpKeyframe(p, 0f, 0f, 0.18f, 0.80f)
                                        p <= 0.42f -> 0.85f
                                        p <= 0.75f -> lerpKeyframe(p, 0.42f, 0.85f, 0.75f, 0.30f)
                                        else -> lerpKeyframe(p, 0.75f, 0.30f, 1f, 0f)
                                    }
                                }
                                .background(Color(0xFFF4F1EA).copy(alpha = 0.42f))
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = tearProgress.value
                                    cameraDistance = ((rootHeightPx * 1.45f) / 72f).coerceIn(16f, 30f)
                                    transformOrigin = TransformOrigin(0.92f, 0.04f)
                                    translationX = with(density) {
                                        c1Interp(p, 0f, 0f, 4f, 26f, 70f).dp.toPx()
                                    }
                                    translationY = c1Interp(
                                        p,
                                        0f,
                                        with(density) { 5.dp.toPx() },
                                        with(density) { 18.dp.toPx() },
                                        rootHeightPx * 0.38f,
                                        rootHeightPx * 1.12f
                                    )
                                    rotationZ = c1Interp(p, 0f, -1.4f, 5.5f, 15f, 26f)
                                    rotationX = c1Interp(p, 0f, 3f, 12f, 22f, 30f)
                                    val sc = c1Interp(p, 1f, 1f, 1f, 0.95f, 0.86f)
                                    scaleX = sc
                                    scaleY = sc
                                    alpha = if (p < 0.68f) 1f else lerpKeyframe(p, 0.68f, 0.95f, 1f, 0f)
                                }
                        ) {
                            MonolithDaySheet(
                                date = yesterdayDate,
                                sheetWidth = containerW,
                                sheetHeight = containerH,
                                bgColor = solidSheetBg,
                                solidBg = solidSheetBg,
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
                                last7FocusMinutes = emptyList(),
                                todayReminders = emptyList(),
                                todayNotes = emptyList(),
                                upcomingReminderCount = 0,
                                dayLeftSnap = null,
                                showDayLeftSettings = false,
                                showInteractiveChrome = false,
                                onToggleDayLeftSettings = {},
                                onUpdateAppearance = {},
                                onAddReminderClick = {},
                                onToggleReminder = {},
                                onDeleteReminder = {},
                                onDeleteNote = {},
                                onStreakClick = {}
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = tearProgress.value
                                        alpha = if (p < 0.45f) lerpKeyframe(p, 0f, 0f, 0.45f, 0.30f)
                                        else lerpKeyframe(p, 0.45f, 0.30f, 1f, 0.60f)
                                    }
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.68f))
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = tearProgress.value
                                        translationX = lerpKeyframe(p, 0f, -rootWidthPx * 0.45f, 1f, rootWidthPx * 0.48f)
                                        alpha = if (p < 0.35f) lerpKeyframe(p, 0f, 0f, 0.35f, 0.85f)
                                        else lerpKeyframe(p, 0.35f, 0.85f, 1f, 0f)
                                    }
                                    .background(
                                        Brush.linearGradient(
                                            0.28f to Color.Transparent,
                                            0.48f to Color(0xFFFFF8E8).copy(alpha = 0.07f),
                                            0.52f to Color.White.copy(alpha = 0.11f),
                                            0.72f to Color.Transparent
                                        )
                                    )
                            )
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
                    isD11Peeled = isD11Peeled,
                    focusHistory = state.focusHistory,
                    alarms = state.alarms,
                    remindersByDate = remindersByDate,
                    notesByDate = notesByDate,
                    streakDays = state.appOpenStreakDays,
                    appearance = appearance,
                    bgColor = sheetBg,
                    solidBg = solidSheetBg,
                    textColor = sheetText,
                    mutedTextColor = mutedText,
                    accentColor = accent,
                    fontFamily = fontFamily,
                    isLightCard = isLightCard,
                    isLandscape = isLandscape,
                    showDayLeftSettings = showDayLeftSettings,
                    onToggleDayLeftSettings = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDayLeftSettings = !showDayLeftSettings
                    },
                    onUpdateAppearance = onUpdateAppearance,
                    onSetD11Peeled = { peeled ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isD11Peeled = peeled
                    },
                    onSaveNote = { text ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddNote(text, selectedDayKey)
                        isD11Peeled = false
                    },
                    onSaveReminder = { title, hour, minute ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddReminder(title, selectedDayKey, hour, minute)
                        isD11Peeled = false
                    },
                    onToggleReminder = onToggleReminder,
                    onDeleteReminder = onDeleteReminder,
                    onDeleteNote = onDeleteNote,
                    onPrevMonth = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isD11Peeled = false
                        if (displayMonth0 == 0) {
                            displayMonth0 = 11
                            displayYear -= 1
                        } else displayMonth0 -= 1
                    },
                    onNextMonth = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isD11Peeled = false
                        if (displayMonth0 == 11) {
                            displayMonth0 = 0
                            displayYear += 1
                        } else displayMonth0 += 1
                    },
                    onJumpToday = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isD11Peeled = false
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
                        val key = DayLeftHelper.formatDayKey(y, m0, d)
                        if (key == selectedDayKey) {
                            isD11Peeled = !isD11Peeled
                        } else {
                            selectedYear = y
                            selectedMonth0 = m0
                            selectedDayOfMonth = d
                            selectedDayOfWeek = dow
                            selectedDayKey = key
                            isD11Peeled = false
                        }
                        showDayLeftSettings = false
                    },
                    onLongPressDay = { y, m0, d, dow ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectedYear = y
                        selectedMonth0 = m0
                        selectedDayOfMonth = d
                        selectedDayOfWeek = dow
                        selectedDayKey = DayLeftHelper.formatDayKey(y, m0, d)
                        peekDayKey = selectedDayKey
                    },
                    onStreakClick = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showStreakDialog = true
                    },
                    onReturnToSheet = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isD11Peeled = false
                        showMonthView = false
                    }
                )
            }
        }

        // Subtle M14 · Desk-Fan Scatter (360° Fling) with soft translucent matte cards fanning outward
        if (isFanBursting) {
            val cardW = (containerW * 0.34f).coerceIn(108.dp, 150.dp)
            val cardH = (containerH * 0.22f).coerceIn(150.dp, 210.dp)
            val paperBase = lerp(solidSheetBg, Color.White, if (isLightCard) 0.14f else 0.06f)
            val dayBase = todayDate.dayOfMonth

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                for (i in 0 until DESK_FAN_SHEET_COUNT) {
                    val sheetNum = ((dayBase + i) % 31) + 1
                    val angle = (i.toDouble() / DESK_FAN_SHEET_COUNT.toDouble()) * PI * 2.0 + 0.24
                    val dx = cos(angle).toFloat()
                    val dy = sin(angle).toFloat()
                    val stagger = i * 0.032f
                    val distX = rootWidthPx * 0.80f
                    val distY = rootHeightPx * 0.70f

                    Box(
                        modifier = Modifier
                            .size(cardW, cardH)
                            .graphicsLayer {
                                val raw = ((fanProgress.value - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                                val eased = 1f - (1f - raw) * (1f - raw)
                                cameraDistance = fanCameraDist
                                translationX = dx * distX * eased
                                translationY = dy * distY * eased
                                rotationX = dy * 24f * eased
                                rotationY = -dx * 26f * eased
                                rotationZ = dx * 30f * eased
                                val sc = 0.96f - 0.22f * eased
                                scaleX = sc
                                scaleY = sc
                                alpha = when {
                                    raw <= 0.18f -> (raw / 0.18f) * 0.52f
                                    raw <= 0.60f -> 0.52f - ((raw - 0.18f) / 0.42f) * 0.16f
                                    else -> ((1f - raw) / 0.40f).coerceIn(0f, 1f) * 0.36f
                                }
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(paperBase.copy(alpha = 0.72f))
                            .border(0.6.dp, sheetText.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sheetNum.toString().padStart(2, '0'),
                            color = sheetText.copy(alpha = 0.46f),
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 40.sp,
                            letterSpacing = (-2).sp
                        )
                    }
                }
            }
        }

        // Day View "+ Remind me" modal (for future/someday reminders)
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

        // SD4 · Monolith Poster Streak Dialog
        StreakMonolithDialog(
            visible = showStreakDialog,
            streakDays = state.appOpenStreakDays,
            appOpenDays = state.appOpenDays,
            accentColor = accent,
            onDismiss = { showStreakDialog = false }
        )

        // Long-press Day Peek Card showing all notes and reminders for that date
        AnimatedVisibility(
            visible = peekDayKey != null,
            enter = fadeIn(tween(180)) + scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.94f),
            exit = fadeOut(tween(150)) + scaleOut(tween(160), targetScale = 0.96f)
        ) {
            val activePeekKey = peekDayKey ?: return@AnimatedVisibility
            DayPeekOverlay(
                dateKey = activePeekKey,
                notes = notesByDate[activePeekKey].orEmpty(),
                reminders = remindersByDate[activePeekKey].orEmpty(),
                cardColor = solidSheetBg,
                textColor = sheetText,
                mutedText = mutedText,
                accentColor = accent,
                fontFamily = fontFamily,
                onToggleReminder = onToggleReminder,
                onDeleteReminder = onDeleteReminder,
                onDeleteNote = onDeleteNote,
                onAddClick = {
                    peekDayKey = null
                    isD11Peeled = true
                },
                onDismiss = { peekDayKey = null }
            )
        }
    }
}

/**
 * Faithful E · Monolith Editorial Day View:
 * - Big JANUARY on line 1, quiet "2027 · W01 · 363 LEFT" on line 2
 * - Giant cropped ghost numeral positioned high in the upper-right corner
 * - Monumental tight hero date numeral with inline Day Left dot right beneath it
 * - Full-width 7 equal focus/streak bars above streak + latest reminder/note
 * - Quiet "Hold anywhere for month" hint text + single "+ Remind me" pill
 */
@Composable
private fun MonolithDaySheet(
    date: CalendarSheetDate,
    sheetWidth: Dp,
    sheetHeight: Dp,
    bgColor: Color,
    solidBg: Color,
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
    last7FocusMinutes: List<Int>,
    todayReminders: List<CalendarReminder>,
    todayNotes: List<CalendarNote>,
    upcomingReminderCount: Int,
    dayLeftSnap: DayLeftSnapshot?,
    showDayLeftSettings: Boolean,
    showInteractiveChrome: Boolean,
    onToggleDayLeftSettings: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onAddReminderClick: () -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onStreakClick: () -> Unit
) {
    val dayStr = date.dayOfMonth.toString().padStart(2, '0')
    val dayFontSp = if (isLandscape) {
        (sheetHeight.value * 0.38f).coerceIn(72f, 134f).sp
    } else {
        minOf(sheetWidth.value * 0.42f, sheetHeight.value * 0.25f).coerceIn(112f, 172f).sp
    }
    val ghostFontSp = if (isLandscape) {
        (sheetHeight.value * 0.96f).coerceIn(220f, 380f).sp
    } else {
        minOf(sheetWidth.value * 0.90f, sheetHeight.value * 0.44f).coerceIn(250f, 360f).sp
    }
    val hairlineColor = textColor.copy(alpha = if (isLightCard) 0.16f else 0.14f)
    val latestLine = todayReminders.firstOrNull()?.let {
        "${it.title} · ${String.format(Locale.US, "%02d:%02d", it.hour, it.minute)}"
    } ?: todayNotes.firstOrNull()?.text

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(solidBg)
            .background(bgColor)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        textColor.copy(alpha = if (isLightCard) 0.03f else 0.042f),
                        Color.Transparent
                    ),
                    radius = 900f
                )
            )
    ) {
        // Giant cropped ghost numeral anchored high in upper-right (true E placement)
        Text(
            text = dayStr,
            color = textColor.copy(alpha = if (isLightCard) 0.05f else 0.055f),
            fontFamily = fontFamily,
            fontWeight = FontWeight.Black,
            fontSize = ghostFontSp,
            lineHeight = ghostFontSp * 0.84f,
            letterSpacing = (-16).sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = if (isLandscape) 42.dp else 44.dp, y = if (isLandscape) 8.dp else 54.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (isLandscape) 26.dp else 22.dp, vertical = if (isLandscape) 12.dp else 20.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // True E top header: big JANUARY, quiet metadata line below (no cutting hairline)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = date.monthName,
                            color = accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isLandscape) 13.sp else 14.sp,
                            letterSpacing = 2.6.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "${date.year} · W${date.weekOfYear.toString().padStart(2, '0')} · ${date.daysRemainingInYear} LEFT",
                            color = mutedTextColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp,
                            maxLines = 1
                        )
                    }

                    if (showInteractiveChrome) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (showDayLeftSettings) accentColor else textColor.copy(alpha = 0.06f))
                                .border(0.8.dp, textColor.copy(alpha = 0.10f), CircleShape)
                                .clickable(onClick = onToggleDayLeftSettings),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Day Left settings",
                                tint = if (showDayLeftSettings) contrastContentColor(accentColor) else mutedTextColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showInteractiveChrome && showDayLeftSettings,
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
            }

            // Center hero block: SATURDAY -> monumental tight 02 -> inline Day Left indicator
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = date.weekdayName,
                    color = textColor.copy(alpha = 0.78f),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isLandscape) 12.sp else 14.sp,
                    letterSpacing = 4.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(if (isLandscape) 2.dp else 4.dp))
                Text(
                    text = dayStr,
                    color = textColor,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = dayFontSp,
                    lineHeight = dayFontSp * 0.84f,
                    letterSpacing = (-6).sp,
                    maxLines = 1
                )

                if (dayLeftSnap != null) {
                    Spacer(Modifier.height(if (isLandscape) 10.dp else 14.dp))
                    Box(
                        modifier = Modifier
                            .width(if (isLandscape) 180.dp else 210.dp)
                            .height(0.9.dp)
                            .background(textColor.copy(alpha = 0.22f))
                    )
                    Spacer(Modifier.height(9.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = DayLeftHelper.formatSheetLabel(dayLeftSnap),
                            color = accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "· ${DayLeftHelper.formatCompactRange(appearance)}",
                            color = mutedTextColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // Full-width editorial footer: hairline -> 7 equal-width bars -> streak/latest -> hint + pill
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 11.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.9.dp)
                        .background(hairlineColor)
                )

                if (showInteractiveChrome && last7FocusMinutes.size == 7) {
                    val maxMins = (last7FocusMinutes.maxOrNull() ?: 0).coerceAtLeast(30)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isLandscape) 26.dp else 34.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        last7FocusMinutes.forEachIndexed { idx, mins ->
                            val opened = last7OpenFlags.getOrNull(idx) == true
                            val frac = when {
                                mins > 0 -> (mins.toFloat() / maxMins.toFloat()).coerceIn(0.24f, 1f)
                                opened -> 0.30f
                                else -> 0.18f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        when {
                                            mins > 0 -> accentColor.copy(alpha = if (idx == 6) 1f else 0.78f)
                                            opened -> accentColor.copy(alpha = 0.34f)
                                            else -> textColor.copy(alpha = 0.14f)
                                        }
                                    )
                            )
                        }
                    }
                }

                if (showInteractiveChrome) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StreakConstellationPill(
                            streakDays = streakDays,
                            accentColor = accentColor,
                            onClick = onStreakClick
                        )
                        val rightText = latestLine
                            ?: if (upcomingReminderCount > 0) "$upcomingReminderCount planned"
                            else if (alarmCount > 0) (if (alarmCount == 1) "1 alarm" else "$alarmCount alarms")
                            else "Clear day"
                        Text(
                            text = rightText,
                            color = mutedTextColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }

                    // Quiet editorial text hint (Remind me button removed from Day view)
                    Text(
                        text = "Hold anywhere for month",
                        color = mutedTextColor.copy(alpha = 0.78f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
            .clip(RoundedCornerShape(14.dp))
            .background(textColor.copy(alpha = 0.05f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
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
            FlaplyGhostSwitch(
                checked = appearance.dayLeftEnabled,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(dayLeftEnabled = enabled) } },
                accentColor = accentColor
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
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(textColor.copy(alpha = 0.06f))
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
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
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
private fun NoteRowCompact(
    note: CalendarNote,
    textColor: Color,
    mutedText: Color,
    onDelete: () -> Unit
) {
    AnimatedDeleteContainer(
        itemKey = note.id,
        promptText = "Delete note?",
        iconTint = mutedText,
        onConfirmedDelete = onDelete,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NoteAmber.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) { deleteBtn ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(NoteAmber)
            )
            Text(
                text = note.text,
                color = textColor.copy(alpha = 0.90f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            deleteBtn()
        }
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
    AnimatedDeleteContainer(
        itemKey = reminder.id,
        promptText = "Delete reminder?",
        iconTint = mutedText,
        onConfirmedDelete = onDelete,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(textColor.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) { deleteBtn ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (reminder.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                contentDescription = "Toggle reminder",
                tint = if (reminder.enabled) accentColor else mutedText,
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onToggle)
            )
            Text(
                text = reminder.title,
                color = if (reminder.enabled) textColor else mutedText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = timeStr,
                color = if (reminder.enabled) accentColor else mutedText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            deleteBtn()
        }
    }
}

/**
 * H1 · Heatmap × Watermark (borderless, zero horizontal rulers)
 * - Fixed 2-line portrait header: action pills on top "2027 · Q3" line, FULL-WIDTH month name below (zero AU...!)
 * - Dynamic 5 or 6 week rows (never shows a wasted trailing row of all next-month days)
 * - D11 · Corner Dog-Ear Peel summary card docked at the bottom
 */
@OptIn(ExperimentalFoundationApi::class)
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
    isD11Peeled: Boolean,
    focusHistory: Map<String, DailyFocusDay>,
    alarms: List<AlarmEntry>,
    remindersByDate: Map<String, List<CalendarReminder>>,
    notesByDate: Map<String, List<CalendarNote>>,
    streakDays: Int,
    appearance: AppearanceSettings,
    bgColor: Color,
    solidBg: Color,
    textColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    isLightCard: Boolean,
    isLandscape: Boolean,
    showDayLeftSettings: Boolean,
    onToggleDayLeftSettings: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onSetD11Peeled: (Boolean) -> Unit,
    onSaveNote: (String) -> Unit,
    onSaveReminder: (title: String, hour: Int, minute: Int) -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectDay: (year: Int, month0: Int, day: Int, dayOfWeek: Int) -> Unit,
    onLongPressDay: (year: Int, month0: Int, day: Int, dayOfWeek: Int) -> Unit,
    onStreakClick: () -> Unit,
    onReturnToSheet: () -> Unit
) {
    val symbols = remember { DateFormatSymbols.getInstance(Locale.getDefault()) }
    val monthName = remember(displayMonth0) {
        symbols.months[displayMonth0].uppercase(Locale.getDefault())
    }
    val monthNumWatermark = remember(displayMonth0) {
        (displayMonth0 + 1).toString().padStart(2, '0')
    }
    val quarter = remember(displayMonth0) { (displayMonth0 / 3) + 1 }
    val gridCells = remember(displayYear, displayMonth0) {
        val cells = IntArray(42)
        if (!FlaplyNative.buildMonthGrid(displayYear, displayMonth0 + 1, false, cells)) {
            buildMonthGridJvmFallback(displayYear, displayMonth0 + 1, false, cells)
        }
        cells
    }
    // Dynamic 5 or 6 rows — drop the 6th row if it contains zero days of the displayed month
    val rowCount = remember(gridCells) {
        val hasRow6CurrentMonth = (35 until 42).any { (gridCells[it] shr 8) == 1 }
        if (hasRow6CurrentMonth) 6 else 5
    }
    val isCurrentMonth = displayYear == todayDate.year && displayMonth0 == todayDate.monthZeroBased
    val weekHeaders = remember { listOf("S", "M", "T", "W", "T", "F", "S") }
    val onAccent = contrastContentColor(accentColor)

    val selectedFocus = focusHistory[selectedDayKey]
    val selectedFocusMins = selectedFocus?.focusMinutes ?: 0
    val focusLabel = remember(selectedFocusMins) {
        when {
            selectedFocusMins <= 0 -> "0m"
            selectedFocusMins >= 60 -> "${selectedFocusMins / 60}h ${selectedFocusMins % 60}m"
            else -> "${selectedFocusMins}m"
        }
    }
    val selectedIsToday = selectedDayKey == todayDate.dayKey
    val selectedAlarmCount = remember(alarms, selectedDayOfWeek, selectedIsToday) {
        countAlarmsForWeekday(alarms, selectedDayOfWeek, selectedIsToday)
    }
    val selectedReminders = remindersByDate[selectedDayKey].orEmpty()
    val selectedNotes = notesByDate[selectedDayKey].orEmpty()
    val selectedDowShort = remember(selectedDayOfWeek) {
        symbols.shortWeekdays[selectedDayOfWeek].uppercase(Locale.getDefault())
    }

    var d11Tab by remember(selectedDayKey) { mutableStateOf(D11Tab.NOTE) }
    var d11Draft by remember(selectedDayKey, isD11Peeled) { mutableStateOf("") }
    var d11Hour by remember(selectedDayKey, isD11Peeled) { mutableIntStateOf(18) }
    var d11Minute by remember(selectedDayKey, isD11Peeled) { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val d11Density = LocalDensity.current
    val d11Haptic = LocalHapticFeedback.current
    val d11Scope = rememberCoroutineScope()
    val d11PeelAnim = remember { Animatable(0f) }
    var d11CrossedDetent by remember { mutableStateOf(false) }

    val d11BreatheTransition = rememberInfiniteTransition(label = "d11DogEarBreathe")
    val d11Breath by d11BreatheTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d11DogEarBreathVal"
    )
    val d11FlapFront = remember(solidBg, textColor) {
        lerp(solidBg.copy(alpha = 1f), textColor, 0.14f)
    }
    val d11FlapHighlight = remember(d11FlapFront) { lerp(d11FlapFront, Color.White, 0.24f) }
    val d11PlusPaint = remember(onAccent) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onAccent.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    LaunchedEffect(isD11Peeled) {
        if (isD11Peeled) {
            if (d11PeelAnim.value < 0.99f) {
                d11PeelAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
                )
            }
            delay(40L)
            runCatching { focusRequester.requestFocus() }
        } else {
            if (d11PeelAnim.value > 0.01f) {
                d11PeelAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(solidBg)
            .background(bgColor)
    ) {
        // Giant faint cropped month watermark (H1 · Heatmap × Watermark)
        Text(
            text = monthNumWatermark,
            color = textColor.copy(alpha = if (isLightCard) 0.042f else 0.048f),
            fontFamily = fontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (isLandscape) 240.sp else 300.sp,
            lineHeight = if (isLandscape) 210.sp else 260.sp,
            letterSpacing = (-16).sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 34.dp, y = if (isLandscape) (-12).dp else 28.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (isLandscape) 20.dp else 16.dp, vertical = if (isLandscape) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
        ) {
            // FIXED 2-line portrait header: action pills above, FULL-WIDTH month name below (zero truncation!)
            Column(verticalArrangement = Arrangement.spacedBy(if (isLandscape) 2.dp else 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$displayYear · Q$quarter",
                        color = accentColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        maxLines = 1
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StreakConstellationPill(
                            streakDays = streakDays,
                            accentColor = accentColor,
                            compact = true,
                            onClick = onStreakClick
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (showDayLeftSettings) accentColor else textColor.copy(alpha = 0.06f))
                                .clickable(onClick = onToggleDayLeftSettings),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Day Left settings",
                                tint = if (showDayLeftSettings) onAccent else mutedTextColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        if (!isCurrentMonth) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accentColor.copy(alpha = 0.15f))
                                    .clickable(onClick = onJumpToday)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Today", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .heightIn(min = 30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(textColor.copy(alpha = 0.08f))
                                .clickable(onClick = onReturnToSheet)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Today, contentDescription = "Back to day", tint = textColor, modifier = Modifier.size(13.dp))
                            Text("Day", color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                // Full-width Month Title row — even SEPTEMBER & DECEMBER fit cleanly with zero ellipsis
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = monthName,
                        color = textColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = if (isLandscape) 22.sp else 28.sp,
                        letterSpacing = (-0.6).sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(textColor.copy(alpha = 0.06f))
                                .clickable(onClick = onPrevMonth),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = textColor, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(textColor.copy(alpha = 0.06f))
                                .clickable(onClick = onNextMonth),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = textColor, modifier = Modifier.size(18.dp))
                        }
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

            // Borderless weekday header row (zero horizontal rulers)
            Row(modifier = Modifier.fillMaxWidth()) {
                weekHeaders.forEach { label ->
                    Text(
                        text = label,
                        color = mutedTextColor.copy(alpha = 0.72f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // H1 borderless heatmap grid — dynamic 5 or 6 rows, full brightness always
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (row in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                            val focusMins = focusHistory[cellKey]?.focusMinutes ?: 0
                            val heatAlpha = if (inMonth) heatmapAlpha(focusMins) else 0f
                            val hasAlarm = inMonth && countAlarmsForWeekday(alarms, dayOfWeek, isToday) > 0
                            val hasReminder = remindersByDate[cellKey]?.isNotEmpty() == true
                            val hasNote = notesByDate[cellKey]?.isNotEmpty() == true

                            val cellFg = when {
                                isToday -> onAccent
                                inMonth -> textColor
                                else -> textColor.copy(alpha = 0.22f)
                            }
                            val cellBg = when {
                                isToday -> accentColor
                                heatAlpha > 0f -> accentColor.copy(alpha = heatAlpha)
                                inMonth -> textColor.copy(alpha = 0.032f)
                                else -> Color.Transparent
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cellBg)
                                    .then(
                                        if (isSelected && !isToday) {
                                            Modifier.border(1.4.dp, textColor.copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                                        } else Modifier
                                    )
                                    .combinedClickable(
                                        onClick = { onSelectDay(cellY, cellM0, day, dayOfWeek) },
                                        onLongClick = { onLongPressDay(cellY, cellM0, day, dayOfWeek) }
                                    ),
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
                                        fontWeight = if (isToday || isSelected || focusMins >= 60) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        fontSize = if (isLandscape) 12.sp else 14.sp,
                                        maxLines = 1
                                    )
                                    if (hasReminder || hasNote || hasAlarm) {
                                        Spacer(Modifier.height(3.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasReminder) {
                                                Box(
                                                    Modifier
                                                        .width(12.dp)
                                                        .height(2.5.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(if (isToday) onAccent else accentColor)
                                                )
                                            }
                                            if (hasNote) {
                                                Box(
                                                    Modifier
                                                        .size(4.5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isToday) onAccent else NoteAmber)
                                                )
                                            }
                                            if (!hasReminder && !hasNote && hasAlarm) {
                                                Box(
                                                    Modifier
                                                        .size(3.5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isToday) onAccent.copy(alpha = 0.7f) else textColor.copy(alpha = 0.42f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // D11 · Physical Corner Dog-Ear Peel Summary Card (matches Timer DogEarPeelStop!)
            val d11PeelVal = d11PeelAnim.value.coerceIn(0f, 1f)
            val d11BaseLegPx = with(d11Density) { 46.dp.toPx() }
            val d11BreathPx = with(d11Density) { 6.dp.toPx() }
            val d11DragDistPx = with(d11Density) { 130.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isLandscape) 94.dp else 120.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(solidBg.copy(alpha = 0.82f))
                    .border(1.dp, textColor.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .animateContentSize(animationSpec = tween(220))
            ) {
                if (d11PeelVal < 0.78f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = (1f - ((d11PeelVal - 0.25f) / 0.50f)).coerceIn(0f, 1f)
                            }
                            .padding(start = 15.dp, top = 13.dp, end = 58.dp, bottom = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = selectedDayOfMonth.toString().padStart(2, '0'),
                                color = textColor,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = if (isLandscape) 26.sp else 32.sp,
                                lineHeight = if (isLandscape) 26.sp else 32.sp,
                                letterSpacing = (-1).sp
                            )
                            Text(
                                text = "$selectedDowShort · $focusLabel" +
                                    if (selectedAlarmCount > 0) " · ${selectedAlarmCount}a" else "",
                                color = mutedTextColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        val previewLine = selectedNotes.firstOrNull()?.text
                            ?: selectedReminders.firstOrNull()?.let {
                                "${it.title} · ${String.format(Locale.US, "%02d:%02d", it.hour, it.minute)}"
                            }
                            ?: "Clear day"
                        Text(
                            text = previewLine,
                            color = textColor.copy(alpha = if (selectedNotes.isEmpty() && selectedReminders.isEmpty()) 0.56f else 0.78f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "${selectedNotes.size} note${if (selectedNotes.size == 1) "" else "s"}",
                                    color = NoteAmber,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${selectedReminders.size} reminder${if (selectedReminders.size == 1) "" else "s"}",
                                    color = accentColor,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Peel to add",
                                color = mutedTextColor.copy(alpha = 0.70f),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                } else {
                    // Peeled inline composer: Note | Remind (fades cleanly as peel completes)
                    val isNote = d11Tab == D11Tab.NOTE
                    val modeColor = if (isNote) NoteAmber else accentColor
                    val modeOnColor = if (isNote) Color(0xFF141008) else onAccent

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = ((d11PeelVal - 0.78f) / 0.22f).coerceIn(0f, 1f)
                            }
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isNote) NoteAmber.copy(alpha = 0.20f) else Color.Transparent)
                                        .clickable { d11Tab = D11Tab.NOTE }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "✎ Note",
                                        color = if (isNote) NoteAmber else mutedTextColor,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = if (isNote) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (!isNote) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                                        .clickable { d11Tab = D11Tab.REMINDER }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "◷ Remind",
                                        color = if (!isNote) accentColor else mutedTextColor,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = if (!isNote) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                            Text(
                                text = "Close",
                                color = mutedTextColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSetD11Peeled(false) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(textColor.copy(alpha = 0.06f))
                                    .border(1.dp, modeColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 11.dp, vertical = 9.dp)
                            ) {
                                if (d11Draft.isEmpty()) {
                                    Text(
                                        text = if (isNote) "Write a note…"
                                        else "Remind at ${d11Hour.toString().padStart(2, '0')}:00…",
                                        color = mutedTextColor,
                                        fontSize = 12.5.sp,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = d11Draft,
                                    onValueChange = { d11Draft = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = textColor, fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                    cursorBrush = SolidColor(modeColor),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        val clean = d11Draft.trim()
                                        if (clean.isNotEmpty()) {
                                            if (isNote) onSaveNote(clean) else onSaveReminder(clean, d11Hour, d11Minute)
                                        }
                                    }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (d11Draft.trim().isNotEmpty()) modeColor else textColor.copy(alpha = 0.08f))
                                    .clickable(enabled = d11Draft.trim().isNotEmpty()) {
                                        val clean = d11Draft.trim()
                                        if (isNote) onSaveNote(clean) else onSaveReminder(clean, d11Hour, d11Minute)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Save",
                                    color = if (d11Draft.trim().isNotEmpty()) modeOnColor else mutedTextColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (!isNote) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(textColor.copy(alpha = 0.04f))
                                    .border(0.8.dp, accentColor.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TIME",
                                    color = mutedTextColor,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    modifier = Modifier.padding(end = 10.dp)
                                )
                                WheelRollerPicker(
                                    label = "",
                                    value = d11Hour,
                                    range = 0..23,
                                    accentColor = accentColor,
                                    width = 64.dp,
                                    itemHeight = 28.dp,
                                    onValueChange = { d11Hour = it }
                                )
                                Text(
                                    text = ":",
                                    color = accentColor,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                WheelRollerPicker(
                                    label = "",
                                    value = d11Minute,
                                    range = 0..59,
                                    accentColor = accentColor,
                                    width = 64.dp,
                                    itemHeight = 28.dp,
                                    onValueChange = { d11Minute = it }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Focus", "Idea", "Errand", "Later").forEach { tag ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(NoteAmber.copy(alpha = 0.12f))
                                            .border(0.8.dp, NoteAmber.copy(alpha = 0.28f), RoundedCornerShape(50))
                                            .clickable {
                                                d11Draft = if (d11Draft.isBlank()) "$tag: " else "$d11Draft #$tag"
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            color = NoteAmber,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        if (isNote && selectedNotes.isNotEmpty()) {
                            selectedNotes.take(2).forEach { note ->
                                NoteRowCompact(note, textColor, mutedTextColor) { onDeleteNote(note.id) }
                            }
                        } else if (!isNote && selectedReminders.isNotEmpty()) {
                            selectedReminders.take(2).forEach { rem ->
                                ReminderRowCompact(
                                    rem, accentColor, textColor, mutedTextColor,
                                    onToggle = { onToggleReminder(rem.id) },
                                    onDelete = { onDeleteReminder(rem.id) }
                                )
                            }
                        }
                    }
                }

                // Full-card-bound physical dog-ear peel overlay (mirrors DogEarPeelStop.kt)
                if (d11PeelVal < 0.99f) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        val fullSweepLeg = (w + h) * 1.05f
                        val idleLeg = (d11BaseLegPx + d11Breath * d11BreathPx).coerceAtMost(min(w, h) * 0.56f)
                        val p = d11PeelVal
                        val leg = idleLeg + (fullSweepLeg - idleLeg) * p
                        val overlayFade = if (p < 0.72f) 1f else ((1f - p) / 0.28f).coerceIn(0f, 1f)

                        val bottomPt = Offset(w - leg, h)
                        val rightPt = Offset(w, h - leg)
                        val tipPt = Offset(w - leg, h - leg)

                        // 1. Exposed accent corner wedge with soft gradient
                        val exposedPath = Path().apply {
                            moveTo(bottomPt.x, bottomPt.y)
                            lineTo(w, h)
                            lineTo(rightPt.x, rightPt.y)
                            close()
                        }
                        drawPath(
                            path = exposedPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = overlayFade),
                                    lerp(accentColor, Color.Black, 0.16f).copy(alpha = overlayFade)
                                ),
                                start = Offset((w - leg * 0.7f).coerceAtLeast(0f), (h - leg * 0.7f).coerceAtLeast(0f)),
                                end = Offset(w, h)
                            )
                        )

                        // Rotated "+" glyph settling smoothly during peel
                        val labelCx = (w - leg * 0.28f).coerceAtLeast(w * 0.50f)
                        val labelCy = (h - leg * 0.28f).coerceAtLeast(h * 0.50f)
                        val labelAngle = -45f * (1f - (p * 1.25f).coerceIn(0f, 1f))
                        d11PlusPaint.alpha = (overlayFade * 255f).toInt().coerceIn(0, 255)
                        d11PlusPaint.textSize = (leg * 0.34f).coerceIn(16.sp.toPx(), 28.sp.toPx())
                        drawContext.canvas.nativeCanvas.apply {
                            save()
                            rotate(labelAngle, labelCx, labelCy)
                            drawText("+", labelCx, labelCy + d11PlusPaint.textSize * 0.34f, d11PlusPaint)
                            restore()
                        }

                        // 2. Diagonal crease drop shadow cast onto the exposed wedge
                        if (p < 0.96f) {
                            val shadowLen = (leg * 0.24f).coerceAtMost(24.dp.toPx())
                            val shadowPath = Path().apply {
                                moveTo(bottomPt.x, bottomPt.y)
                                lineTo((bottomPt.x + shadowLen * 0.72f).coerceAtMost(w), bottomPt.y)
                                lineTo(rightPt.x, (rightPt.y + shadowLen * 0.72f).coerceAtMost(h))
                                lineTo(rightPt.x, rightPt.y)
                                close()
                            }
                            drawPath(
                                path = shadowPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.46f * overlayFade), Color.Transparent),
                                    start = Offset(w - leg * 0.5f, h - leg * 0.5f),
                                    end = Offset(w - leg * 0.5f + shadowLen, h - leg * 0.5f + shadowLen)
                                )
                            )
                        }

                        // 3. Real reflected folded-back paper dog-ear flap
                        val tipRound = 12.dp.toPx().coerceAtMost(leg * 0.32f)
                        val flapPath = Path().apply {
                            moveTo(bottomPt.x, bottomPt.y)
                            lineTo(tipPt.x, tipPt.y + tipRound)
                            quadraticTo(tipPt.x, tipPt.y, tipPt.x + tipRound, tipPt.y)
                            lineTo(rightPt.x, rightPt.y)
                            close()
                        }
                        drawPath(
                            path = flapPath,
                            color = Color.Black.copy(alpha = 0.32f * overlayFade),
                            style = Stroke(width = 5.dp.toPx())
                        )
                        drawPath(
                            path = flapPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    d11FlapHighlight.copy(alpha = overlayFade),
                                    d11FlapFront.copy(alpha = overlayFade),
                                    lerp(d11FlapFront, Color.Black, 0.22f).copy(alpha = overlayFade)
                                ),
                                start = tipPt,
                                end = Offset(w - leg * 0.45f, h - leg * 0.45f)
                            )
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.46f * overlayFade),
                            start = bottomPt,
                            end = rightPt,
                            strokeWidth = 1.2.dp.toPx()
                        )
                        drawPath(
                            path = flapPath,
                            color = Color.White.copy(alpha = 0.20f * overlayFade),
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }
                }

                // Bottom-right touch zone supporting BOTH diagonal drag-to-peel AND tap-to-peel
                if (!isD11Peeled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(96.dp)
                            .pointerInput(selectedDayKey) {
                                detectTapGestures(onTap = { onSetD11Peeled(true) })
                            }
                            .pointerInput(selectedDayKey, d11DragDistPx) {
                                var accumUpLeft = 0f
                                detectDragGestures(
                                    onDragStart = {
                                        accumUpLeft = 0f
                                        d11CrossedDetent = false
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val diag = (-dragAmount.x - dragAmount.y) * 0.72f
                                        accumUpLeft = (accumUpLeft + diag).coerceAtLeast(0f)
                                        val frac = (accumUpLeft / d11DragDistPx).coerceIn(0f, 1f)
                                        if (frac >= 0.42f && !d11CrossedDetent && appearance.hapticsEnabled) {
                                            d11CrossedDetent = true
                                            d11Haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        d11Scope.launch { d11PeelAnim.snapTo(frac) }
                                    },
                                    onDragCancel = {
                                        d11Scope.launch {
                                            d11PeelAnim.animateTo(
                                                0f,
                                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        if (d11PeelAnim.value >= 0.36f) {
                                            onSetD11Peeled(true)
                                        } else {
                                            d11Scope.launch {
                                                d11PeelAnim.animateTo(
                                                    0f,
                                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                    )
                }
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
            .background(Color.Black.copy(alpha = 0.68f))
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
                .bottomGlowGhost(
                    accentColor = accentColor,
                    isActive = true,
                    cornerRadius = cardRadius,
                    surfaceColor = cardColor,
                    surfaceAlpha = 0.98f,
                    borderAlpha = 0.20f,
                    glowStrength = 0.8f
                )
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
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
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
                    .clip(RoundedCornerShape(12.dp))
                    .background(textColor.copy(alpha = 0.06f))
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
                            .background(if (selected) accentColor else textColor.copy(alpha = 0.07f))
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
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelRollerPicker(
                    label = "HOUR",
                    value = hour,
                    range = 0..23,
                    accentColor = accentColor,
                    width = 86.dp,
                    itemHeight = 36.dp,
                    onValueChange = { hour = it }
                )
                Text(
                    text = ":",
                    color = accentColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                )
                WheelRollerPicker(
                    label = "MIN",
                    value = minute,
                    range = 0..59,
                    accentColor = accentColor,
                    width = 86.dp,
                    itemHeight = 36.dp,
                    onValueChange = { minute = it }
                )
            }

            FlaplyGhostButton(
                onClick = {
                    if (title.trim().isNotEmpty()) {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave(title.trim(), dateKey, hour, minute)
                    }
                },
                enabled = title.trim().isNotEmpty(),
                accentColor = accentColor,
                isPrimary = true,
                textColor = accentColor,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
            ) {
                Text("Save Reminder", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun DayPeekOverlay(
    dateKey: String,
    notes: List<CalendarNote>,
    reminders: List<CalendarReminder>,
    cardColor: Color,
    textColor: Color,
    mutedText: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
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
                .widthIn(max = 400.dp)
                .bottomGlowGhost(
                    accentColor = accentColor,
                    isActive = true,
                    cornerRadius = 24.dp,
                    surfaceColor = cardColor,
                    surfaceAlpha = 0.98f,
                    borderAlpha = 0.22f,
                    glowStrength = 0.85f
                )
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "DAY PEEK",
                        color = accentColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = dateKey,
                        color = textColor,
                        fontFamily = fontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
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

            if (notes.isEmpty() && reminders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(textColor.copy(alpha = 0.04f))
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Clear day. Nothing saved yet.",
                        color = mutedText,
                        fontSize = 12.5.sp
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (reminders.isNotEmpty()) {
                        Text(
                            text = "REMINDERS (${reminders.size})",
                            color = accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        reminders.forEach { rem ->
                            ReminderRowCompact(
                                reminder = rem,
                                accentColor = accentColor,
                                textColor = textColor,
                                mutedText = mutedText,
                                onToggle = { onToggleReminder(rem.id) },
                                onDelete = { onDeleteReminder(rem.id) }
                            )
                        }
                    }
                    if (notes.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "NOTES (${notes.size})",
                            color = NoteAmber,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        notes.forEach { note ->
                            NoteRowCompact(
                                note = note,
                                textColor = textColor,
                                mutedText = mutedText,
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlaplyGhostButton(
                    onClick = onDismiss,
                    accentColor = accentColor,
                    isPrimary = false,
                    textColor = textColor.copy(alpha = 0.8f),
                    cornerRadius = 50.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                FlaplyGhostButton(
                    onClick = onAddClick,
                    accentColor = accentColor,
                    isPrimary = true,
                    textColor = accentColor,
                    cornerRadius = 50.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Add", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

