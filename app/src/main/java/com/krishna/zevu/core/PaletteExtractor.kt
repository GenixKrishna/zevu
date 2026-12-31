package com.krishna.zevu.core

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Ultra-lightweight dominant color extractor for album artwork ambient glow & accents.
 * Downsamples to 20×20 pixels and scores saturated mid-bright tones (zero external libs).
 */
object PaletteExtractor {

    fun extractAccentHex(bitmap: Bitmap?, fallbackHex: Long = 0xFFA78BFA): Long {
        if (bitmap == null || bitmap.isRecycled) return fallbackHex
        return runCatching {
            val sample = Bitmap.createScaledBitmap(bitmap, 20, 20, false)
            val hsv = FloatArray(3)
            var bestColor = fallbackHex.toInt()
            var bestScore = -1f
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0

            for (y in 0 until 20) {
                for (x in 0 until 20) {
                    val c = sample.getPixel(x, y)
                    if (Color.alpha(c) < 128) continue
                    val r = Color.red(c)
                    val g = Color.green(c)
                    val b = Color.blue(c)
                    rSum += r; gSum += g; bSum += b; count++
                    Color.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (value < 0.22f || value > 0.96f) continue
                    val score = sat * 1.4f + (1f - kotlin.math.abs(value - 0.65f))
                    if (score > bestScore && sat > 0.20f) {
                        bestScore = score
                        bestColor = c
                    }
                }
            }
            if (sample !== bitmap) sample.recycle()
            if (bestScore < 0f && count > 0) {
                bestColor = Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
            }
            // Gently lift luminance so accents remain crisp and legible on AMOLED #050608
            Color.colorToHSV(bestColor, hsv)
            if (hsv[2] < 0.68f) hsv[2] = 0.72f
            if (hsv[1] > 0.85f) hsv[1] = 0.80f
            val finalInt = Color.HSVToColor(255, hsv)
            finalInt.toLong() and 0xFFFFFFFFL
        }.getOrDefault(fallbackHex)
    }
}
