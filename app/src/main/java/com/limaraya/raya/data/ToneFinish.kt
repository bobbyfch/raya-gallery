package com.limaraya.raya.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/** Shared final pass for an editor export and a batch copy. */
internal fun applyToneFinish(
    out: Bitmap,
    canvas: Canvas,
    adj: EditAdjustments,
    checkCancelled: () -> Unit = {},
) {
    val filter = FilmFilters.byId(adj.filterId)
    val vignette = max(
        adj.vignette,
        (filter?.vignette ?: 0f) * adj.filterIntensity,
    )
    if (vignette > 0.01f) {
        val radius = max(out.width, out.height) * 0.72f
        val gradient = android.graphics.RadialGradient(
            out.width / 2f, out.height / 2f, radius,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(
                    (140 * vignette).roundToInt(), 0, 0, 0,
                ),
            ),
            floatArrayOf(0.55f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        canvas.drawRect(
            RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()),
            Paint().apply { shader = gradient },
        )
    }
    val grain = max(
        adj.grain,
        (filter?.grain ?: 0f) * adj.filterIntensity,
    )
    if (grain > 0.01f) {
        val random = Random(out.width * 31 + out.height)
        val grainPaint = Paint().apply { style = Paint.Style.FILL }
        val dots = (out.width.toLong() * out.height / 900).toInt().coerceIn(2000, 60000)
        repeat(dots) { index ->
            if (index % 1024 == 0) checkCancelled()
            val alpha = (42 * grain * random.nextFloat()).roundToInt()
            grainPaint.color = if (random.nextBoolean()) {
                android.graphics.Color.argb(alpha, 255, 255, 255)
            } else {
                android.graphics.Color.argb(alpha, 0, 0, 0)
            }
            canvas.drawCircle(
                random.nextFloat() * out.width,
                random.nextFloat() * out.height,
                max(1f, out.width / 900f),
                grainPaint,
            )
        }
    }
    if (abs(adj.sharpness) > 0.01f) sharpenInPlace(out, adj.sharpness, checkCancelled)
}

/** Keep just three original rows and one output row, regardless of photo height. */
private fun sharpenInPlace(src: Bitmap, amount: Float, checkCancelled: () -> Unit) {
    val width = src.width
    val height = src.height
    if (width < 3 || height < 3) return
    var previous = IntArray(width)
    var current = IntArray(width)
    var next = IntArray(width)
    val result = IntArray(width)
    src.getPixels(previous, 0, width, 0, 0, width, 1)
    src.getPixels(current, 0, width, 0, 1, width, 1)
    src.getPixels(next, 0, width, 0, 2, width, 1)
    val k = amount * 1.2f
    val shifts = intArrayOf(16, 8, 0)
    for (y in 1 until height - 1) {
        if (y % 32 == 0) checkCancelled()
        result[0] = current[0]
        result[width - 1] = current[width - 1]
        for (x in 1 until width - 1) {
            val center = current[x]
            var pixel = center and 0xFF000000.toInt()
            for (shift in shifts) {
                val redGreenOrBlue = (center ushr shift) and 0xFF
                val mean = (
                    ((previous[x] ushr shift) and 0xFF) +
                    ((next[x] ushr shift) and 0xFF) +
                    ((current[x - 1] ushr shift) and 0xFF) +
                    ((current[x + 1] ushr shift) and 0xFF)
                ) / 4f
                val sharpened = (redGreenOrBlue + (redGreenOrBlue - mean) * k)
                    .roundToInt().coerceIn(0, 255)
                pixel = pixel or (sharpened shl shift)
            }
            result[x] = pixel
        }
        src.setPixels(result, 0, width, 0, y, width, 1)
        val spare = previous
        previous = current
        current = next
        next = spare
        if (y + 2 < height) src.getPixels(next, 0, width, 0, y + 2, width, 1)
    }
}
