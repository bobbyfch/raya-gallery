package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.sqrt

internal data class CompressionDimensions(val width: Int, val height: Int)

/** ARGB decode gets at most one quarter of the heap, leaving room for encoders and UI. */
internal fun compressionPixelBudget(heapBytes: Long): Long =
    (heapBytes / 16L).coerceIn(1L, 8_000_000L)

internal fun compressionDimensions(
    width: Int,
    height: Int,
    maxEdge: Int,
    maxPixels: Long = 8_000_000,
): CompressionDimensions {
    require(width > 0 && height > 0 && maxEdge > 0 && maxPixels > 0)
    val pixelScale = sqrt(maxPixels.toDouble() / (width.toLong() * height))
    val scale = min(1.0, min(maxEdge.toDouble() / maxOf(width, height), pixelScale))
    val scaledWidth = (width * scale).toInt().coerceAtLeast(1)
    val scaledHeight = (height * scale).toInt().coerceAtLeast(1)
    // A one-pixel-wide panorama still has to fit the pixel ceiling.
    val boundedHeight = minOf(scaledHeight.toLong(), maxPixels).toInt()
    return CompressionDimensions(minOf(scaledWidth.toLong(), maxPixels / boundedHeight).toInt(), boundedHeight)
}

internal enum class PhotoCompressionFormat(val label: String, val extension: String, val mimeType: String) {
    Webp("WebP", "webp", "image/webp"),
    Jpeg("JPEG", "jpg", "image/jpeg"),
    Png("PNG", "png", "image/png"),
}

/** Target retries are bounded and never claim exact size; lossless PNG has one pass. */
internal fun photoQualityAttempts(quality: Int, format: PhotoCompressionFormat, targetBytes: Long?): List<Int> {
    if (targetBytes == null || format == PhotoCompressionFormat.Png) return listOf(quality)
    return generateSequence(quality) { previous -> if (previous <= 30) null else (previous - 15).coerceAtLeast(30) }.toList()
}

/** Compress must verify a smaller output, not silently act as Convert. */
internal fun canVerifySmallerCopy(sourceBytes: Long?, requireSmaller: Boolean): Boolean =
    !requireSmaller || (sourceBytes != null && sourceBytes > 0)

internal data class CompressionSource(val uri: Uri, val displayName: String, val size: Long?)

internal sealed interface CompressionResult {
    data class Saved(val uri: Uri, val sourceBytes: Long?, val outputBytes: Long) : CompressionResult
    data class NotSmaller(val sourceBytes: Long, val outputBytes: Long) : CompressionResult
    data class TargetMissed(val targetBytes: Long, val outputBytes: Long) : CompressionResult
    data object Memory : CompressionResult
    data object Unsupported : CompressionResult
    data object OriginalSizeUnknown : CompressionResult
    data object Unavailable : CompressionResult
    data object SaveFailed : CompressionResult
}

