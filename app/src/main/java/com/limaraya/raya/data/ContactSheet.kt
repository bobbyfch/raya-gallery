package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.TextPaint
import android.text.TextUtils
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

// Only one bounded renderer at a time. Preview never competes with export for bitmaps.
private val contactSheetWorker = Dispatchers.IO.limitedParallelism(1)

internal class ContactSheetPhotoError(val index: Int, val unavailable: Boolean) : IOException()
internal class ContactSheetStopped : IOException()

internal object ContactSheets {
    suspend fun preview(context: Context, photos: List<Uri>, options: ContactSheetOptions): Bitmap =
        withContext(contactSheetWorker) {
            render(context, photos, options, preview = true)
        }

    suspend fun save(
        context: Context,
        photos: List<Uri>,
        options: ContactSheetOptions,
        stopRequested: () -> Boolean,
        onProgress: suspend (Int) -> Unit,
    ): Uri = withContext(contactSheetWorker) {
        val bitmap = render(context, photos, options, preview = false, stopRequested, onProgress)
        var destination: Uri? = null
        var published = false
        val resolver = context.contentResolver
        try {
            checkRunning(stopRequested)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "Raya-ContactSheet-${UUID.randomUUID().toString().take(12)}.jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Raya")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("MediaStore rejected the contact sheet")
            destination = uri
            resolver.openOutputStream(uri, "w")?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) throw IOException("JPEG encoding failed")
            } ?: throw IOException("Contact sheet destination unavailable")
            checkRunning(stopRequested)
            if (resolver.update(uri, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null) != 1
            ) throw IOException("MediaStore rejected publication")
            published = true
            uri
        } finally {
            bitmap.recycle()
            if (!published) destination?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }

    private suspend fun checkRunning(stopRequested: () -> Boolean) {
        coroutineContext.ensureActive()
        if (stopRequested()) throw ContactSheetStopped()
    }

    private suspend fun render(
        context: Context,
        photos: List<Uri>,
        options: ContactSheetOptions,
        preview: Boolean,
        stopRequested: () -> Boolean = { false },
        onProgress: suspend (Int) -> Unit = {},
    ): Bitmap {
        val layout = contactSheetLayout(photos.size, options, preview)
        val bitmap = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val framePaint = Paint().apply { color = Color.rgb(245, 245, 245) }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 28, 28) }
            for ((index, uri) in photos.withIndex()) {
                checkRunning(stopRequested)
                val cell = layout.cells[index]
                val image = cell.image
                val source = decode(context, uri, index, image.width, image.height)
                try {
                    checkRunning(stopRequested)
                    canvas.drawRect(image.left.toFloat(), image.top.toFloat(), image.right.toFloat(), image.bottom.toFloat(), framePaint)
                    val (fitWidth, fitHeight) = contactSheetFit(source.width, source.height, image.width, image.height)
                    val x = image.left + (image.width - fitWidth) / 2
                    val y = image.top + (image.height - fitHeight) / 2
                    canvas.drawBitmap(source, null, Rect(x, y, x + fitWidth, y + fitHeight), imagePaint)
                } finally {
                    source.recycle()
                }
                cell.caption?.let { caption ->
                    val name = if (options.caption == ContactSheetCaption.Filename || options.caption == ContactSheetCaption.Both)
                        displayName(context, uri) else null
                    val label = contactSheetLabel(index, name, options.caption)
                    labelPaint.textSize = caption.height * .56f
                    val pad = caption.height * .12f
                    val ellipsized = TextUtils.ellipsize(label, labelPaint,
                        (caption.width - 2 * pad).coerceAtLeast(1f), TextUtils.TruncateAt.END).toString()
                    val baseline = caption.top + (caption.height - labelPaint.descent() - labelPaint.ascent()) / 2
                    canvas.save()
                    canvas.clipRect(caption.left, caption.top, caption.right, caption.bottom)
                    canvas.drawText(ellipsized, caption.left + pad, baseline, labelPaint)
                    canvas.restore()
                }
                onProgress(index + 1)
            }
            checkRunning(stopRequested)
            return bitmap
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
    }

    private class AnimatedPhoto : IOException()

    private fun decode(context: Context, uri: Uri, index: Int, width: Int, height: Int): Bitmap {
        if (uri.scheme != "content") throw ContactSheetPhotoError(index, unavailable = true)
        val resolver = context.contentResolver
        return try {
            // The Android picker grants individual URIs, not access to the whole library.
            // Some providers omit MIME; the image decoder still validates the actual data.
            val mime = resolver.getType(uri)
            if (mime != null && !mime.startsWith("image/")) throw AnimatedPhoto()
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                if (info.isAnimated) throw AnimatedPhoto()
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                val (w, h) = contactSheetFit(info.size.width, info.size.height, width, height, upscale = false)
                decoder.setTargetSize(w, h)
            }
        } catch (_: SecurityException) {
            throw ContactSheetPhotoError(index, unavailable = true)
        } catch (_: java.io.FileNotFoundException) {
            throw ContactSheetPhotoError(index, unavailable = true)
        } catch (_: IOException) {
            throw ContactSheetPhotoError(index, unavailable = false)
        } catch (_: IllegalArgumentException) {
            throw ContactSheetPhotoError(index, unavailable = false)
        }
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
    }.getOrNull()
}
