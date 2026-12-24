package com.limaraya.raya.feature.shortcuts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.BitmapShader
import android.graphics.Shader
import android.graphics.Matrix
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Bounded image payload, no source URI, no external assets, transparent silhouette. */
internal fun renderWidgetPhoto(source: Bitmap, style: PhotoWidgetStyle, width: Int, height: Int): Bitmap {
    val (w, h) = photoWidgetRenderSize(style, width, height)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val bounds = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val path = Path()
    when (style) {
        PhotoWidgetStyle.Rounded -> {
            val r = minOf(w, h) * 0.13f
            path.addRoundRect(bounds, r, r, Path.Direction.CW)
            canvas.drawPath(path, photoPaint(source, bounds, paint))
        }
        PhotoWidgetStyle.Bloom -> {
            val radius = minOf(w, h) * 0.48
            for (step in 0..180) {
                val angle = (step * 2.0 * PI / 180.0) - PI / 2.0
                val r = radius * bloomWidgetRadius(angle)
                val x = (w / 2.0 + r * cos(angle)).toFloat()
                val y = (h / 2.0 + r * sin(angle)).toFloat()
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, photoPaint(source, bounds, paint))
        }
        PhotoWidgetStyle.Circle -> {
            path.addOval(bounds, Path.Direction.CW)
            canvas.drawPath(path, photoPaint(source, bounds, paint))
        }
        PhotoWidgetStyle.Print -> {
            paint.color = Color.WHITE
            canvas.drawRoundRect(bounds, w * 0.035f, w * 0.035f, paint)
            val inset = w * 0.055f
            val print = RectF(inset, inset, w - inset, h * 0.81f)
            canvas.drawRect(print, photoPaint(source, print, paint))
        }
    }
    return out
}

private fun photoPaint(source: Bitmap, dest: RectF, paint: Paint): Paint {
    val scale = maxOf(dest.width() / source.width, dest.height() / source.height)
    val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate(dest.left + (dest.width() - source.width * scale) / 2f,
            dest.top + (dest.height() - source.height * scale) / 2f)
    }
    shader.setLocalMatrix(matrix)
    paint.shader = shader
    return paint
}
