package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.provider.MediaStore.Images
import android.provider.MediaStore.MediaColumns
import androidx.exifinterface.media.ExifInterface
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** In-app only: neither Android clipboard nor permanent storage. */
internal object BatchToneClipboard {
    private val copied = MutableStateFlow<EditAdjustments?>(null)
    val tone = copied.asStateFlow()

    fun copy(adjustments: EditAdjustments) {
        copied.value = adjustments
    }
}

internal const val TONE_BATCH_LIMIT = 24

internal enum class ToneFailure { Unavailable, Unsupported, Memory, Save }

internal data class ToneBatchSummary(
    val total: Int,
    val saved: Int = 0,
    val failed: Map<ToneFailure, Int> = emptyMap(),
) {
    val failedCount: Int get() = failed.values.sum()
    val processed: Int get() = saved + failedCount
    val remaining: Int get() = total - processed
}

internal suspend fun <T> runToneBatch(
    inputs: List<T>,
    stopRequested: () -> Boolean,
    onProgress: (ToneBatchSummary) -> Unit,
    save: suspend (T) -> ToneFailure?,
): ToneBatchSummary {
    val unique = inputs.distinct().take(TONE_BATCH_LIMIT)
    var summary = ToneBatchSummary(unique.size)
    onProgress(summary)
    for (input in unique) {
        if (stopRequested()) break
        val failure = save(input)
        summary = if (failure == null) {
            summary.copy(saved = summary.saved + 1)
        } else {
            summary.copy(failed = summary.failed + (failure to (summary.failed.getOrDefault(failure, 0) + 1)))
        }
        onProgress(summary)
    }
    return summary
}

private class UnsupportedTonePhoto : IOException()

private fun toneExportEdge(heapBytes: Long): Int =
    sqrt(heapBytes.coerceAtLeast(1) * 0.30 / 8.0).toInt().coerceIn(1080, 4096)

internal suspend fun saveToneCopy(context: Context, sourceUri: Uri, tone: EditAdjustments): ToneFailure? =
    withContext(Dispatchers.IO) {
        if (sourceUri.scheme != "content") return@withContext ToneFailure.Unavailable
        val resolver = context.contentResolver
        val limit = toneExportEdge(Runtime.getRuntime().maxMemory())
        val source = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, sourceUri)) { decoder, info, _ ->
                if (info.isAnimated) throw UnsupportedTonePhoto()
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                val size = compressionDimensions(info.size.width, info.size.height, limit)
                decoder.setTargetSize(size.width, size.height)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            return@withContext ToneFailure.Memory
        } catch (_: IllegalStateException) {
            return@withContext ToneFailure.Unsupported
        } catch (_: SecurityException) {
            return@withContext ToneFailure.Unavailable
        } catch (_: FileNotFoundException) {
            return@withContext ToneFailure.Unavailable
        } catch (_: IOException) {
            return@withContext ToneFailure.Unsupported
        } catch (_: IllegalArgumentException) {
            return@withContext ToneFailure.Unsupported
        }

        var output: Bitmap? = null
        var pending: Uri? = null
        var committed = false
        try {
            ensureActive()
            val bitmap = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            output = bitmap
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix(editorInputColorMatrix(tone)))
            }
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(source, 0f, 0f, paint)
            source.recycle()
            applyToneFinish(bitmap, canvas, tone) { ensureActive() }
            ensureActive()

            val destination = resolver.insert(Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
                put(MediaColumns.DISPLAY_NAME, "raya-tone-${UUID.randomUUID()}.jpg")
                put(MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaColumns.RELATIVE_PATH, "Pictures/Raya")
                put(MediaColumns.IS_PENDING, 1)
            }) ?: return@withContext ToneFailure.Save
            pending = destination
            val encoded = resolver.openOutputStream(destination, "w")?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
            }
            if (encoded != true) return@withContext ToneFailure.Save
            // Carry the editor's provenance marker into exported copies.
            val aiName = runCatching {
                resolver.openInputStream(sourceUri)?.use { input ->
                    val header = ByteArray(256 * 1024)
                    var read = 0
                    while (read < header.size) {
                        val count = input.read(header, read, header.size - read)
                        if (count <= 0) break
                        read += count
                    }
                    detectAiSource(header, read)?.displayName
                }
            }.getOrNull()
            if (aiName != null) {
                val marked = resolver.openFileDescriptor(destination, "rw")?.use { pfd ->
                    ExifInterface(pfd.fileDescriptor).apply {
                        setAttribute(ExifInterface.TAG_SOFTWARE, "Raya Gallery")
                        setAttribute(
                            ExifInterface.TAG_IMAGE_DESCRIPTION,
                            "Edited copy. Original was AI-generated ($aiName).",
                        )
                        saveAttributes()
                    }
                    true
                }
                if (marked != true) return@withContext ToneFailure.Save
            }
            ensureActive()
            committed = resolver.update(destination, ContentValues().apply {
                put(MediaColumns.IS_PENDING, 0)
            }, null, null) == 1
            if (committed) null else ToneFailure.Save
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            ToneFailure.Memory
        } catch (_: IllegalStateException) {
            ToneFailure.Save
        } catch (_: IOException) {
            ToneFailure.Save
        } catch (_: SecurityException) {
            ToneFailure.Save
        } catch (_: IllegalArgumentException) {
            ToneFailure.Save
        } finally {
            if (!source.isRecycled) source.recycle()
            output?.recycle()
            if (!committed) pending?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }
