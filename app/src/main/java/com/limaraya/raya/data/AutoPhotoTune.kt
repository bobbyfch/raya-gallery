package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.log2

/** Conservative starting point, calculated from a small local thumbnail. */
internal fun autoPhotoTune(pixels: IntArray, current: EditAdjustments): EditAdjustments {
    val levels = IntArray(256)
    var count = 0
    var neutral = 0
    var colorBias = 0
    for (pixel in pixels) {
        if (pixel ushr 24 < 224) continue
        val r = pixel ushr 16 and 255
        val g = pixel ushr 8 and 255
        val b = pixel and 255
        val y = (54 * r + 183 * g + 19 * b) ushr 8
        levels[y]++
        count++
        if (y in 48..210 && maxOf(r, g, b) - minOf(r, g, b) <= 28) {
            neutral++
            colorBias += r - b
        }
    }
    if (count < 24) return current

    fun percentile(fraction: Float): Int {
        val target = (fraction * (count - 1)).toInt()
        var seen = 0
        for (y in levels.indices) {
            seen += levels[y]
            if (seen > target) return y
        }
        return 255
    }

    val low = percentile(.05f)
    val mid = percentile(.5f)
    val high = percentile(.95f)
    val range = high - low
    if (range < 8) return current // no dependable scene information
    val exposure = if (mid in 105..150) 0f else
        (log2(124f / mid.coerceAtLeast(32)) * .48f).coerceIn(-.30f, if (high >= 243) .08f else .32f)
    val contrast = if (range < 130 && low >= 20 && high <= 235)
        ((130 - range) / 800f).coerceAtMost(.13f) else 0f
    val warmth = if (neutral >= maxOf(16, count / 6)) {
        val bias = colorBias.toFloat() / neutral
        if (abs(bias) < 4f) 0f else (-bias / 100f).coerceIn(-.12f, .12f)
    } else 0f
    return current.copy(
        exposure = if (current.exposure == 0f) exposure else current.exposure,
        contrast = if (current.contrast == 0f) contrast else current.contrast,
        warmth = if (current.warmth == 0f) warmth else current.warmth,
    )
}
