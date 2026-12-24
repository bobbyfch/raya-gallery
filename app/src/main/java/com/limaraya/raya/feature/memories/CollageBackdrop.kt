package com.limaraya.raya.feature.memories

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.limaraya.raya.data.CollagePattern
import com.limaraya.raya.data.CollageRepeat
import com.limaraya.raya.data.collagePatternTileEdge
import kotlin.random.Random

internal data class CollageBackdrop(
    val color: Int,
    val tile: Bitmap? = null,
    val scale: Float = 1f,
    val repeat: CollageRepeat = CollageRepeat.Grid,
)

private const val TILE = 128
internal const val COLLAGE_CUSTOM_IMAGE_LIMIT = 640

/** Deterministic geometric tiles kept in memory, no APK texture assets. */
internal fun collageBuiltInTile(pattern: CollagePattern): Bitmap {
    val bitmap = Bitmap.createBitmap(TILE, TILE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun color(argb: Long) { paint.color = argb.toInt() }
    when (pattern) {
        CollagePattern.BloomBlue, CollagePattern.BloomColor, CollagePattern.BloomLilac,
        CollagePattern.BloomPink, CollagePattern.BloomGreen -> {
            val (background, motif) = when (pattern) {
                CollagePattern.BloomColor -> 0xffefedfaL to 0xff4964d2L
                CollagePattern.BloomLilac -> 0xfff1eafaL to 0xff8966b3L
                CollagePattern.BloomPink -> 0xfffaeaf0L to 0xffb96782L
                CollagePattern.BloomGreen -> 0xffe9f0e9L to 0xff568064L
                else -> 0xffe8edfcL to 0xff2948b8L
            }
            val multi = pattern == CollagePattern.BloomColor
            canvas.drawColor(background.toInt())
            // Launcher foreground's first petal rotated at the same 72° increments.
            val petal = Path().apply {
                moveTo(54f, 52.09f)
                cubicTo(52.18f, 52.09f, 45.63f, 43.81f, 45.63f, 37.71f)
                cubicTo(45.63f, 26.52f, 62.37f, 26.52f, 62.37f, 37.71f)
                cubicTo(62.37f, 43.81f, 55.82f, 52.09f, 54f, 52.09f)
                close()
            }
            val colors = longArrayOf(0xff4964d2, 0xff9870bd, 0xffe293a8, 0xffc69358, 0xff699996)
            for (x in listOf(0f, 64f, 128f)) for (y in listOf(0f, 64f, 128f)) {
                if ((x == 64f) != (y == 64f)) continue
                canvas.save()
                canvas.translate(x, y)
                val scale = if (x == 64f) .96f else .68f
                canvas.scale(scale, scale)
                canvas.translate(-54f, -55f)
                repeat(5) { i ->
                    color(if (multi) colors[i] else motif)
                    canvas.drawPath(petal, paint)
                    canvas.rotate(72f, 54f, 55f)
                }
                canvas.restore()
            }
        }
        CollagePattern.Washi -> {
            canvas.drawColor(0xfffaf1e9.toInt())
            // Repeated diagonal ribbons and paper specks, confined to the frame.
            color(0xffe4adc1)
            paint.strokeWidth = 5f
            for (line in -128..256 step 32) {
                canvas.drawLine(line - 16f, -16f, line + 144f, 144f, paint)
            }
            color(0x539b7180)
            for (x in 8..120 step 16) for (y in 8..120 step 16) {
                canvas.drawCircle(x.toFloat(), y.toFloat(), 0.9f, paint)
            }
        }
        CollagePattern.Scallop -> {
            canvas.drawColor(0xfff1eafd.toInt())
            color(0xffd8c6f1)
            for (row in 0..128 step 32) for (column in -16..144 step 32) {
                val x = column.toFloat() + if (row % 64 == 0) 16f else 0f
                canvas.drawCircle(x, row.toFloat(), 12f, paint)
                canvas.drawRect(x - 12f, row.toFloat() - 8f, x + 12f, row.toFloat(), paint)
            }
        }
        CollagePattern.Gingham -> {
            canvas.drawColor(0xfff8eaf0.toInt())
            color(0x32a85b75)
            canvas.drawRect(0f, 0f, 64f, 128f, paint)
            canvas.drawRect(0f, 0f, 128f, 64f, paint)
        }
        CollagePattern.Dots -> {
            canvas.drawColor(0xffe8edfc.toInt())
            color(0xff8195e7)
            for (x in 16..112 step 32) for (y in 16..112 step 32) {
                canvas.drawCircle(x.toFloat(), y.toFloat(), 2.4f, paint)
            }
        }
        CollagePattern.Paper -> {
            canvas.drawColor(0xfff3eee5.toInt())
            val random = Random(2026)
            repeat(180) {
                val x = random.nextInt(TILE).toFloat()
                val y = random.nextInt(TILE).toFloat()
                color(if (it % 3 == 0) 0x2affffff else 0x30635647)
                val radius = if (it % 4 == 0) .75f else .43f
                for (dx in -1..1) for (dy in -1..1) {
                    val px = x + dx * TILE
                    val py = y + dy * TILE
                    if (px in -radius..(TILE + radius) && py in -radius..(TILE + radius))
                        canvas.drawCircle(px, py, radius, paint)
                }
            }
        }
        CollagePattern.Stripes -> {
            canvas.drawColor(0xfff0f2fa.toInt())
            color(0xffd1dcfa)
            paint.strokeWidth = 8f
            for (line in -128..256 step 32) {
                canvas.drawLine(line - 16f, -16f, line + 144f, 144f, paint)
            }
        }
    }
    return bitmap
}

private fun backdropPaint(backdrop: CollageBackdrop, width: Float, height: Float, swatch: Boolean = false): Paint? {
    val tile = backdrop.tile ?: return null
    val edge = if (swatch) minOf(width, height) else collagePatternTileEdge(width, height, backdrop.scale)
    val uniformScale = edge / maxOf(tile.width, tile.height)
    val mode = if (backdrop.repeat == CollageRepeat.Mirror) Shader.TileMode.MIRROR else Shader.TileMode.REPEAT
    val shader = BitmapShader(tile, mode, mode)
    shader.setLocalMatrix(Matrix().apply { setScale(uniformScale, uniformScale) })
    return Paint(Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
}

private fun drawCollageBackdrop(canvas: Canvas, width: Float, height: Float, base: Paint, paint: Paint?) {
    canvas.drawRect(0f, 0f, width, height, base)
    if (paint != null) canvas.drawRect(0f, 0f, width, height, paint)
}

internal fun Canvas.paintCollageBackdrop(width: Int, height: Int, backdrop: CollageBackdrop) {
    drawCollageBackdrop(this, width.toFloat(), height.toFloat(), Paint().apply { color = backdrop.color },
        backdropPaint(backdrop, width.toFloat(), height.toFloat()))
}

internal fun Modifier.collageBackdrop(backdrop: CollageBackdrop, swatch: Boolean = false): Modifier =
    drawWithCache {
        val paint = backdropPaint(backdrop, size.width, size.height, swatch)
        val base = Paint().apply { color = backdrop.color }
        onDrawBehind {
            drawIntoCanvas {
                drawCollageBackdrop(it.nativeCanvas, size.width, size.height, base, paint)
            }
        }
    }
