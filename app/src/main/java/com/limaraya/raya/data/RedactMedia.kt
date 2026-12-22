package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal data class RedactSource(
    val bitmap: Bitmap, val originalWidth: Int, val originalHeight: Int,
) {
    val resized: Boolean get() = bitmap.width != originalWidth || bitmap.height != originalHeight
}

internal class RedactUnsupported : IOException()
internal class RedactStopped : IOException()

/** The user-selected bitmap is the snapshot rendered by both the editor and export.
 * Never re-open a possibly changed source URI after drawing the redactions. */
internal object RedactMedia {
    private val worker = Dispatchers.IO.limitedParallelism(1)

    suspend fun load(context: Context, uri: Uri): RedactSource = withContext(worker) {
        if (uri.scheme != "content") throw RedactUnsupported()
        var originalWidth = 0
        var originalHeight = 0
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        if (mime != null && !mime.startsWith("image/")) throw RedactUnsupported()
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            if (info.isAnimated) throw RedactUnsupported()
            originalWidth = info.size.width
            originalHeight = info.size.height
            val (width, height) = redactDecodeSize(originalWidth, originalHeight)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            decoder.setTargetSize(width, height)
        }
        if (bitmap.width.toLong() * bitmap.height > REDACT_MAX_PIXELS ||
            bitmap.width > REDACT_MAX_EDGE || bitmap.height > REDACT_MAX_EDGE ||
            bitmap.allocationByteCount > REDACT_MAX_PIXELS * 4
        ) {
            bitmap.recycle()
            throw RedactUnsupported()
        }
        RedactSource(bitmap, originalWidth, originalHeight)
    }

    private suspend fun checkRunning(stopRequested: () -> Boolean) {
        coroutineContext.ensureActive()
        if (stopRequested()) throw RedactStopped()
    }

    /**
     * Flatten transparency on white; overwrite selected pixel ranges with solid black.
     * New bitmap PNG encoding never copies source EXIF/XMP, thumbnails or filename.
     * No alpha, blur, layer, eraser or reversible editing data reaches the destination.
     */
    suspend fun save(context: Context, source: RedactSource, boxes: List<RedactBox>, stopRequested: () -> Boolean): Uri =
        withContext(worker) {
            require(boxes.isNotEmpty() && boxes.size <= REDACT_MAX_BOXES)
            val input = source.bitmap
            val width = input.width
            val height = input.height
            require(width.toLong() * height <= REDACT_MAX_PIXELS)
            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            var destination: Uri? = null
            var published = false
            val resolver = context.contentResolver
            try {
                checkRunning(stopRequested)
                output.eraseColor(Color.WHITE)
                val canvas = Canvas(output)
                // Same pixel dimensions; avoid implicit density scaling.
                canvas.drawBitmap(input, null, android.graphics.Rect(0, 0, width, height),
                    Paint().apply { isFilterBitmap = false })
                val paint = Paint().apply { color = Color.BLACK; isAntiAlias = false }
                for (box in boxes) {
                    checkRunning(stopRequested)
                    val bounds = box.pixelBounds(width, height)
                    canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(),
                        bounds.right.toFloat(), bounds.bottom.toFloat(), paint)
                }
                output.setHasAlpha(false)
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "Raya-Redacted-${UUID.randomUUID().toString().take(12)}.png")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Raya")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                checkRunning(stopRequested)
                val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                    ?: throw IOException("Cannot create redacted copy")
                destination = uri
                resolver.openOutputStream(uri, "w")?.use { stream ->
                    if (!output.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw IOException("PNG export failed")
                } ?: throw IOException("Output stream unavailable")
                checkRunning(stopRequested)
                if (resolver.update(uri, ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }, null, null) != 1
                ) throw IOException("Cannot publish redacted copy")
                published = true
                uri
            } finally {
                output.recycle()
                if (!published) destination?.let { pending ->
                    withContext(NonCancellable) { runCatching { resolver.delete(pending, null, null) } }
                }
            }
        }
}
