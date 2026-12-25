package com.flaply.focus.nativecore

import java.util.Calendar

/**
 * Thin Kotlin bridge to the Rust `flaply-core` native library (`libflaply_core.so`).
 *
 * All functions gracefully fall back when the native library is unavailable (for example,
 * inside pure JVM unit tests or on unsupported ABIs).
 */
object FlaplyNative {

    val isLoaded: Boolean = runCatching {
        System.loadLibrary("flaply_core")
        true
    }.getOrDefault(false)

    @JvmStatic
    private external fun nativeSplitCountdown(totalSeconds: Long): Long

    @JvmStatic
    private external fun nativeSplitStopwatch(elapsedMillis: Long): Long

    @JvmStatic
    private external fun nativeNextAlarmTriggerMs(
        hour: Int,
        minute: Int,
        repeatDayMask: Int,
        nowUtcMs: Long,
        tzOffsetMinutes: Int
    ): Long

    @JvmStatic
    private external fun nativeExtractPalette(rgba: ByteArray, outArgb: IntArray): Boolean

    @JvmStatic
    private external fun nativeSynthCreate(sampleRate: Int): Long

    @JvmStatic
    private external fun nativeSynthDestroy(handle: Long)

    @JvmStatic
    private external fun nativeSynthFill(
        handle: Long,
        soundType: Int,
        volume: Float,
        outPcm: ShortArray
    )

    @JvmStatic
    private external fun nativeBuildFlipClick(sampleRate: Int, outPcm: ShortArray): Int

    @JvmStatic
    private external fun nativeCalculateStreakDays(activeDays: LongArray, todayDayIndex: Long): Int

    fun splitCountdown(totalSeconds: Long): Triple<String, String, String>? {
        if (!isLoaded) return null
        return unpackSplitDigits(nativeSplitCountdown(totalSeconds))
    }

    fun splitStopwatch(elapsedMillis: Long): Triple<String, String, String>? {
        if (!isLoaded) return null
        return unpackSplitDigits(nativeSplitStopwatch(elapsedMillis))
    }

    fun nextAlarmTriggerMs(
        hour: Int,
        minute: Int,
        repeatDays: Set<Int>,
        nowUtcMs: Long,
        tzOffsetMinutes: Int
    ): Long? {
        if (!isLoaded) return null
        val mask = repeatDaysToMask(repeatDays)
        return nativeNextAlarmTriggerMs(hour, minute, mask, nowUtcMs, tzOffsetMinutes)
    }

    fun extractPalette(rgba: ByteArray, outArgb: IntArray): Boolean {
        if (!isLoaded || outArgb.size < 5) return false
        return nativeExtractPalette(rgba, outArgb)
    }

    fun synthCreate(sampleRate: Int): Long = if (isLoaded) nativeSynthCreate(sampleRate) else 0L

    fun synthDestroy(handle: Long) {
        if (isLoaded && handle != 0L) nativeSynthDestroy(handle)
    }

    fun synthFill(handle: Long, soundType: Int, volume: Float, outPcm: ShortArray) {
        if (isLoaded && handle != 0L) nativeSynthFill(handle, soundType, volume, outPcm)
    }

    fun buildFlipClick(sampleRate: Int, outPcm: ShortArray): Int =
        if (isLoaded) nativeBuildFlipClick(sampleRate, outPcm) else 0

    fun calculateStreakDays(activeDays: LongArray, todayDayIndex: Long): Int? =
        if (isLoaded) nativeCalculateStreakDays(activeDays, todayDayIndex) else null

    private fun repeatDaysToMask(days: Set<Int>): Int {
        var mask = 0
        for (d in days) {
            // Calendar.SUNDAY == 1 .. Calendar.SATURDAY == 7 -> bit 0..6
            val bit = d - Calendar.SUNDAY
            if (bit in 0..6) mask = mask or (1 shl bit)
        }
        return mask
    }

    private fun unpackSplitDigits(packed: Long): Triple<String, String, String> {
        val b0 = (packed and 0xFFL).toInt().toChar()
        val b1 = ((packed ushr 8) and 0xFFL).toInt().toChar()
        val b2 = ((packed ushr 16) and 0xFFL).toInt().toChar()
        val b3 = ((packed ushr 24) and 0xFFL).toInt().toChar()
        val extraLen = ((packed ushr 32) and 0xFFL).toInt().coerceIn(0, 3)

        val left = charArrayOf(b0, b1).concatToString()
        val right = charArrayOf(b2, b3).concatToString()
        val extra = if (extraLen == 0) {
            ""
        } else {
            CharArray(extraLen) { i ->
                ((packed ushr (40 + i * 8)) and 0xFFL).toInt().toChar()
            }.concatToString()
        }
        return Triple(left, right, extra)
    }
}
