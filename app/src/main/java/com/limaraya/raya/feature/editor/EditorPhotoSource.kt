package com.limaraya.raya.feature.editor

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.FileNotFoundException
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.max
import kotlin.math.roundToInt

internal data class EditorPhotoSize(val width: Int, val height: Int)

internal fun editorPhotoSize(width: Int, height: Int, limit: Int): EditorPhotoSize {
    require(width > 0 && height > 0 && limit > 0)
    val ratio = minOf(1.0, limit.toDouble() / max(width, height))
    return EditorPhotoSize(
        (width * ratio).roundToInt().coerceAtLeast(1),
        (height * ratio).roundToInt().coerceAtLeast(1),
    )
}

/** Limit worst-case square export (source + output) to part of the process heap. */
internal fun editorExportLimit(heapBytes: Long): Int =
    sqrt(heapBytes.coerceAtLeast(1) * 0.42 / 8.0).toInt().coerceIn(1200, 6000)

/** Cover the crop after straightening, without a different framing on export. */
internal fun editorStraightenCover(width: Float, height: Float, degrees: Float): Float {
    val angle = Math.toRadians(degrees.toDouble())
    val ratio = (width / height).coerceIn(0.01f, 100f)
    return (abs(cos(angle)) + abs(sin(angle)) * max(ratio, 1f / ratio))
        .toFloat().coerceAtLeast(1f)
}

/** [readBounds] only probes dimensions: BitmapFactory deliberately returns no bitmap. */
internal inline fun <T> decodeEditorFallback(
    limit: Int,
    maxDecodePixels: Long = Long.MAX_VALUE,
    readBounds: () -> EditorPhotoSize,
    readPixels: (sampleSize: Int) -> T?,
): T? {
    require(limit > 0 && maxDecodePixels > 0)
    val (width, height) = readBounds()
    if (width <= 0 || height <= 0) return null
    var sample = 1
    val longest = max(width, height).toLong()
    // Keep the normal quality-first power-of-two choice, but never let
    // BitmapFactory allocate a larger pixel count than the working budget.
    while (sample <= Int.MAX_VALUE / 2 &&
        (longest / (sample.toLong() * 2) >= limit || fallbackPixelCount(width, height, sample) > maxDecodePixels)
    ) sample *= 2
    if (fallbackPixelCount(width, height, sample) > maxDecodePixels) return null
    return readPixels(sample)
}

internal fun fallbackPixelCount(width: Int, height: Int, at: Int): Long =
    ((width.toLong() + at - 1) / at) * ((height.toLong() + at - 1) / at)

internal enum class PhotoLoadIssue { Access, Unsupported, Memory }

internal class EditorPhotoException(
    val issue: PhotoLoadIssue,
    cause: Throwable? = null,
) : Exception(cause)

/** The same source handling is shared by preview and full-quality export. */
internal fun decodeEditorPhoto(
    context: Context, uri: Uri, maxSide: Int, fallbackBudgetEdge: Int = maxSide,
): Bitmap {
    require(maxSide > 0 && fallbackBudgetEdge >= maxSide)
    val resolver = context.contentResolver
    val modernFailure = try {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val (width, height) = editorPhotoSize(info.size.width, info.size.height, maxSide)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            decoder.setTargetSize(width, height)
        }
    } catch (e: SecurityException) {
        throw EditorPhotoException(PhotoLoadIssue.Access, e)
    } catch (e: Exception) {
        e
    }

    // Older providers and codecs may only decode through BitmapFactory.
    val raw = try {
        decodeEditorFallback(
            limit = maxSide,
            // Power-of-two sampling can require a larger intermediate to avoid undershooting
            // the requested edge. Never exceed the original working memory budget.
            maxDecodePixels = fallbackBudgetEdge.toLong() * fallbackBudgetEdge,
            readBounds = {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openPhoto(resolver, uri).use { BitmapFactory.decodeStream(it, null, options) }
                EditorPhotoSize(options.outWidth, options.outHeight)
            },
            readPixels = { sample ->
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
                }
                openPhoto(resolver, uri).use { BitmapFactory.decodeStream(it, null, options) }
            },
        )
    } catch (e: SecurityException) {
        throw EditorPhotoException(PhotoLoadIssue.Access, e)
    } catch (e: FileNotFoundException) {
        throw EditorPhotoException(PhotoLoadIssue.Access, e)
    } catch (e: Exception) {
        throw EditorPhotoException(PhotoLoadIssue.Unsupported, e)
    } ?: throw EditorPhotoException(PhotoLoadIssue.Unsupported, modernFailure)
    val orientation = runCatching {
        openPhoto(resolver, uri).use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
    }
    val size = editorPhotoSize(raw.width, raw.height, maxSide)
    if (size.width != raw.width || size.height != raw.height) {
        matrix.postScale(size.width.toFloat() / raw.width, size.height.toFloat() / raw.height)
    }
    if (matrix.isIdentity) return raw
    return try {
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            .also { if (it !== raw) raw.recycle() }
    } catch (error: Throwable) {
        raw.recycle()
        throw error
    }
}

private fun openPhoto(resolver: ContentResolver, uri: Uri) =
    resolver.openInputStream(uri) ?: throw FileNotFoundException()
