package com.limaraya.raya.data

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Shared final pass for an editor export and a batch copy. */
internal fun applyToneFinish(
    out: Bitmap,
    canvas: Canvas,
    adj: EditAdjustments,
    timestampText: String? = adj.timestampText,
    lutSize: Int = 33,
    checkCancelled: () -> Unit = {},
) {
    checkCancelled()
    applyEditorColorInPlace(out, adj, lutSize, checkCancelled)
    if (abs(adj.sharpness) > 0.01f) sharpenInPlace(out, adj.sharpness, checkCancelled)
    checkCancelled()
    applyHighlightFinishInPlace(out, adj, checkCancelled)
    drawToneDecorations(canvas, RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()), adj, timestampText)
}

/** Optional nonlinear grade: one scanline, no additional photo-sized allocation. */
internal fun applyEditorColorInPlace(
    bitmap: Bitmap,
    adj: EditAdjustments,
    lutSize: Int = 33,
    checkCancelled: () -> Unit = {},
) {
    val cube = if (adj.filterId != null) EditorColorLuts.colored(adj, lutSize) else null
    val grade = if (cube == null) compileColorGrade(adj.colorGrade) else null
    if (cube == null && grade == null) return
    val width = bitmap.width
    val row = IntArray(width)
    for (y in 0 until bitmap.height) {
        if (y % 16 == 0) checkCancelled()
        bitmap.getPixels(row, 0, width, 0, y, width, 1)
        if (cube != null) for (x in 0 until width) row[x] = cube.transformArgb(row[x])
        else grade?.applyRow(row, width)
        bitmap.setPixels(row, 0, width, 0, y, width, 1)
    }
}

/**
 * Real spatial highlight effects: threshold a <=128px luma proxy, blur the mask,
 * then composite it onto the working bitmap. Memory does not track photo size.
 * Call on a private working bitmap after matrix/grading, before decorations.
 */
internal fun applyHighlightFinishInPlace(
    bitmap: Bitmap,
    adj: EditAdjustments,
    checkCancelled: () -> Unit = {},
) {
    val glow = FilmGrain.unit(adj.glow, 0f)
    val halation = FilmGrain.unit(adj.halation, 0f)
    if (glow == 0f && halation == 0f) return
    val fit = min(1f, 128f / max(bitmap.width, bitmap.height))
    val w = (bitmap.width * fit).roundToInt().coerceAtLeast(1)
    val h = (bitmap.height * fit).roundToInt().coerceAtLeast(1)
    if (min(w, h) < 3) return
    checkCancelled()
    val proxy = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    try {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        Canvas(proxy).drawBitmap(bitmap, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), paint)
        val pixels = IntArray(w * h)
        proxy.getPixels(pixels, 0, w, 0, 0, w, h)
        val peak = IntArray(pixels.size) { highlightMask(pixels[it]) }
        val intermediate = IntArray(peak.size)
        val blurred = IntArray(peak.size)
        val target = Canvas(bitmap)
        val targetBounds = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        fun layer(amount: Float, fraction: Float, tint: Int, ring: Boolean) {
            if (amount == 0f) return
            checkCancelled()
            val radius = (min(w, h) * fraction).roundToInt().coerceAtLeast(1)
            blurHighlightMask(peak, intermediate, blurred, w, h, radius)
            for (i in pixels.indices) {
                val strength = if (ring) (blurred[i] - peak[i] * 3 / 5).coerceAtLeast(0) else blurred[i]
                val alpha = (strength * amount * if (ring) 0.78f else 0.44f).roundToInt().coerceIn(0, 255)
                pixels[i] = (alpha shl 24) or tint
            }
            proxy.setPixels(pixels, 0, w, 0, 0, w, h)
            target.drawBitmap(proxy, null, targetBounds, paint)
        }
        layer(halation, 0.052f, 0xFF5037, ring = true)
        layer(glow, 0.028f, 0xFFF3DD, ring = false)
        checkCancelled()
    } finally {
        proxy.recycle()
    }
}

private val filmGrainTiles = List(FilmGrain.ROUGHNESS_STEPS) { tier ->
    lazy {
        Bitmap.createBitmap(
            FilmGrain.tilePixels(tier), FilmGrain.TILE_EDGE, FilmGrain.TILE_EDGE, Bitmap.Config.ARGB_8888,
        )
    }
}

private class FinishBrush {
    val matrix = Matrix()
    val grainPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    var grainTier = -1
    val effectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val timestampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("monospace", Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
        color = 0xFFFFC486.toInt()
    }

