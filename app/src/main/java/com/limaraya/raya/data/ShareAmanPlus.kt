package com.limaraya.raya.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

/**
 * Salinan berbagi sesuai mode + toggle granular di [RayaSettings].
 *
 * - [ShareMode.Asli]: tidak ditangani di sini, kembalikan null
 *   (pemanggil mengirim file asli apa adanya).
 * - [ShareMode.Aman]: foto di-decode + encode ulang sehingga metadata
 *   tidak ikut, lalu kategori yang toggle strip-nya MATI ditulis kembali
 *   sebisa mungkin (GPS dan EXIF perangkat, khusus keluaran JPEG).
 *   Bila semua toggle strip mati, salinan tetap dibuat bersih dengan nama
 *   netral bila `stripFileName` menyala — tidak pernah mengembalikan asli.
 * - [ShareMode.AmanPlus]: strip semua kategori tanpa kecuali, resize sisi
 *   terpanjang ke `amanPlusMaxSide`, kualitas `amanPlusQuality`, format
 *   `amanPlusFormat`.
 *
 * Video selalu null: membersihkan metadata video lokal tanpa meng-encode
 * ulang belum bisa dilakukan jujur di sini; pemanggil memberi peringatan.
 * File asli tidak pernah disentuh. Salinan di `cacheDir/share`, orientasi
 * dipertahankan, lalu dipindai ulang dan [SafeCopy.remainingTraces] diisi
 * apa adanya (termasuk jejak yang sengaja dipertahankan toggle).
 *
 * Batas jujur:
 * - XMP/IPTC/C2PA/label AI tidak bisa ditulis kembali sesudah encode ulang
 *   dengan library yang ada, jadi kategori itu selalu ter-strip di mode
 *   Aman walau toggle-nya mati. GPS/EXIF perangkat hanya bisa ditulis
 *   kembali ke JPEG; keluaran PNG/WebP selalu bersih.
 * - Mode Aman membatasi sisi terpanjang 4096px agar tidak OOM (sama
 *   seperti [makeSafeCopy]); Aman+ mengikuti `amanPlusMaxSide`.
 * - GIF menjadi gambar diam (frame pertama); watermark visual di piksel
 *   tidak hilang dengan cara ini.
 */
