package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.log2

/** Offline Auto Enhance. Only recommends values for untouched sliders. */
internal fun autoPhotoTune(pixels: IntArray, current: EditAdjustments): EditAdjustments {
    val levels = IntArray(256)
    var count = 0
    var neutral = 0
    var warmthBias = 0
    var greenBias = 0
    for (pixel in pixels) {
        if (pixel ushr 24 < 224) continue
        val r = pixel ushr 16 and 255
        val g = pixel ushr 8 and 255
        val b = pixel and 255
        val y = (54 * r + 183 * g + 19 * b) ushr 8
        levels[y]++
        count++
        if (y in 55..205 && maxOf(r, g, b) - minOf(r, g, b) <= 28) {
            neutral++
            warmthBias += r - b
            greenBias += 2 * g - r - b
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
    val mid = percentile(.50f)
    val high = percentile(.95f)
    val peak = percentile(.995f)
    val range = high - low
    if (range < 8) return current
    val lowKey = mid < 72 && low < 28 && (peak >= 195 || low < 13)
    val highKey = mid >= 185 && low >= 110
    val brightDetail = peak >= 242
    val exposure = when {
        mid in 105..153 || highKey || lowKey -> 0f
        else -> (log2(124f / mid.coerceAtLeast(32)) * .42f)
            .coerceIn(-.23f, if (brightDetail) .065f else .30f)
    }
    val contrast = if (!lowKey && !highKey && range < 126 && low >= 18 && high <= 231)
        ((126 - range) / 830f).coerceAtMost(.11f) else 0f
    val highlights = if (brightDetail && high >= 179 && !highKey)
        (-(peak - 239) / 100f).coerceAtLeast(-.15f) else 0f
    val shadows = if (low in 12..47 && mid in 60..150)
        ((48 - low) / 365f).coerceAtMost(if (lowKey) .046f else .09f) else 0f

    // Leave colored scenes and deliberately graded photos alone.
    val balanceColor = current.filterId == null && current.colorGrade == ColorGrade() &&
        !lowKey && neutral >= maxOf(16, count / 4)
    val warmCast = if (balanceColor) warmthBias.toFloat() / neutral else 0f
    val greenCast = if (balanceColor) greenBias.toFloat() / neutral else 0f
    val warmth = if (abs(warmCast) >= 5f) (-warmCast / 155f).coerceIn(-.09f, .09f) else 0f
    val tint = if (abs(greenCast) >= 8f) (greenCast / 220f).coerceIn(-.045f, .045f) else 0f

    return current.copy(
        exposure = if (current.exposure == 0f) exposure else current.exposure,
        contrast = if (current.contrast == 0f) contrast else current.contrast,
        highlights = if (current.highlights == 0f) highlights else current.highlights,
        shadows = if (current.shadows == 0f) shadows else current.shadows,
        warmth = if (current.warmth == 0f) warmth else current.warmth,
        tint = if (current.tint == 0f) tint else current.tint,
    )
}

/** Every slider step starts from the same baseline; nothing stacks as it moves. */
internal fun blendAutoPhotoTune(
    before: EditAdjustments,
    tuned: EditAdjustments,
    strength: Float,
): EditAdjustments {
    val s = strength.coerceIn(0f, 1f)
    fun mix(a: Float, b: Float) = a + (b - a) * s
    return before.copy(
        exposure = mix(before.exposure, tuned.exposure),
        contrast = mix(before.contrast, tuned.contrast),
        highlights = mix(before.highlights, tuned.highlights),
        shadows = mix(before.shadows, tuned.shadows),
        warmth = mix(before.warmth, tuned.warmth),
        tint = mix(before.tint, tuned.tint),
    )
}
