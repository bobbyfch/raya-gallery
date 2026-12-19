package com.limaraya.raya.feature.editor

import kotlin.math.abs

internal data class EditorWhiteBalance(val warmth: Float, val tint: Float)

/**
 * Solve for the warm/tint slider values which make the selected source patch
 * neutral in Raya's current affine pipeline. The caller builds three matrices
 * for the same EditAdjustments, with (warmth,tint) of (0,0), (1,0), (0,1).
 * Grade curves/film decorations are not the neutral reference.
 */
internal fun editorWhiteBalance(
    sourcePixels: IntArray,
    baseline: FloatArray,
    fullWarm: FloatArray,
    fullTint: FloatArray,
): EditorWhiteBalance? {
    if (listOf(baseline, fullWarm, fullTint).any { m -> m.size != 20 || m.any { !it.isFinite() } }) return null
    val mean = FloatArray(3)
    var count = 0
    sourcePixels.forEach { pixel ->
        val alpha = pixel ushr 24
        val r = pixel ushr 16 and 0xff
        val g = pixel ushr 8 and 0xff
        val b = pixel and 0xff
        // Don't infer balances from pure black, blown highlights, or transparency.
        if (alpha >= 224 && minOf(r, g, b) >= 16 && maxOf(r, g, b) <= 239) {
            mean[0] += r.toFloat()
            mean[1] += g.toFloat()
            mean[2] += b.toFloat()
            count++
        }
    }
    if (count < maxOf(3, sourcePixels.size / 4)) return null
    for (i in mean.indices) mean[i] = mean[i] / count
    fun errors(matrix: FloatArray): Pair<Float, Float> {
        fun channel(base: Int) = matrix[base] * mean[0] + matrix[base + 1] * mean[1] +
            matrix[base + 2] * mean[2] + matrix[base + 3] * 255f + matrix[base + 4]
        val g = channel(5)
        return channel(0) - g to channel(10) - g
    }
    val (rg, bg) = errors(baseline)
    val (wr, wb) = errors(fullWarm)
    val (tr, tb) = errors(fullTint)
    val a = wr - rg
    val b = tr - rg
    val c = wb - bg
    val d = tb - bg
    val determinant = a * d - b * c
    if (abs(determinant) < 0.0001f) return null
    val w = ((-rg * d + b * bg) / determinant).coerceIn(-1f, 1f)
    val t = ((-a * bg + rg * c) / determinant).coerceIn(-1f, 1f)
    val afterRg = rg + a * w + b * t
    val afterBg = bg + c * w + d * t
    if (afterRg * afterRg + afterBg * afterBg > rg * rg + bg * bg + 0.001f) return null
    return EditorWhiteBalance(w + 0f, t + 0f)
}