suspend fun makeShareCopy(
    context: Context,
    item: MediaItem,
    mode: ShareMode,
    settings: RayaSettings,
): SafeCopy? = withContext(Dispatchers.IO) {
    if (mode == ShareMode.Asli || item.isVideo) return@withContext null
    runCatching {
        val resolver = context.contentResolver
        val plus = mode == ShareMode.AmanPlus

        // --- Baca EXIF asli sekali: orientasi + kategori yang mungkin
        // dipertahankan. Nilai disimpan di memori, file asli tidak diubah.
        var orientation = ExifInterface.ORIENTATION_NORMAL
        var latLong: DoubleArray? = null
        var gpsAltitude: String? = null
        val deviceTags = LinkedHashMap<String, String>()
        runCatching {
            resolver.openInputStream(item.uri)?.use { input ->
                val exif = ExifInterface(input)
                orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
                latLong = exif.latLong
                gpsAltitude = exif.getAttribute(ExifInterface.TAG_GPS_ALTITUDE)
                DEVICE_EXIF_TAGS.forEach { tag ->
                    exif.getAttribute(tag)?.takeIf { it.isNotBlank() }
                        ?.let { deviceTags[tag] = it }
                }
            }
        }

        // --- Tentukan format + batas sisi keluaran.
        val format = when {
            plus -> when (settings.amanPlusFormat) {
                ShareFormat.Jpeg -> OutFormat.Jpeg
                ShareFormat.WebP -> OutFormat.WebP
                ShareFormat.Png -> OutFormat.Png
                ShareFormat.Asli -> asliFormat(item)
            }
            else -> asliFormat(item)
        }
        // Cap 4096: 8192 persegi = bitmap 256 MB, OOM di HP kelas menengah.
        val maxSide = if (plus) settings.amanPlusMaxSide.coerceIn(320, 4096) else 4096
        val quality = if (plus) settings.amanPlusQuality.coerceIn(1, 100) else 95

        // --- Decode hemat memori (sample mendekati target), tegakkan
        // orientasi, lalu resize persis ke batas bila masih lebih besar.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(item.uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        // Decode tidak pernah melebihi maxSide (skema lama: hampir
        // 2x maxSide, foto 8000x8000 untuk target 4096 = OOM).
        while (sample < 128 &&
            maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bitmap = resolver.openInputStream(item.uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null

        val oriented = applyShareOrientation(bitmap, orientation)
        if (oriented !== bitmap) bitmap.recycle()
        bitmap = oriented
        if (maxOf(bitmap.width, bitmap.height) > maxSide) {
            val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height)
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }
        // PNG transparan ke JPEG: ratakan ke putih, bukan hitam.
        if (format == OutFormat.Jpeg && bitmap.hasAlpha()) {
            val flat = Bitmap.createBitmap(
                bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888,
            )
            android.graphics.Canvas(flat).apply {
                drawColor(android.graphics.Color.WHITE)
                drawBitmap(bitmap, 0f, 0f, null)
            }
            bitmap.recycle()
            bitmap = flat
        }

        // --- Tulis salinan ke cache/share dengan nama sesuai toggle.
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach {
            if (it.lastModified() < System.currentTimeMillis() - 3_600_000) it.delete()
        }
        val name = shareFileName(item, format.extension, settings.stripFileName)
        val file = File(dir, name)
        val written = try {
            FileOutputStream(file).use { out ->
                bitmap.compress(format.compressFormat, quality, out)
            }
        } finally {
            bitmap.recycle()
        }
        if (!written || file.length() == 0L) {
            file.delete()
            return@runCatching null
        }

        // --- Mode Aman granular: tulis kembali kategori yang toggle
        // strip-nya mati (JPEG saja). Aman+ tidak pernah menulis kembali.
        // Semua toggle mati = salinan bersih penuh (keputusan fail-safe
        // privasi), jadi penulisan kembali hanya bila ada toggle menyala.
        val anyStripOn = settings.stripGps || settings.stripDeviceExif ||
            settings.stripXmpIptc || settings.stripAiLabel
        if (!plus && anyStripOn && format == OutFormat.Jpeg) {
            val keepGps = !settings.stripGps && latLong != null
            val keepDevice = !settings.stripDeviceExif && deviceTags.isNotEmpty()
            if (keepGps || keepDevice) {
                runCatching {
                    val out = ExifInterface(file.absolutePath)
                    if (keepDevice) {
                        deviceTags.forEach { (tag, value) -> out.setAttribute(tag, value) }
                    }
                    if (keepGps) {
                        out.setLatLong(latLong!![0], latLong!![1])
                        gpsAltitude?.let {
                            out.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, it)
                        }
                    }
                    out.saveAttributes()
                }
            }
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

private enum class OutFormat(val extension: String, val compressFormat: Bitmap.CompressFormat) {
    Jpeg("jpg", Bitmap.CompressFormat.JPEG),
    // WEBP_LOSSY tersedia sejak API 30 (= minSdk Raya).
    WebP("webp", Bitmap.CompressFormat.WEBP_LOSSY),
    Png("png", Bitmap.CompressFormat.PNG),
}

private fun asliFormat(item: MediaItem): OutFormat = when {
    item.mimeType.equals("image/png", ignoreCase = true) -> OutFormat.Png
    item.mimeType.equals("image/webp", ignoreCase = true) -> OutFormat.WebP
    else -> OutFormat.Jpeg
}

/** Nama netral acak bila stripFileName; selain itu nama asli (disanitasi). */
private fun shareFileName(item: MediaItem, extension: String, stripFileName: Boolean): String {
    // Sufiks unik selalu: dua foto bernama sama dari album berbeda
    // dalam satu batch tidak boleh saling menimpa salinannya.
    val unique = System.nanoTime().toString(36)
    if (stripFileName) {
        return "raya_${unique}_${Random.nextInt(100000, 999999)}.$extension"
    }
    val base = item.name.substringBeforeLast('.', item.name)
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trim('.', '_')
        .ifBlank { "raya" }
    return "${base}_$unique.$extension"
}

private val DEVICE_EXIF_TAGS = listOf(
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_SOFTWARE,
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_DATETIME,
    ExifInterface.TAG_LENS_MODEL,
    ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
    ExifInterface.TAG_FOCAL_LENGTH,
    ExifInterface.TAG_FLASH,
    ExifInterface.TAG_WHITE_BALANCE,
)

private fun applyShareOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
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
