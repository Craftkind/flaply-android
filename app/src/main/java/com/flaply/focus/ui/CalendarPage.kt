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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlin.math.pow
import kotlin.math.sin

private val NoteAmber = Color(0xFFFFB74D)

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
    val week = get(Calendar.WEEK_OF_YEAR)
    val dayOfYear = get(Calendar.DAY_OF_YEAR)
    val maxDays = getActualMaximum(Calendar.DAY_OF_YEAR)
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

/** Piece-wise linear keyframe interpolation for clean C1 glue-bound tear physics. */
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
    else -> 0.60f
}

private enum class SpotlightMode { NONE, ACTIONS, NOTE, REMIND }

/**
 * Flaply v1.3.8 Calendar:
 * - Day View: E · Monolith Editorial (full-screen edge-to-edge, zero rings/staples/binding bars)
 * - Tear Animation: C1 · Glue-Bound Block Rip physics + Q6 · Soft Cotton Slip sound
 * - Month View: H1 · Heatmap × Watermark (borderless, zero horizontal rulers)
 * - Day Tap: D10 · Top Spotlight Bar (inline Note / Remind clear of the keyboard)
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
        targetValue = if (isSheetPressed && !isBursting) 0.985f else 1f,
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
    var spotlightMode by remember { mutableStateOf(SpotlightMode.NONE) }

    BackHandler(enabled = showMonthView || showReminderDialog || showDayLeftSettings) {
        when {
            showReminderDialog -> showReminderDialog = false
            spotlightMode != SpotlightMode.NONE -> spotlightMode = SpotlightMode.NONE
            showDayLeftSettings -> showDayLeftSettings = false
            showMonthView -> showMonthView = false
        }
    }

    // Clean C1 glue-bound block rip (960 ms) + Q6 Soft Cotton Slip sound synced at release
    LaunchedEffect(isActivePage, todayDate.dayKey, state.lastCalendarTearDayKey, tearReplayCounter) {
        if (!isActivePage || showMonthView) return@LaunchedEffect
        val shouldAutoTear = state.lastCalendarTearDayKey != todayDate.dayKey
        val isManualReplay = tearReplayCounter > 0
        if (!shouldAutoTear && !isManualReplay) return@LaunchedEffect

        isTearing = true
        tearProgress.snapTo(0f)
        delay(180L)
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
        if (shouldAutoTear) {
            onMarkTornToday(todayDate.dayKey)
        }
    }

    fun triggerMonthBurst() {
        if (isBursting || showMonthView) return
        if (appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        onTearOff()
        showDayLeftSettings = false
        spotlightMode = SpotlightMode.NONE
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
                animationSpec = tween(durationMillis = 820, easing = LinearEasing)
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
        val burstCameraDistance = ((rootHeightPx * 1.25f) / 72f).coerceIn(14f, 28f)

        AnimatedContent(
            targetState = showMonthView,
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(tween(290, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.985f))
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
                    // Today's revealed full-screen E · Monolith Editorial sheet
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
                            onReplayTear = {
                                if (!isTearing) tearReplayCounter++
                            }
                        )
                    }

                    // Clean C1 glue-bound tearing overlay — NO rings, NO staples, NO binding bar
                    if (isTearing) {
                        // Soft cast shadow sweeping across today's revealed sheet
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

                        // Transient raw-paper ivory hairline seam visible ONLY mid-tear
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

                        // Yesterday's sheet — tug, tilt, glue release, fall away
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
                                onReplayTear = {}
                            )
                            // Paper shade ramp darkening as sheet tilts away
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
                            // Subtle diagonal desk-lamp sheen passing over the sheet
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
                    spotlightMode = spotlightMode,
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
                    isLandscape = isLandscape,
                    showDayLeftSettings = showDayLeftSettings,
                    onToggleDayLeftSettings = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDayLeftSettings = !showDayLeftSettings
                    },
                    onUpdateAppearance = onUpdateAppearance,
                    onChangeSpotlightMode = { next ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spotlightMode = next
                    },
                    onSaveNote = { text ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddNote(text, selectedDayKey)
                        spotlightMode = SpotlightMode.NONE
                    },
                    onSaveReminder = { title, hour, minute ->
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddReminder(title, selectedDayKey, hour, minute)
                        spotlightMode = SpotlightMode.NONE
                    },
                    onToggleReminder = onToggleReminder,
                    onDeleteReminder = onDeleteReminder,
                    onDeleteNote = onDeleteNote,
                    onPrevMonth = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spotlightMode = SpotlightMode.NONE
                        if (displayMonth0 == 0) {
                            displayMonth0 = 11
                            displayYear -= 1
                        } else displayMonth0 -= 1
                    },
                    onNextMonth = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spotlightMode = SpotlightMode.NONE
                        if (displayMonth0 == 11) {
                            displayMonth0 = 0
                            displayYear += 1
                        } else displayMonth0 += 1
                    },
                    onJumpToday = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spotlightMode = SpotlightMode.NONE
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
                        selectedYear = y
                        selectedMonth0 = m0
                        selectedDayOfMonth = d
                        selectedDayOfWeek = dow
                        selectedDayKey = key
                        showDayLeftSettings = false
                        // D10 · Top Spotlight Bar opens immediately on any day tap
                        spotlightMode = SpotlightMode.ACTIONS
                    },
                    onReturnToSheet = {
                        if (appearance.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spotlightMode = SpotlightMode.NONE
                        showMonthView = false
                    }
                )
            }
        }

        // Clean matte falling-pages burst (NO punch holes, NO colored header bar)
        if (isBursting) {
            val burstCardW = containerW * 0.56f
            val burstCardH = containerH * 0.48f
            val dayBase = todayDate.dayOfMonth
            val paperBase = lerp(solidSheetBg, Color.White, if (isLightCard) 0.20f else 0.06f)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                for (i in 0 until FlaplyNative.FALLING_PAGE_COUNT) {
                    val sheetNum = ((dayBase + i) % 28) + 1
                    val shade = if (i % 2 == 0) paperBase else lerp(paperBase, accent, 0.05f)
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
                            .clip(RoundedCornerShape(16.dp))
                            .background(shade)
                            .border(0.75.dp, sheetText.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sheetNum.toString().padStart(2, '0'),
                            color = sheetText.copy(alpha = 0.68f),
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 62.sp,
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
    }
}

/**
 * E · Monolith Editorial — clean full-screen edge-to-edge day view.
 * No coil rings, no staples, no top binding bar, no stacked bottom edge, no Hold button.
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
    onReplayTear: () -> Unit
) {
    val dayStr = date.dayOfMonth.toString().padStart(2, '0')
    val dayFontSp = if (isLandscape) {
        (sheetHeight.value * 0.36f).coerceIn(66f, 126f).sp
    } else {
        minOf(sheetWidth.value * 0.44f, sheetHeight.value * 0.28f).coerceIn(92f, 178f).sp
    }
    val ghostFontSp = if (isLandscape) {
        (sheetHeight.value * 0.90f).coerceIn(190f, 340f).sp
    } else {
        minOf(sheetWidth.value * 0.92f, sheetHeight.value * 0.48f).coerceIn(220f, 390f).sp
    }
    val hairlineColor = textColor.copy(alpha = if (isLightCard) 0.14f else 0.11f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(solidBg)
            .background(bgColor)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        textColor.copy(alpha = if (isLightCard) 0.03f else 0.045f),
                        Color.Transparent
                    ),
                    radius = 900f
                )
            )
    ) {
        // Giant cropped ghost numeral watermark behind editorial layout
        Text(
            text = dayStr,
            color = textColor.copy(alpha = if (isLightCard) 0.048f else 0.055f),
            fontFamily = fontFamily,
            fontWeight = FontWeight.Black,
            fontSize = ghostFontSp,
            lineHeight = ghostFontSp * 0.86f,
            letterSpacing = (-12).sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = if (isLandscape) 40.dp else 56.dp, y = if (isLandscape) 10.dp else (-18).dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (isLandscape) 26.dp else 22.dp, vertical = if (isLandscape) 12.dp else 18.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Minimal editorial top header
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${date.monthName} ${date.year} · W${date.weekOfYear.toString().padStart(2, '0')}",
                            color = accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "${date.daysRemainingInYear} DAYS LEFT IN YEAR",
                            color = mutedTextColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.2.sp,
                            maxLines = 1
                        )
                    }

                    if (showInteractiveChrome) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (showDayLeftSettings) accentColor else textColor.copy(alpha = 0.06f))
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
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(textColor.copy(alpha = 0.06f))
                                    .clickable(onClick = onReplayTear),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Replay tear off",
                                    tint = mutedTextColor,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(hairlineColor)
                )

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

            // Center Monolith Editorial Hero
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (isLandscape) 4.dp else 12.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 8.dp)
            ) {
                Text(
                    text = date.weekdayName,
                    color = mutedTextColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isLandscape) 11.sp else 12.sp,
                    letterSpacing = 3.2.sp,
                    maxLines = 1
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = dayStr,
                        color = textColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = dayFontSp,
                        lineHeight = dayFontSp * 0.90f,
                        letterSpacing = (-4).sp,
                        maxLines = 1
                    )

                    if (showInteractiveChrome && last7FocusMinutes.size == 7) {
                        val maxMins = (last7FocusMinutes.maxOrNull() ?: 0).coerceAtLeast(30)
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = if (isLandscape) 8.dp else 14.dp)
                        ) {
                            if (streakDays > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = "Daily streak",
                                        tint = accentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${streakDays}D STREAK",
                                        color = accentColor,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.height(34.dp)
                            ) {
                                last7FocusMinutes.forEachIndexed { idx, mins ->
                                    val opened = last7OpenFlags.getOrNull(idx) == true
                                    val barFrac = when {
                                        mins > 0 -> (mins.toFloat() / maxMins.toFloat()).coerceIn(0.22f, 1f)
                                        opened -> 0.18f
                                        else -> 0.10f
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(5.dp)
                                            .fillMaxHeight(barFrac)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                when {
                                                    mins > 0 -> accentColor.copy(alpha = if (idx == 6) 1f else 0.65f)
                                                    opened -> textColor.copy(alpha = 0.36f)
                                                    else -> textColor.copy(alpha = 0.12f)
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }

                // Hairline telemetry bar below numeral
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(hairlineColor)
                )

                if (focusSessions > 0 || alarmCount > 0 || upcomingReminderCount > 0 || todayNotes.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (focusSessions > 0) {
                            MiniStatusDot(accentColor, "${focusMinutes}m focus", textColor)
                        }
                        if (todayNotes.isNotEmpty()) {
                            MiniStatusDot(NoteAmber, if (todayNotes.size == 1) "1 note" else "${todayNotes.size} notes", textColor)
                        }
                        if (upcomingReminderCount > 0) {
                            MiniStatusDot(accentColor.copy(alpha = 0.72f), "$upcomingReminderCount planned", textColor)
                        }
                        if (alarmCount > 0) {
                            MiniStatusDot(textColor.copy(alpha = 0.45f), if (alarmCount == 1) "1 alarm" else "$alarmCount alarms", textColor)
                        }
                    }
                }
            }

            // Bottom Day Left + today's notes/reminders + quiet hint + single Remind me button
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp)
            ) {
                if (showInteractiveChrome && (todayNotes.isNotEmpty() || todayReminders.isNotEmpty())) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        todayNotes.take(2).forEach { note ->
                            NoteRowCompact(
                                note = note,
                                textColor = textColor,
                                mutedText = mutedTextColor,
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DayLeftHelper.formatSheetLabel(dayLeftSnap),
                                color = accentColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                                maxLines = 1
                            )
                            Text(
                                text = DayLeftHelper.formatRange(appearance),
                                color = mutedTextColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(textColor.copy(alpha = 0.12f))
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

                if (showInteractiveChrome) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Quiet editorial text hint (old "Hold for month" button intentionally removed)
                        Text(
                            text = "Hold anywhere for month",
                            color = mutedTextColor.copy(alpha = 0.72f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )

                        FlaplyGhostButton(
                            onClick = onAddReminderClick,
                            accentColor = accentColor,
                            isPrimary = true,
                            textColor = accentColor,
                            cornerRadius = 50.dp,
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                    fontSize = 11.5.sp,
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
private fun MiniStatusDot(dotColor: Color, label: String, textColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        Text(
            text = label,
            color = textColor.copy(alpha = 0.78f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NoteAmber.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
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
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete note",
            tint = mutedText,
            modifier = Modifier
                .size(17.dp)
                .clickable(onClick = onDelete)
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
            .clip(RoundedCornerShape(10.dp))
            .background(textColor.copy(alpha = 0.055f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (reminder.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
            contentDescription = "Toggle reminder",
            tint = if (reminder.enabled) accentColor else mutedText,
            modifier = Modifier
                .size(17.dp)
                .clickable(onClick = onToggle)
        )
        Text(
            text = reminder.title,
            color = if (reminder.enabled) textColor else mutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = timeStr,
            color = if (reminder.enabled) accentColor else mutedText,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete reminder",
            tint = mutedText,
            modifier = Modifier
                .size(17.dp)
                .clickable(onClick = onDelete)
        )
    }
}

/**
 * H1 · Heatmap × Watermark (borderless, zero horizontal rulers)
 * with D10 · Top Spotlight Bar for tap-a-day Note & Remind above the keyboard.
 */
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
    spotlightMode: SpotlightMode,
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
    isLandscape: Boolean,
    showDayLeftSettings: Boolean,
    onToggleDayLeftSettings: () -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onChangeSpotlightMode: (SpotlightMode) -> Unit,
    onSaveNote: (String) -> Unit,
    onSaveReminder: (title: String, hour: Int, minute: Int) -> Unit,
    onToggleReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectDay: (year: Int, month0: Int, day: Int, dayOfWeek: Int) -> Unit,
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
    val isCurrentMonth = displayYear == todayDate.year && displayMonth0 == todayDate.monthZeroBased
    val weekHeaders = remember { listOf("S", "M", "T", "W", "T", "F", "S") }
    val onAccent = contrastContentColor(accentColor)

    val selectedFocus = focusHistory[selectedDayKey]
    val selectedIsToday = selectedDayKey == todayDate.dayKey
    val selectedAlarmCount = remember(alarms, selectedDayOfWeek, selectedIsToday) {
        countAlarmsForWeekday(alarms, selectedDayOfWeek, selectedIsToday)
    }
    val selectedReminders = remindersByDate[selectedDayKey].orEmpty()
    val selectedNotes = notesByDate[selectedDayKey].orEmpty()
    val selectedShortBadge = remember(selectedMonth0, selectedDayOfMonth) {
        "${symbols.shortMonths[selectedMonth0].uppercase(Locale.getDefault())} ${selectedDayOfMonth.toString().padStart(2, '0')}"
    }
    val selectedSummaryDate = remember(selectedYear, selectedMonth0, selectedDayOfMonth, selectedDayOfWeek) {
        "${symbols.shortWeekdays[selectedDayOfWeek]}, ${symbols.shortMonths[selectedMonth0]} $selectedDayOfMonth"
    }

    var inlineText by remember(selectedDayKey, spotlightMode) { mutableStateOf("") }
    var inlineHour by remember(selectedDayKey, spotlightMode) { mutableIntStateOf(9) }
    var inlineMinute by remember(selectedDayKey, spotlightMode) { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(spotlightMode) {
        if (spotlightMode == SpotlightMode.NOTE || spotlightMode == SpotlightMode.REMIND) {
            delay(80L)
            runCatching { focusRequester.requestFocus() }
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
            color = textColor.copy(alpha = 0.045f),
            fontFamily = fontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (isLandscape) 240.sp else 300.sp,
            lineHeight = if (isLandscape) 210.sp else 260.sp,
            letterSpacing = (-16).sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 34.dp, y = if (isLandscape) (-16).dp else 24.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (isLandscape) 20.dp else 16.dp, vertical = if (isLandscape) 8.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Morphing top header: Normal H1 header ↔ D10 Top Spotlight Action/Input Bar
            AnimatedContent(
                targetState = spotlightMode,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.98f)) togetherWith
                        fadeOut(tween(120))
                },
                label = "spotlightHeader"
            ) { mode ->
                when (mode) {
                    SpotlightMode.NONE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$displayYear · Q$quarter",
                                    color = accentColor,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                    maxLines = 1
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = monthName,
                                        color = textColor,
                                        fontFamily = fontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = if (isLandscape) 20.sp else 24.sp,
                                        letterSpacing = (-0.5).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Previous month",
                                        tint = mutedTextColor,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onPrevMonth)
                                            .padding(4.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Next month",
                                        tint = mutedTextColor,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onNextMonth)
                                            .padding(4.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (streakDays > 0) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(accentColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Streak", tint = accentColor, modifier = Modifier.size(12.dp))
                                        Text("${streakDays}d", color = accentColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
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
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Today", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 30.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(textColor.copy(alpha = 0.07f))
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
                    }

                    SpotlightMode.ACTIONS -> {
                        // D10 · Top Spotlight Action Bar: JAN 08 · Note · Remind · ✕
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bottomGlowGhost(
                                    accentColor = accentColor,
                                    isActive = true,
                                    cornerRadius = 16.dp,
                                    surfaceColor = lerp(solidBg, Color.Black, 0.25f),
                                    surfaceAlpha = 0.92f,
                                    borderAlpha = 0.20f,
                                    glowStrength = 0.7f
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = selectedShortBadge,
                                color = accentColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(end = 2.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(NoteAmber.copy(alpha = 0.16f))
                                    .clickable { onChangeSpotlightMode(SpotlightMode.NOTE) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = "Add note", tint = NoteAmber, modifier = Modifier.size(16.dp))
                                Text("Note", color = NoteAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accentColor.copy(alpha = 0.18f))
                                    .clickable { onChangeSpotlightMode(SpotlightMode.REMIND) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsNone, contentDescription = "Set reminder", tint = accentColor, modifier = Modifier.size(15.dp))
                                Text("Remind", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(textColor.copy(alpha = 0.08f))
                                    .clickable { onChangeSpotlightMode(SpotlightMode.NONE) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss bar", tint = textColor, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    SpotlightMode.NOTE -> {
                        // D10 inline Note input (stays above the keyboard!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bottomGlowGhost(
                                    accentColor = NoteAmber,
                                    isActive = true,
                                    cornerRadius = 16.dp,
                                    surfaceColor = lerp(solidBg, Color.Black, 0.28f),
                                    surfaceAlpha = 0.96f,
                                    borderAlpha = 0.22f,
                                    glowStrength = 0.65f
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = selectedShortBadge,
                                color = NoteAmber,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (inlineText.isEmpty()) {
                                    Text(
                                        text = "Quick note…",
                                        color = mutedTextColor,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = inlineText,
                                    onValueChange = { inlineText = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                    cursorBrush = SolidColor(NoteAmber),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        if (inlineText.trim().isNotEmpty()) onSaveNote(inlineText.trim())
                                    }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 32.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (inlineText.trim().isNotEmpty()) NoteAmber else textColor.copy(alpha = 0.08f))
                                    .clickable(enabled = inlineText.trim().isNotEmpty()) { onSaveNote(inlineText.trim()) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Save",
                                    color = if (inlineText.trim().isNotEmpty()) Color(0xFF12100C) else mutedTextColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(textColor.copy(alpha = 0.08f))
                                    .clickable { onChangeSpotlightMode(SpotlightMode.ACTIONS) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Back", tint = textColor, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    SpotlightMode.REMIND -> {
                        // D10 inline Reminder input + quick time chips (above the keyboard!)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bottomGlowGhost(
                                    accentColor = accentColor,
                                    isActive = true,
                                    cornerRadius = 16.dp,
                                    surfaceColor = lerp(solidBg, Color.Black, 0.28f),
                                    surfaceAlpha = 0.96f,
                                    borderAlpha = 0.22f,
                                    glowStrength = 0.7f
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = selectedShortBadge,
                                    color = accentColor,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (inlineText.isEmpty()) {
                                        Text("Remind me to…", color = mutedTextColor, fontSize = 13.sp, maxLines = 1)
                                    }
                                    BasicTextField(
                                        value = inlineText,
                                        onValueChange = { inlineText = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                        cursorBrush = SolidColor(accentColor),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = {
                                            if (inlineText.trim().isNotEmpty()) onSaveReminder(inlineText.trim(), inlineHour, inlineMinute)
                                        }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(focusRequester)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 32.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (inlineText.trim().isNotEmpty()) accentColor else textColor.copy(alpha = 0.08f))
                                        .clickable(enabled = inlineText.trim().isNotEmpty()) {
                                            onSaveReminder(inlineText.trim(), inlineHour, inlineMinute)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Save",
                                        color = if (inlineText.trim().isNotEmpty()) onAccent else mutedTextColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(textColor.copy(alpha = 0.08f))
                                        .clickable { onChangeSpotlightMode(SpotlightMode.ACTIONS) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Back", tint = textColor, modifier = Modifier.size(15.dp))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(9, 12, 15, 18, 20).forEach { h ->
                                    val sel = inlineHour == h && inlineMinute == 0
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (sel) accentColor.copy(alpha = 0.24f) else textColor.copy(alpha = 0.06f))
                                            .clickable {
                                                inlineHour = h
                                                inlineMinute = 0
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${h.toString().padStart(2, '0')}:00",
                                            color = if (sel) accentColor else mutedTextColor,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showDayLeftSettings && spotlightMode == SpotlightMode.NONE,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp)
            ) {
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

            // H1 borderless heatmap grid — zero ruler lines, dims non-selected dates during D10 spotlight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (row in 0 until 6) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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

                            val dimFactor by animateFloatAsState(
                                targetValue = if (spotlightMode != SpotlightMode.NONE && !isSelected) 0.30f else 1f,
                                animationSpec = tween(180),
                                label = "dayDim"
                            )

                            val cellFg = when {
                                isToday -> onAccent
                                inMonth -> textColor
                                else -> textColor.copy(alpha = 0.24f)
                            }
                            val cellBg = when {
                                isToday -> accentColor
                                heatAlpha > 0f -> accentColor.copy(alpha = heatAlpha)
                                isSelected -> textColor.copy(alpha = 0.10f)
                                inMonth -> textColor.copy(alpha = 0.03f)
                                else -> Color.Transparent
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer { alpha = dimFactor }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cellBg)
                                    .then(
                                        if (isSelected && !isToday) {
                                            Modifier.border(1.2.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                        } else Modifier
                                    )
                                    .clickable { onSelectDay(cellY, cellM0, day, dayOfWeek) },
                                contentAlignment = Alignment.Center
                            ) {
                                // Amber dot (top-right) marks per-day Note(s)
                                if (hasNote) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isToday) onAccent else NoteAmber)
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = day.toString(),
                                        color = cellFg,
                                        fontFamily = fontFamily,
                                        fontWeight = if (isToday || isSelected || focusMins >= 60) FontWeight.ExtraBold else FontWeight.Medium,
                                        fontSize = if (isLandscape) 12.sp else 14.sp,
                                        maxLines = 1
                                    )
                                    if (hasReminder || hasAlarm) {
                                        Spacer(Modifier.height(3.dp))
                                        if (hasReminder) {
                                            // Slim accent bar marks Reminder(s)
                                            Box(
                                                Modifier
                                                    .width(14.dp)
                                                    .height(2.5.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(if (isToday) onAccent else accentColor)
                                            )
                                        } else {
                                            Box(
                                                Modifier
                                                    .size(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isToday) onAccent.copy(alpha = 0.72f) else textColor.copy(alpha = 0.40f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clean borderless selected-day footer
            val summaryParts = buildList {
                if (selectedFocus != null && (selectedFocus.completedSessions > 0 || selectedFocus.focusMinutes > 0)) {
                    add("${selectedFocus.completedSessions} sess · ${selectedFocus.focusMinutes}m")
                }
                if (selectedNotes.isNotEmpty()) {
                    add(if (selectedNotes.size == 1) "1 note" else "${selectedNotes.size} notes")
                }
                if (selectedReminders.isNotEmpty()) {
                    add(if (selectedReminders.size == 1) "1 reminder" else "${selectedReminders.size} reminders")
                }
                if (selectedAlarmCount > 0) {
                    add(if (selectedAlarmCount == 1) "1 alarm" else "$selectedAlarmCount alarms")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(textColor.copy(alpha = 0.045f))
                    .padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 9.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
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
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = if (summaryParts.isEmpty()) "Tap day to note or remind"
                            else summaryParts.joinToString(" · "),
                            color = if (summaryParts.isEmpty()) mutedTextColor else accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = 0.16f))
                            .clickable { onChangeSpotlightMode(SpotlightMode.ACTIONS) }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add note or reminder", tint = accentColor, modifier = Modifier.size(14.dp))
                        Text("Add", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                selectedNotes.take(2).forEach { note ->
                    NoteRowCompact(
                        note = note,
                        textColor = textColor,
                        mutedText = mutedTextColor,
                        onDelete = { onDeleteNote(note.id) }
                    )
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
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        val sel = minute == m
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) accentColor else textColor.copy(alpha = 0.07f))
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
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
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
