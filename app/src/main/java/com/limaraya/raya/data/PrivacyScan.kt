package com.limaraya.raya.data

import android.content.Context
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Hasil pindai privasi seluruh library, murni lokal.
 *
 * @param total jumlah item yang diminta dipindai.
 * @param withGps item dengan jejak lokasi GPS terdeteksi.
 * @param withAiLabel item dengan label AI / C2PA terdeteksi.
 * @param perAlbum lima album dengan item berjejak terbanyak
 *   (nama album to jumlah item berjejak), urut menurun.
 * @param scanned jumlah item yang sudah dicoba, termasuk yang headernya tidak terbaca.
 * @param unreadable item tanpa header yang bisa dipindai; bukan bukti bebas jejak.
 */
data class PrivacyReport(
    val total: Int,
    val withGps: Int,
    val withAiLabel: Int,
    val perAlbum: List<Pair<String, Int>>,
    val scanned: Int,
    val unreadable: Int = 0,
) {
    val readable: Int get() = scanned - unreadable
}

private const val HEADER_BYTES = 128 * 1024
private const val PARALLELISM = 6

/** Scans file headers only; onProgress runs on an I/O thread. */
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

    var scanned = 0
    val progressLock = Any()
    val unreadable = AtomicInteger(0)
    val withGps = AtomicInteger(0)
    val withAiLabel = AtomicInteger(0)
    val albumTraced = ConcurrentHashMap<String, AtomicInteger>()
    val resolver = context.contentResolver
    val workers = minOf(PARALLELISM, total)

    // A fixed worker pool avoids retaining one waiting coroutine per file.
    coroutineScope {
        repeat(workers) { worker ->
            launch {
                for (index in worker until total step workers) {
                    ensureActive()
                    val item = items[index]
                    val inspection = scanItemLabels(context, resolver, item)
                    if (!inspection.readable) unreadable.incrementAndGet()
                    val labels = inspection.labels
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
                    synchronized(progressLock) {
                        scanned++
                        if (scanned % 16 == 0 || scanned == total) onProgress(scanned, total)
                    }
                }
            }
        }
    }

    PrivacyReport(
        total = total,
        withGps = withGps.get(),
        withAiLabel = withAiLabel.get(),
        perAlbum = albumTraced.entries
            .map { it.key to it.value.get() }
            .sortedByDescending { it.second }
            .take(5),
        scanned = scanned,
        unreadable = unreadable.get(),
    )
}

/**
 * Label jejak satu item dari satu kali buka stream: penanda header plus
 * EXIF GPS terstruktur (foto saja) dari byte header yang sama.
 */
private data class PrivacyHeaderInspection(val readable: Boolean, val labels: Set<String>)

private fun scanItemLabels(
    context: Context,
    resolver: android.content.ContentResolver,
    item: MediaItem,
): PrivacyHeaderInspection {
    val labels = LinkedHashSet<String>()
    try {
        var headerLength = 0
        // URI original agar GPS EXIF tidak ter-redact scoped storage.
        val header = resolver.openInputStream(originalMediaUri(context, item.uri))?.use { input ->
            val buffer = ByteArray(HEADER_BYTES)
            var total = 0
            while (total < HEADER_BYTES) {
                val read = input.read(buffer, total, HEADER_BYTES - total)
                if (read <= 0) break
                total += read
            }
            headerLength = total
            buffer
        } ?: return PrivacyHeaderInspection(false, emptySet())

        if (headerLength <= 0) return PrivacyHeaderInspection(false, emptySet())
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
        // Izin dicabut, file hilang atau header rusak: berbeda dari
        // pemeriksaan yang selesai tanpa temuan. Jangan memberi rasa aman palsu.
        return PrivacyHeaderInspection(false, emptySet())
    }
    return PrivacyHeaderInspection(true, labels)
}
