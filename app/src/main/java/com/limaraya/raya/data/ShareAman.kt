package com.limaraya.raya.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

data class SafeCopy(
    val uri: Uri,
    val fileName: String,
    /** Jejak yang masih terdeteksi sesudah dibersihkan; kosong = bersih. */
    val remainingTraces: List<Trace>,
)

/**
 * Share Aman (mode Aman): salinan foto hasil decode + encode ulang sehingga
 * EXIF/GPS/XMP/IPTC/C2PA tidak ikut, nama file dinetralkan, orientasi
 * dipertahankan. File asli tidak disentuh. Sesudah dibuat, salinan dipindai
 * ulang dan hasilnya dilaporkan apa adanya.
 *
 * Batas jujur: sisi terpanjang dibatasi 4096px agar tidak OOM; watermark
 * visual yang menempel di piksel tidak hilang dengan cara ini; video belum
 * bisa dibersihkan lokal (dikirim apa adanya dengan peringatan di UI).
 */
suspend fun makeSafeCopy(context: Context, item: MediaItem): SafeCopy? =
    withContext(Dispatchers.IO) {
        if (item.isVideo) return@withContext null
        runCatching {
            val resolver = context.contentResolver

            val orientation = runCatching {
                resolver.openInputStream(item.uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            // Decode tidak pernah melebihi MAX_SIDE: skema lama bisa
            // mendekode 8000x8000 (256 MB) untuk target 4096 lalu OOM.
            while (sample < 128 &&
                maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE
            ) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bitmap = resolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            val oriented = applyOrientation(bitmap, orientation)
            if (oriented !== bitmap) bitmap.recycle()
            bitmap = oriented
            if (maxOf(bitmap.width, bitmap.height) > MAX_SIDE) {
                val scale = MAX_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height)
                val scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }

            val isPng = item.mimeType.equals("image/png", ignoreCase = true)
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            // Bersihkan salinan lama agar cache tidak menumpuk.
            dir.listFiles()?.forEach { if (it.lastModified() < System.currentTimeMillis() - 3_600_000) it.delete() }
            // Nama unik per salinan: batch berbagi tidak boleh saling
            // menimpa berkas yang masih dirujuk daftar URI.
            val name = "raya_${System.nanoTime().toString(36)}" +
                "_${Random.nextInt(100000, 999999)}.${if (isPng) "png" else "jpg"}"
            val file = File(dir, name)
            val written = try {
                FileOutputStream(file).use { out ->
                    if (isPng) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } else {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    }
                }
            } finally {
                bitmap.recycle()
            }
            if (!written || file.length() == 0L) {
                file.delete()
                return@runCatching null
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            SafeCopy(uri = uri, fileName = name, remainingTraces = scanUriTraces(context, uri))
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            null
        }
    }

private const val MAX_SIDE = 4096

private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f); matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f); matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    return runCatching {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
}
