package com.limaraya.raya.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Only gallery display may fall back to embedded thumbnails; exports use the editor source. */
internal data class RawPreview(val uri: Uri, val maxSide: Int, val revision: String, val allowProvider: Boolean = true)

internal fun MediaItem.galleryImageModel(maxSide: Int, allowProvider: Boolean = true): Any =
    if (rawFormat != null) RawPreview(uri, maxSide.coerceIn(64, 2560), "$generationModified:$dateModifiedSec:$sizeBytes", allowProvider)
    else uri

internal fun MediaItem.rawCacheSuffix(): String =
    if (rawFormat == null) "" else "-raw:$generationModified:$dateModifiedSec:$sizeBytes"

internal class RawPreviewKeyer : Keyer<RawPreview> {
    override fun key(data: RawPreview, options: Options): String =
        "raw-preview:${data.uri}:${data.maxSide}:${data.revision}:${data.allowProvider}"
}

private val rawPreviewDispatcher = Dispatchers.IO.limitedParallelism(2)

internal class RawPreviewFetcher(
    private val preview: RawPreview,
    private val resolver: ContentResolver,
) : Fetcher {
    override suspend fun fetch(): ImageFetchResult {
        // withContext may discard a decoded result on cancellation before
        // returning to Coil. Keep ownership until the handoff succeeds.
        var undelivered: Bitmap? = null
        return try {
            withContext(rawPreviewDispatcher) {
                val bitmap = readRawPreview(resolver, preview.uri, preview.maxSide, preview.allowProvider)
                    ?: throw IllegalArgumentException("No Android RAW decode or embedded JPEG preview")
                undelivered = bitmap
                ImageFetchResult(bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
            }.also { undelivered = null }
        } finally {
            undelivered?.recycle()
        }
    }

    class Factory : Fetcher.Factory<RawPreview> {
        override fun create(data: RawPreview, options: Options, imageLoader: ImageLoader): Fetcher =
            RawPreviewFetcher(data, options.context.contentResolver)
    }
}

/** Use the media provider for the grid, then the native renderer, then an EXIF JPEG. */
private fun readRawPreview(resolver: ContentResolver, uri: Uri, maxSide: Int, allowProvider: Boolean): Bitmap? {
    if (allowProvider && maxSide <= 512 && uri.authority == "media") {
        attemptRawPreview { resolver.loadThumbnail(uri, Size(maxSide, maxSide), null) }?.let { return it }
    }
    attemptRawPreview {
        decodeBoundedRawImage(ImageDecoder.createSource(resolver, uri), maxSide)
    }?.let { return it }

    return attemptRawPreview {
        resolver.openFileDescriptor(uri, "r")?.use { fd ->
            val exif = ExifInterface(fd.fileDescriptor)
            if (!isSafeRawPreviewRange(exif.thumbnailRange)) return@use null
            val jpeg = exif.thumbnail ?: return@use null
            if (jpeg.size > 8 * 1024 * 1024) return@use null
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            decodeBoundedRawImage(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(jpeg)), maxSide).let { bitmap ->
                // ImageDecoder respects the JPEG's own EXIF; use the parent RAW orientation
                // only when that JPEG has no EXIF orientation of its own.
                val ownOrientation = ExifInterface(jpeg.inputStream()).getAttribute(ExifInterface.TAG_ORIENTATION)
                if (ownOrientation != null) bitmap else rotateRawThumbnail(bitmap, orientation)
            }
        }
    }
}

private fun decodeBoundedRawImage(source: ImageDecoder.Source, maxSide: Int): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val scale = minOf(1.0, maxSide.toDouble() / maxOf(w, h))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        decoder.setTargetSize(
            (w * scale).roundToInt().coerceAtLeast(1),
            (h * scale).roundToInt().coerceAtLeast(1),
        )
    }

private inline fun <T> attemptRawPreview(read: () -> T?): T? = try {
    read()
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (denied: SecurityException) {
    throw denied
} catch (_: Exception) {
    null
}

private fun rotateRawThumbnail(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
        }
    }
    if (matrix.isIdentity) return bitmap
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        .also { if (it !== bitmap) bitmap.recycle() }
}
