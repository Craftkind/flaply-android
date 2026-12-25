package com.flaply.focus.model

import com.flaply.focus.nativecore.FlaplyNative
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FlipClockDisplay(
    val leftDigits: String,
    val rightDigits: String,
    val topLeftText: String,
    val topRightText: String,
    val bottomLeftText: String,
    val bottomRightText: String
)

object TimerFormatter {

    private class ClockFormatCache(val locale: Locale) {
        val hour24 = SimpleDateFormat("HH", locale)
        val hour12 = SimpleDateFormat("hh", locale)
        val minute = SimpleDateFormat("mm", locale)
        val date = SimpleDateFormat("MM/dd/yy", locale)
        val day = SimpleDateFormat("EEEE", locale)
        val amPm = SimpleDateFormat("a", locale)
        val second = SimpleDateFormat("ss", locale)
        val reusableDate = Date()
    }

    private val formatCache = object : ThreadLocal<ClockFormatCache>() {
        override fun initialValue(): ClockFormatCache = ClockFormatCache(Locale.getDefault())
    }

    private fun formattersFor(locale: Locale): ClockFormatCache {
        val current = formatCache.get()
        if (current != null && current.locale == locale) {
            return current
        }
        return ClockFormatCache(locale).also { formatCache.set(it) }
    }

    fun formatTwoDigits(value: Int): String =
        value.coerceIn(0, 99).toString().padStart(2, '0')

    fun splitCountdown(totalSeconds: Long): Triple<String, String, String> {
        FlaplyNative.splitCountdown(totalSeconds)?.let { return it }
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = (safe / 3600L).toInt()
        val minutes = ((safe % 3600L) / 60L).toInt()
        val seconds = (safe % 60L).toInt()
        return if (hours > 0) {
            Triple(formatTwoDigits(hours), formatTwoDigits(minutes), formatTwoDigits(seconds))
        } else {
            Triple(formatTwoDigits(minutes), formatTwoDigits(seconds), "")
        }
    }

    fun formatClockDisplay(
        epochMillis: Long,
        use24Hour: Boolean,
        showSeconds: Boolean,
        locale: Locale = Locale.getDefault()
    ): FlipClockDisplay {
        val fmt = formattersFor(locale)
        fmt.reusableDate.time = epochMillis
        val date = fmt.reusableDate

        val leftDigits = if (use24Hour) fmt.hour24.format(date) else fmt.hour12.format(date)
        val rightDigits = fmt.minute.format(date)
        val dateText = fmt.date.format(date)
        val dayText = fmt.day.format(date)
        val amPmText = if (use24Hour) "24H" else fmt.amPm.format(date).uppercase(locale)
        val secText = if (showSeconds) fmt.second.format(date) else ""

        return FlipClockDisplay(
            leftDigits = leftDigits,
            rightDigits = rightDigits,
            topLeftText = dateText,
            topRightText = dayText,
            bottomLeftText = amPmText,
            bottomRightText = secText
        )
    }

    fun formatDurationReadable(totalSeconds: Int): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return buildString {
            if (h > 0) append("${h}h ")
            if (m > 0) append("${m}m ")
            if (s > 0 || (h == 0 && m == 0)) append("${s}s")
        }.trim()
    }

    fun splitStopwatch(elapsedMillis: Long): Triple<String, String, String> {
        FlaplyNative.splitStopwatch(elapsedMillis)?.let { return it }
        val safe = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val hours = (totalSeconds / 3600L).toInt()
        val minutes = ((totalSeconds % 3600L) / 60L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        val centis = ((safe % 1000L) / 10L).toInt()
        return if (hours > 0) {
            Triple(formatTwoDigits(hours), formatTwoDigits(minutes), ":${formatTwoDigits(seconds)}")
        } else {
            Triple(formatTwoDigits(minutes), formatTwoDigits(seconds), ".${formatTwoDigits(centis)}")
        }
    }

    fun formatStopwatchCompact(elapsedMillis: Long): String {
        val safe = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val hours = (totalSeconds / 3600L).toInt()
        val minutes = ((totalSeconds % 3600L) / 60L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        val centis = ((safe % 1000L) / 10L).toInt()
        return if (hours > 0) {
            "${hours}:${formatTwoDigits(minutes)}:${formatTwoDigits(seconds)}"
        } else {
            "${formatTwoDigits(minutes)}:${formatTwoDigits(seconds)}.${formatTwoDigits(centis)}"
        }
    }
}

