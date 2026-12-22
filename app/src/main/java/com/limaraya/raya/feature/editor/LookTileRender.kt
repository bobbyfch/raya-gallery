package com.limaraya.raya.feature.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.applyToneFinish
import com.limaraya.raya.data.editorInputColorMatrix
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Call off the main thread; dimensions are the actual destination bounds, never the raw input size. */
internal suspend fun renderLookTile(
    source: Bitmap, crop: Rect?, width: Int, height: Int, adjustments: EditAdjustments, lutSize: Int = 17,
): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val job = currentCoroutineContext()
    try {
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            if (adjustments.filterId == null) colorFilter = ColorMatrixColorFilter(editorInputColorMatrix(adjustments))
        }
        canvas.drawBitmap(source, crop, Rect(0, 0, width, height), paint)
        applyToneFinish(bitmap, canvas, adjustments, lutSize = lutSize) { job.ensureActive() }
        job.ensureActive()
        return bitmap
    } catch (exception: Throwable) {
        bitmap.recycle()
        throw exception
    }
}
