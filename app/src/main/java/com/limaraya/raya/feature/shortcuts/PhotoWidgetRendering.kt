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
        PhotoWidgetStyle.Star -> {
            val radius = minOf(w, h) * 0.48
            for (step in 0..10) {
                val angle = step * PI / 5.0 - PI / 2.0
                val r = radius * if (step % 2 == 0) 1.0 else 0.52
                val x = (w / 2.0 + r * cos(angle)).toFloat()
                val y = (h / 2.0 + r * sin(angle)).toFloat()
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            paint.pathEffect = android.graphics.CornerPathEffect(w * 0.045f)
            canvas.drawPath(path, photoPaint(source, bounds, paint))
        }
        PhotoWidgetStyle.Heart -> {
            path.moveTo(w * .5f, h * .92f)
            path.cubicTo(w * .42f, h * .84f, w * .02f, h * .57f, w * .025f, h * .32f)
            path.cubicTo(w * .035f, h * .07f, w * .32f, h * .025f, w * .5f, h * .26f)
            path.cubicTo(w * .68f, h * .025f, w * .965f, h * .07f, w * .975f, h * .32f)
            path.cubicTo(w * .98f, h * .57f, w * .58f, h * .84f, w * .5f, h * .92f)
            path.close()
            canvas.drawPath(path, photoPaint(source, bounds, paint))
        }
        PhotoWidgetStyle.Oval -> {
            path.addRoundRect(bounds, h / 2f, h / 2f, Path.Direction.CW)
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


/** Compose only the selected stills. The result remains a bounded single RemoteViews bitmap. */
internal fun renderStudioPhoto(photos: List<Bitmap>, spec: WidgetPhotoSpec, position: Int,
                               width: Int, height: Int): Bitmap {
    require(spec.validFor(photos.size))
    if (spec.mode != WidgetPhotoMode.Collage) {
        return renderWidgetPhoto(photos[widgetSequencePosition(position, photos.size, false)], spec.style, width, height)
    }
    val edge = PHOTO_WIDGET_MAX_EDGE
    val (w, h) = photoWidgetRenderSize(spec.style, width, height)
    val source = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(source)
    canvas.drawColor(Color.WHITE)
    val gap = edge * .018f
    val halfW = w / 2f
    val halfH = h / 2f
    val cells = when (photos.size) {
        2 -> listOf(RectF(0f, 0f, halfW - gap / 2, h.toFloat()), RectF(halfW + gap / 2, 0f, w.toFloat(), h.toFloat()))
        3 -> listOf(RectF(0f, 0f, halfW - gap / 2, h.toFloat()), RectF(halfW + gap / 2, 0f, w.toFloat(), halfH - gap / 2),
            RectF(halfW + gap / 2, halfH + gap / 2, w.toFloat(), h.toFloat()))
        else -> listOf(RectF(0f, 0f, halfW - gap / 2, halfH - gap / 2),
            RectF(halfW + gap / 2, 0f, w.toFloat(), halfH - gap / 2),
            RectF(0f, halfH + gap / 2, halfW - gap / 2, h.toFloat()),
            RectF(halfW + gap / 2, halfH + gap / 2, w.toFloat(), h.toFloat()))
    }
    photos.zip(cells).forEach { (photo, cell) ->
        canvas.drawRect(cell, photoPaint(photo, cell, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)))
    }
    return try { renderWidgetPhoto(source, spec.style, width, height) }
    finally { source.recycle() }
}
