package com.limaraya.raya.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal enum class VoidFormat(val mime: String, val suffix: String, val codec: Bitmap.CompressFormat) {
    Jpeg("image/jpeg", "jpg", Bitmap.CompressFormat.JPEG),
    Png("image/png", "png", Bitmap.CompressFormat.PNG),
    WebP("image/webp", "webp", Bitmap.CompressFormat.WEBP_LOSSY);

    companion object {
        fun forItem(item: MediaItem, settings: RayaSettings) = when (settings.amanPlusFormat) {
            ShareFormat.Jpeg -> Jpeg
            ShareFormat.Png -> Png
            ShareFormat.WebP -> WebP
            ShareFormat.Asli -> when (item.mimeType.lowercase()) {
                "image/png" -> Png
                "image/webp" -> WebP
                else -> Jpeg
            }
        }
    }
}

private class NotStillImage : RuntimeException()

internal fun supportsVoid(item: MediaItem) =
    !item.isVideo && !item.isGif && !item.trashed && item.uri.scheme == "content"

internal fun encodeVoid(context: Context, item: MediaItem, settings: RayaSettings): File? {
    if (!supportsVoid(item)) return null
    val format = VoidFormat.forItem(item, settings)
    var bitmap: Bitmap? = null
    var output: File? = null
    var ready = false
    return try {
        val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, item.uri)) { decoder, info, _ ->
            if (info.isAnimated) throw NotStillImage()
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val dims = compressionDimensions(info.size.width, info.size.height, settings.amanPlusMaxSide.coerceIn(320, 4096))
            decoder.setTargetSize(dims.width, dims.height)
        }
        bitmap = decoded
        if (format == VoidFormat.Jpeg && decoded.hasAlpha()) {
            val flat = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
            bitmap = flat
            try {
                Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(decoded, 0f, 0f, null) }
            } finally {
                decoded.recycle()
            }
        }
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "raya_${UUID.randomUUID()}.${format.suffix}")
        output = file
        val written = file.outputStream().buffered().use {
            checkNotNull(bitmap).compress(format.codec, settings.amanPlusQuality.coerceIn(1, 100), it)
        }
        if (!written || !file.inputStream().use { isCleanImageContainer(it, format.mime) }) null
        else {
            ready = true
            file
        }
    } catch (_: NotStillImage) {
        null
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: OutOfMemoryError) {
        // Large/low-RAM decode can fail even with a target size. Never return an unverified copy.
        null
    } finally {
        bitmap?.recycle()
        if (!ready) output?.delete()
    }
}

internal suspend fun makeVoidShareCopy(context: Context, item: MediaItem, settings: RayaSettings): SafeCopy? =
    withContext(Dispatchers.IO) {
        val file = encodeVoid(context, item, settings) ?: return@withContext null
        try {
            ensureActive()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            SafeCopy(uri, file.name, emptyList())
        } catch (cancelled: CancellationException) {
            file.delete()
            throw cancelled
        } catch (_: IllegalArgumentException) {
            file.delete()
            null
        }
    }

internal data class VoidBatchResult(val saved: Int, val skipped: Int, val failed: Int)