    fun setGrainTier(tier: Int): BitmapShader {
        if (grainTier != tier) {
            grainPaint.shader = BitmapShader(filmGrainTiles[tier].value, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            grainTier = tier
        }
        return grainPaint.shader as BitmapShader
    }
}

// Preview and export share immutable tiles, never mutable Paint or shader matrices.
private val finishBrushes = ThreadLocal<FinishBrush>()

/** Draw into the rendered crop's bounds; caller applies view zoom outside this stage. */
internal fun drawToneDecorations(
    canvas: Canvas,
    bounds: RectF,
    adj: EditAdjustments,
    timestampText: String? = adj.timestampText,
) {
    val short = min(bounds.width(), bounds.height())
    if (!short.isFinite() || short <= 0f) return
    val filter = FilmFilters.byId(adj.filterId)
    val intensity = FilmGrain.unit(adj.filterIntensity, 0f)
    val vignette = max(FilmGrain.unit(adj.vignette, 0f), (filter?.vignette ?: 0f) * intensity)
    val grain = effectiveFilmGrain(adj)
    val leak = FilmGrain.unit(adj.lightLeak, 0f)
    val border = FilmGrain.unit(adj.border, 0f)
    val timestamp = timestampText?.trim()?.take(32)?.takeIf { adj.timestamp && it.isNotEmpty() }
    if (vignette <= 0f && grain <= 0f && leak <= 0f && border <= 0f && timestamp == null) return
    val brush = finishBrushes.get() ?: FinishBrush().also(finishBrushes::set)
    val paint = brush.effectPaint
    val width = bounds.width()
    val height = bounds.height()
    if (vignette > 0f) {
        paint.shader = RadialGradient(
            bounds.centerX(), bounds.centerY(), max(width, height) * 0.72f,
            intArrayOf(Color.TRANSPARENT, Color.argb((140 * vignette).roundToInt(), 0, 0, 0)),
            floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(bounds, paint)
    }
    if (leak > 0f) {
        val side = adj.lightLeakSide.takeIf(Float::isFinite)?.coerceIn(-1f, 1f) ?: 0f
        val x = if (side > 0f) bounds.right + short * 0.10f else bounds.left - short * 0.10f
        val warmth = ((adj.lightLeakColor.takeIf(Float::isFinite) ?: 0f).coerceIn(-1f, 1f) + 1f) / 2f
        fun color(alpha: Float, cool: IntArray, warm: IntArray) = Color.argb(
            (alpha * leak).roundToInt(),
            (cool[0] + warmth * (warm[0] - cool[0])).roundToInt(),
            (cool[1] + warmth * (warm[1] - cool[1])).roundToInt(),
            (cool[2] + warmth * (warm[2] - cool[2])).roundToInt(),
        )
        paint.shader = RadialGradient(
            x, bounds.top + height * 0.22f, short * 0.73f,
            intArrayOf(
                color(145f, intArrayOf(171, 210, 255), intArrayOf(255, 208, 117)),
                color(70f, intArrayOf(107, 131, 244), intArrayOf(255, 101, 51)),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(bounds, paint)
    }
    paint.shader = null
    val alpha = FilmGrain.opacity(grain)
    if (alpha > 0) {
        val shader = brush.setGrainTier(FilmGrain.roughnessTier(adj.grainRoughness))
        val scale = FilmGrain.cellSize(short, adj.grainSize)
        brush.matrix.setScale(scale, scale)
        brush.matrix.postTranslate(bounds.left, bounds.top)
        shader.setLocalMatrix(brush.matrix)
        brush.grainPaint.alpha = alpha
        canvas.drawRect(bounds, brush.grainPaint)
    }
    if (border > 0f) {
        val frame = short * 0.033f * border
        paint.color = 0xFFF5F1E9.toInt()
        canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.top + frame, paint)
        canvas.drawRect(bounds.left, bounds.bottom - frame, bounds.right, bounds.bottom, paint)
        canvas.drawRect(bounds.left, bounds.top + frame, bounds.left + frame, bounds.bottom - frame, paint)
        canvas.drawRect(bounds.right - frame, bounds.top + frame, bounds.right, bounds.bottom - frame, paint)
        paint.color = Color.BLACK
    }
    if (timestamp != null) {
        val textPaint = brush.timestampPaint
        textPaint.textSize = short * 0.036f
        val maxTextWidth = width * 0.75f
        val measured = textPaint.measureText(timestamp)
        if (measured > maxTextWidth) textPaint.textSize *= maxTextWidth / measured
        textPaint.setShadowLayer(short * 0.002f, 0f, short * 0.001f, Color.BLACK)
        val margin = short * (0.05f + 0.02f * border)
        canvas.drawText(timestamp, bounds.right - margin, bounds.bottom - margin, textPaint)
    }
}

/** Keep just three original rows and one output row, regardless of photo height. */
internal fun sharpenInPlace(src: Bitmap, amount: Float, checkCancelled: () -> Unit) {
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