internal object PhotoCompression {
    suspend fun describe(context: Context, uri: Uri, name: String? = null, bytes: Long? = null):
        CompressionSource = withContext(Dispatchers.IO) {
        var title = name?.takeIf { it.isNotBlank() }
        var size = bytes?.takeIf { it > 0 }
        if (title == null || size == null) {
            runCatching {
                context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        if (title == null) {
                            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (index >= 0 && !cursor.isNull(index)) title = cursor.getString(index)
                        }
                        if (size == null) {
                            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (index >= 0 && !cursor.isNull(index)) size = cursor.getLong(index).takeIf { it > 0 }
                        }
                    }
                }
            }
        }
        if (size == null) {
            size = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            }.getOrNull()?.takeIf { it > 0 }
        }
        ensureActive()
        CompressionSource(uri, title?.takeIf { it.isNotBlank() } ?: "Photo", size)
    }

    suspend fun save(
        context: Context,
        source: CompressionSource,
        maxEdge: Int,
        quality: Int,
        format: PhotoCompressionFormat = PhotoCompressionFormat.Webp,
        requireSmaller: Boolean = true,
        targetBytes: Long? = null,
    ): CompressionResult = withContext(Dispatchers.IO) {
        if (source.uri.scheme != "content" || quality !in 1..100 || maxEdge !in 1..4096 || (targetBytes != null && targetBytes <= 0)) {
            return@withContext CompressionResult.Unsupported
        }
        if (!canVerifySmallerCopy(source.size, requireSmaller)) {
            return@withContext CompressionResult.OriginalSizeUnknown
        }
        val resolver = context.contentResolver
        val bitmap = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, source.uri)) { decoder, info, _ ->
                if (info.isAnimated) throw UnsupportedPhoto()
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = format == PhotoCompressionFormat.Jpeg
                // Normalize to SDR/sRGB and bound the decoded allocation, not just the encoded bytes.
                decoder.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB))
                val bounds = compressionDimensions(info.size.width, info.size.height, maxEdge,
                    compressionPixelBudget(Runtime.getRuntime().maxMemory()))
                decoder.setTargetSize(bounds.width, bounds.height)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            return@withContext CompressionResult.Memory
        } catch (_: IllegalStateException) {
            return@withContext CompressionResult.Unsupported
        } catch (_: UnsupportedPhoto) {
            return@withContext CompressionResult.Unsupported
        } catch (_: SecurityException) {
            return@withContext CompressionResult.Unavailable
        } catch (_: java.io.FileNotFoundException) {
            return@withContext CompressionResult.Unavailable
        } catch (_: IOException) {
            return@withContext CompressionResult.Unsupported
        } catch (_: IllegalArgumentException) {
            return@withContext CompressionResult.Unsupported
        }
        var staged: File? = null
        var pending: Uri? = null
        var published = false
        try {
            val temp = File.createTempFile("compress-", ".${format.extension}", context.cacheDir)
            staged = temp
            val encoder = when (format) {
                PhotoCompressionFormat.Webp -> Bitmap.CompressFormat.WEBP_LOSSY
                PhotoCompressionFormat.Png -> Bitmap.CompressFormat.PNG
                PhotoCompressionFormat.Jpeg -> {
                    // JPEG needs a solid background. Reuse the bounded decoded bitmap.
                    if (bitmap.hasAlpha()) Canvas(bitmap).drawColor(Color.WHITE, PorterDuff.Mode.DST_OVER)
                    Bitmap.CompressFormat.JPEG
                }
            }
            var outputBytes = 0L
            for (attempt in photoQualityAttempts(quality, format, targetBytes)) {
                ensureActive()
                val encoded = temp.outputStream().buffered().use { output ->
                    bitmap.compress(encoder, attempt, output)
                }
                ensureActive()
                outputBytes = temp.length()
                if (!encoded || outputBytes <= 0) return@withContext CompressionResult.SaveFailed
                if (targetBytes == null || outputBytes <= targetBytes) break
            }
            if (targetBytes != null && outputBytes > targetBytes)
                return@withContext CompressionResult.TargetMissed(targetBytes, outputBytes)
            val originalBytes = source.size
            if (requireSmaller && originalBytes != null && outputBytes >= originalBytes) {
                return@withContext CompressionResult.NotSmaller(originalBytes, outputBytes)
            }
            val stem = source.displayName.substringBeforeLast('.')
                .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").trim(' ', '.')
                .take(80).ifBlank { "photo" }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "${stem}-${if (requireSmaller) "compressed" else "converted"}-${UUID.randomUUID().toString().take(8)}.${format.extension}")
                put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Raya")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destination = resolver.insert(
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values,
            ) ?: return@withContext CompressionResult.SaveFailed
            pending = destination
            val output = resolver.openOutputStream(destination, "w")
                ?: return@withContext CompressionResult.SaveFailed
            val copiedBytes = output.use { sink ->
                temp.inputStream().buffered().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        sink.write(buffer, 0, count)
                        written += count
                    }
                    written
                }
            }
            ensureActive()
            if (copiedBytes != outputBytes) return@withContext CompressionResult.SaveFailed
            val committed = resolver.update(destination, ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }, null, null)
            if (committed != 1) return@withContext CompressionResult.SaveFailed
            published = true
            PhotoVersions.record(
                context, source.uri, destination, PhotoVersionOperation.Compression,
                format.mimeType.substringAfter('/').uppercase(java.util.Locale.ROOT),
            )
            CompressionResult.Saved(destination, originalBytes, outputBytes)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            CompressionResult.Memory
        } catch (_: IllegalStateException) {
            CompressionResult.SaveFailed
        } catch (_: IOException) {
            CompressionResult.SaveFailed
        } catch (_: SecurityException) {
            CompressionResult.SaveFailed
        } catch (_: IllegalArgumentException) {
            CompressionResult.SaveFailed
        } finally {
            bitmap.recycle()
            staged?.delete()
            if (!published) pending?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }

    private class UnsupportedPhoto : RuntimeException()
}
