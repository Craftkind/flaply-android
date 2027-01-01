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

    @JvmStatic
    private external fun nativeLiquidCreate(): Long

    @JvmStatic
    private external fun nativeLiquidDestroy(handle: Long)

    @JvmStatic
    private external fun nativeLiquidStepAndSample(
        handle: Long,
        dt: Float,
        targetTiltDeg: Float,
        isRunning: Boolean,
        width: Float,
        height: Float,
        density: Float,
        fill: Float,
        outBuf: FloatArray
    ): Boolean

    @JvmStatic
    private external fun nativeSandCreate(): Long

    @JvmStatic
    private external fun nativeSandDestroy(handle: Long)

    @JvmStatic
    private external fun nativeSandStepAndSample(
        handle: Long,
        dt: Float,
        targetTiltDeg: Float,
        isRunning: Boolean,
        width: Float,
        height: Float,
        density: Float,
        fill: Float,
        outBuf: FloatArray
    ): Boolean

    const val LIQUID_HEADER_LEN = 8
    const val LIQUID_WAVE_SAMPLES = 45
    const val LIQUID_DROP_COUNT = 8
    const val LIQUID_BUBBLE_COUNT = 18
    const val LIQUID_OUT_LEN = LIQUID_HEADER_LEN + LIQUID_WAVE_SAMPLES * 3 + LIQUID_DROP_COUNT * 3 + LIQUID_BUBBLE_COUNT * 3

    const val SAND_HEADER_LEN = 6
    const val SAND_WAVE_SAMPLES = 69
    const val SAND_GRAIN_COUNT = 54
    const val SAND_SPECK_COUNT = 260
    const val SAND_AVALANCHE_COUNT = 26
    const val SAND_OUT_LEN = SAND_HEADER_LEN + SAND_WAVE_SAMPLES * 3 + SAND_GRAIN_COUNT * 4 + SAND_SPECK_COUNT * 5 + SAND_AVALANCHE_COUNT * 4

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

    fun liquidCreate(): Long = if (isLoaded) nativeLiquidCreate() else 0L

    fun liquidDestroy(handle: Long) {
        if (isLoaded && handle != 0L) nativeLiquidDestroy(handle)
    }

    fun liquidStepAndSample(
        handle: Long,
        dt: Float,
        targetTiltDeg: Float,
        isRunning: Boolean,
        width: Float,
        height: Float,
        density: Float,
        fill: Float,
        outBuf: FloatArray
    ): Boolean = isLoaded && handle != 0L && nativeLiquidStepAndSample(
        handle, dt, targetTiltDeg, isRunning, width, height, density, fill, outBuf
    )

    fun sandCreate(): Long = if (isLoaded) nativeSandCreate() else 0L

    fun sandDestroy(handle: Long) {
        if (isLoaded && handle != 0L) nativeSandDestroy(handle)
    }

    fun sandStepAndSample(
        handle: Long,
        dt: Float,
        targetTiltDeg: Float,
        isRunning: Boolean,
        width: Float,
        height: Float,
        density: Float,
        fill: Float,
        outBuf: FloatArray
    ): Boolean = isLoaded && handle != 0L && nativeSandStepAndSample(
        handle, dt, targetTiltDeg, isRunning, width, height, density, fill, outBuf
    )

    const val FALLING_PAGE_COUNT = 18
    const val FALLING_PAGE_STRIDE = 7
    const val FALLING_PAGE_OUT_LEN = FALLING_PAGE_COUNT * FALLING_PAGE_STRIDE

    @JvmStatic
    private external fun nativeComputeDayLeft(
        nowSec: Long,
        startSec: Long,
        endSec: Long,
        outLongs: LongArray
    ): Boolean

    @JvmStatic
    private external fun nativeBuildMonthGrid(
        year: Int,
        month: Int,
        weekStartsMonday: Boolean,
        outCells: IntArray
    ): Boolean

    @JvmStatic
    private external fun nativeComputeSolarTimes(
        year: Int,
        month: Int,
        day: Int,
        latDeg: Float,
        lonDeg: Float,
        tzOffsetMinutes: Int
    ): Long

    @JvmStatic
    private external fun nativeSampleFallingPages(
        progress: Float,
        width: Float,
        height: Float,
        outBuf: FloatArray
    ): Boolean

    fun computeDayLeft(nowSec: Long, startSec: Long, endSec: Long, outLongs: LongArray): Boolean =
        isLoaded && outLongs.size >= 4 && nativeComputeDayLeft(nowSec, startSec, endSec, outLongs)

    fun buildMonthGrid(year: Int, month: Int, weekStartsMonday: Boolean, outCells: IntArray): Boolean =
        isLoaded && outCells.size >= 42 && nativeBuildMonthGrid(year, month, weekStartsMonday, outCells)

    fun computeSolarTimes(
        year: Int,
        month: Int,
        day: Int,
        latDeg: Float,
        lonDeg: Float,
        tzOffsetMinutes: Int
    ): Triple<Int, Int, Int>? {
        if (!isLoaded) return null
        val packed = nativeComputeSolarTimes(year, month, day, latDeg, lonDeg, tzOffsetMinutes)
        val sunrise = (packed and 0xFFFFL).toInt()
        val sunset = ((packed ushr 16) and 0xFFFFL).toInt()
        val status = ((packed ushr 32) and 0xFFL).toInt()
        return Triple(sunrise, sunset, status)
    }

    fun sampleFallingPages(progress: Float, width: Float, height: Float, outBuf: FloatArray): Boolean =
        isLoaded && outBuf.size >= FALLING_PAGE_OUT_LEN && nativeSampleFallingPages(progress, width, height, outBuf)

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
