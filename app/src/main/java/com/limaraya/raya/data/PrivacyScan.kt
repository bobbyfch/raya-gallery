package com.limaraya.raya.data

import android.content.Context
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/**
 * Hasil pindai privasi seluruh library, murni lokal.
 *
 * @param total jumlah item yang diminta dipindai.
 * @param withGps item dengan jejak lokasi GPS terdeteksi.
 * @param withAiLabel item dengan label AI / C2PA terdeteksi.
 * @param perAlbum lima album dengan item berjejak terbanyak
 *   (nama album to jumlah item berjejak), urut menurun.
 * @param scanned item yang benar-benar selesai diperiksa headernya.
 *   Item yang gagal dibuka tetap dihitung scanned (sudah dicoba) tetapi
 *   tidak menyumbang jejak apa pun — angka ini jujur apa adanya.
 */
data class PrivacyReport(
    val total: Int,
    val withGps: Int,
    val withAiLabel: Int,
    val perAlbum: List<Pair<String, Int>>,
    val scanned: Int,
)

/** Header yang dibaca per file; metadata foto/video praktis selalu di awal. */
// 128 KB cukup: EXIF/XMP/C2PA praktis selalu di segmen awal berkas.
// 256 KB x 4.808 item = 1,2 GB dibaca untuk satu dashboard.
private const val HEADER_BYTES = 128 * 1024

/** Paralelisme terbatas: cukup cepat untuk ribuan item, tidak membanjiri I/O. */
private const val PARALLELISM = 6

/**
 * Pindai jejak privasi (GPS, label AI/C2PA, XMP/IPTC) untuk banyak item.
 *
 * - Lokal sepenuhnya, nol jaringan.
 * - Hanya membaca header (maks [HEADER_BYTES] per file), tidak pernah
 *   decode bitmap, jadi aman untuk 4.808+ item tanpa OOM.
 * - Bisa dibatalkan: membatalkan coroutine pemanggil menghentikan pindai
 *   (CancellationException diteruskan, bukan ditelan).
 * - [onProgress] dipanggil dari thread I/O dengan (selesai, total);
 *   pemanggil yang menulis state Compose aman karena snapshot state
 *   thread-safe, tetapi jangan sentuh View dari callback ini.
 *
 * Batas jujur: deteksi memakai penanda header + EXIF GPS yang sama dengan
 * [readMediaInfo]. GPS yang tersimpan jauh di luar header (jarang) atau
 * watermark visual di piksel tidak terdeteksi cara ini.
 */
suspend fun scanPrivacy(
    context: Context,
    items: List<MediaItem>,
    onProgress: (Int, Int) -> Unit,
): PrivacyReport = withContext(Dispatchers.IO) {
    val total = items.size
    if (total == 0) {
        onProgress(0, 0)
        return@withContext PrivacyReport(0, 0, 0, emptyList(), 0)
    }

    val scanned = AtomicInteger(0)
    val lastReported = AtomicInteger(0)
    val withGps = AtomicInteger(0)
    val withAiLabel = AtomicInteger(0)
    val albumTraced = ConcurrentHashMap<String, AtomicInteger>()
    val semaphore = Semaphore(PARALLELISM)
    val resolver = context.contentResolver

    coroutineScope {
        items.map { item ->
            async {
                semaphore.withPermit {
                    coroutineContext.ensureActive()
                    val labels = scanItemLabels(resolver, item)
                    if (labels.isNotEmpty()) {
                        if (labels.any { it == "Lokasi GPS" }) withGps.incrementAndGet()
                        if (labels.any { it.startsWith("AI") || it.contains("C2PA") }) {
                            withAiLabel.incrementAndGet()
                        }
                        albumTraced
                            .computeIfAbsent(item.bucketName.ifBlank { "Tanpa album" }) {
                                AtomicInteger(0)
                            }
                            .incrementAndGet()
                    }
                    val done = scanned.incrementAndGet()
                    // Progress berkala + monoton: callback dari banyak
                    // thread tidak boleh melaporkan angka mundur.
                    if (done % 16 == 0 || done == total) {
                        var prev = lastReported.get()
                        while (done > prev &&
                            !lastReported.compareAndSet(prev, done)
                        ) {
                            prev = lastReported.get()
                        }
                        if (done >= lastReported.get()) onProgress(done, total)
                    }
                }
            }
        }.awaitAll()
    }

    PrivacyReport(
        total = total,
        withGps = withGps.get(),
        withAiLabel = withAiLabel.get(),
        perAlbum = albumTraced.entries
            .map { it.key to it.value.get() }
            .sortedByDescending { it.second }
            .take(5),
        scanned = scanned.get(),
    )
}

/**
 * Label jejak satu item dari satu kali buka stream: penanda header plus
 * EXIF GPS terstruktur (foto saja) dari byte header yang sama.
 */
private fun scanItemLabels(
    resolver: android.content.ContentResolver,
    item: MediaItem,
): Set<String> {
    val labels = LinkedHashSet<String>()
    try {
        var headerLength = 0
        val header = resolver.openInputStream(item.uri)?.use { input ->
            val buffer = ByteArray(HEADER_BYTES)
            var total = 0
            while (total < HEADER_BYTES) {
                val read = input.read(buffer, total, HEADER_BYTES - total)
                if (read <= 0) break
                total += read
            }
            headerLength = total
            buffer
        } ?: return labels

        scanHeader(header, headerLength).forEach { labels += it.label }

        if (!item.isVideo && "Lokasi GPS" !in labels) {
            runCatching {
                val exif = ExifInterface(
                    ByteArrayInputStream(header, 0, headerLength),
                )
                if (exif.latLong != null) labels += "Lokasi GPS"
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // File tidak terbaca (izin dicabut, file hilang): tanpa jejak,
        // tetap dihitung scanned oleh pemanggil. Bukan alasan menggagalkan
        // seluruh pindai ribuan item.
    }
    return labels
}
