package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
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

private fun supportsVoid(item: MediaItem) =
    !item.isVideo && !item.isGif && !item.trashed && item.uri.scheme == "content"

private fun encodeVoid(context: Context, item: MediaItem, settings: RayaSettings): File? {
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
    } finally {
        bitmap?.recycle()
        if (!ready) output?.delete()
    }
}

internal suspend fun makeVoidShareCopy(context: Context, item: MediaItem, settings: RayaSettings): SafeCopy? =
    withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "share")
        // Only app-owned, expired temporary copies, never source media.
        folder.listFiles()?.forEach { f ->
            if (f.name.startsWith("raya_") && f.lastModified() < System.currentTimeMillis() - 3_600_000L) f.delete()
        }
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

internal suspend fun saveVoidCopies(
    context: Context,
    items: List<MediaItem>,
    settings: RayaSettings,
    progress: (processed: Int) -> Unit,
): VoidBatchResult = withContext(Dispatchers.IO) {
    var saved = 0
    var skipped = 0
    var failed = 0
    val resolver = context.contentResolver
    for ((index, item) in items.withIndex()) {
        ensureActive()
        if (!supportsVoid(item)) {
            skipped++
        } else {
            val file = encodeVoid(context, item, settings)
            if (file == null) failed++ else {
                var pending: Uri? = null
                var published = false
                try {
                    val format = VoidFormat.forItem(item, settings)
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                        put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Raya")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                    if (uri != null) {
                        pending = uri
                        val copied = resolver.openOutputStream(uri, "w")?.use { output ->
                            file.inputStream().buffered().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    output.write(buffer, 0, n)
                                }
                            }
                            true
                        }
                        ensureActive()
                        if (copied == true) published = resolver.update(uri,
                            ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1
                    }
                } catch (_: IOException) {
                    published = false
                } catch (_: SecurityException) {
                    published = false
                } finally {
                    file.delete()
                    if (!published) pending?.let { runCatching { resolver.delete(it, null, null) } }
                }
                if (published) saved++ else failed++
            }
        }
        withContext(Dispatchers.Main.immediate) { progress(index + 1) }
    }
    VoidBatchResult(saved, skipped, failed)
}
