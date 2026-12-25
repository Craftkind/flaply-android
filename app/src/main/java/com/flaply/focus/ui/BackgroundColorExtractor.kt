package com.flaply.focus.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.flaply.focus.nativecore.FlaplyNative
import java.nio.ByteBuffer
import kotlin.math.abs

data class ExtractedWallpaperPalette(
    val primaryBgHex: Long,
    val secondaryBgHex: Long,
    val cardColorHex: Long,
    val digitColorHex: Long,
    val accentColorHex: Long
)

object BackgroundColorExtractor {

    fun extractPalette(bitmap: Bitmap): ExtractedWallpaperPalette {
        val scaled = Bitmap.createScaledBitmap(bitmap, 48, 48, true)

        if (FlaplyNative.isLoaded && scaled.config == Bitmap.Config.ARGB_8888) {
            val rgba = ByteArray(48 * 48 * 4)
            scaled.copyPixelsToBuffer(ByteBuffer.wrap(rgba))
            val out = IntArray(5)
            if (FlaplyNative.extractPalette(rgba, out)) {
                if (scaled !== bitmap) scaled.recycle()
                return ExtractedWallpaperPalette(
                    primaryBgHex = out[0].toUnsignedArgbLong(),
                    secondaryBgHex = out[1].toUnsignedArgbLong(),
                    cardColorHex = out[2].toUnsignedArgbLong(),
                    digitColorHex = out[3].toUnsignedArgbLong(),
                    accentColorHex = out[4].toUnsignedArgbLong()
                )
            }
        }

        val pixels = IntArray(48 * 48)
        scaled.getPixels(pixels, 0, 48, 0, 0, 48, 48)
        if (scaled !== bitmap) scaled.recycle()

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0L

        // Bucket hues into 24 bins (15 degrees each) to find the dominant vibrant accent
        val hueScores = FloatArray(24)
        val hueR = FloatArray(24)
        val hueG = FloatArray(24)
        val hueB = FloatArray(24)
        val hueCounts = IntArray(24)
        val hsv = FloatArray(3)

        for (px in pixels) {
            val a = AndroidColor.alpha(px)
            if (a < 128) continue
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            sumR += r
            sumG += g
            sumB += b
            count++

            AndroidColor.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val valBright = hsv[2]
            if (sat > 0.18f && valBright > 0.20f) {
                val bin = ((hsv[0] / 15f).toInt()).coerceIn(0, 23)
                val weight = sat * sat * (0.4f + valBright)
                hueScores[bin] += weight
                hueR[bin] += r * weight
                hueG[bin] += g * weight
                hueB[bin] += b * weight
                hueCounts[bin]++
            }
        }

        val avgR = if (count > 0) (sumR / count).toInt() else 18
        val avgG = if (count > 0) (sumG / count).toInt() else 18
        val avgB = if (count > 0) (sumB / count).toInt() else 22

        var bestBin = -1
        var bestScore = 0f
        for (i in 0 until 24) {
            if (hueScores[i] > bestScore && hueCounts[i] > 2) {
                bestScore = hueScores[i]
                bestBin = i
            }
        }

        val accentInt = if (bestBin >= 0 && hueScores[bestBin] > 0f) {
            val rawR = (hueR[bestBin] / hueScores[bestBin]).toInt().coerceIn(0, 255)
            val rawG = (hueG[bestBin] / hueScores[bestBin]).toInt().coerceIn(0, 255)
            val rawB = (hueB[bestBin] / hueScores[bestBin]).toInt().coerceIn(0, 255)
            val accentHsv = FloatArray(3)
            AndroidColor.RGBToHSV(rawR, rawG, rawB, accentHsv)
            // Ensure crisp, legible vibrant accent on dark flip cards
            accentHsv[1] = accentHsv[1].coerceIn(0.48f, 0.90f)
            accentHsv[2] = accentHsv[2].coerceIn(0.76f, 0.98f)
            AndroidColor.HSVToColor(accentHsv)
        } else {
            // Monochrome wallpaper fallback: crisp warm silver-coral or ice tint
            val avgHsv = FloatArray(3)
            AndroidColor.RGBToHSV(avgR, avgG, avgB, avgHsv)
            if (avgHsv[1] < 0.08f) {
                0xFFE4E7F0.toInt()
            } else {
                avgHsv[1] = 0.55f
                avgHsv[2] = 0.92f
                AndroidColor.HSVToColor(avgHsv)
            }
        }

        // Derive subtly tinted dark card color from average scene hue so UI harmonizes
        val bgHsv = FloatArray(3)
        AndroidColor.RGBToHSV(avgR, avgG, avgB, bgHsv)
        val primaryHsv = floatArrayOf(bgHsv[0], (bgHsv[1] * 0.65f).coerceAtMost(0.45f), 0.07f)
        val secondaryHsv = floatArrayOf(bgHsv[0], (bgHsv[1] * 0.75f).coerceAtMost(0.55f), 0.14f)
        val cardHsv = floatArrayOf(bgHsv[0], (bgHsv[1] * 0.55f).coerceAtMost(0.38f), 0.11f)

        val primaryInt = AndroidColor.HSVToColor(primaryHsv)
        val secondaryInt = AndroidColor.HSVToColor(secondaryHsv)
        val cardInt = AndroidColor.HSVToColor(cardHsv)

        // Ensure accent differs enough from digit color
        val digitInt = if (abs(AndroidColor.luminance(cardInt) - 0.95f) > 0.4f) {
            0xFFF5F5F7.toInt()
        } else {
            0xFF18181B.toInt()
        }

        return ExtractedWallpaperPalette(
            primaryBgHex = primaryInt.toUnsignedArgbLong(),
            secondaryBgHex = secondaryInt.toUnsignedArgbLong(),
            cardColorHex = cardInt.toUnsignedArgbLong(),
            digitColorHex = digitInt.toUnsignedArgbLong(),
            accentColorHex = accentInt.toUnsignedArgbLong()
        )
    }

    private fun Int.toUnsignedArgbLong(): Long = this.toLong() and 0xFFFFFFFFL
}
