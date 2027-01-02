package com.limaraya.raya.data

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/** Satu jejak privasi yang terdeteksi lokal di file. Ditandai merah ala Sirna. */
data class Trace(val label: String, val detail: String)

internal data class MediaInfo(
    val camera: String? = null,
    val lens: String? = null,
    val iso: String? = null,
    val aperture: String? = null,
    val shutter: String? = null,
    val focal: String? = null,
    val takenAt: String? = null,
    val software: String? = null,
    val location: String? = null,
    /** Nama sumber AI terdeteksi ("Gemini", "OpenAI", "AI", ...). */
    val aiName: String? = null,
    val aiEvidence: String? = null,
    val aiSource: AiSource? = null,
    val aiConfidence: AiConfidence? = null,
    val aiField: String? = null,
    val traces: List<Trace> = emptyList(),
    val aiProvenance: AiProvenance? = null,
    val editAttribution: EditAttribution? = null,
    /** False when the source header could not be read. Not a proof that a readable header exhausts metadata. */
    val sourceHeaderReadable: Boolean = false,
)

/**
 * Deteksi jejak lokal sederhana: EXIF GPS + penanda C2PA/XMP/IPTC/label AI
 * di header file. Ini bukan validasi C2PA penuh dan tidak membaca watermark
 * visual — batas itu disampaikan apa adanya di UI.
 */
/**
 * One untrusted-bytes parse stage. Failure means that stage's clue is
 * unavailable (the sheet already renders that honestly as unknown /
 * unreadable); it never means the whole Info sheet dies. Cancellation
 * is not a parse failure and always propagates.
 */
internal inline fun <T> parseStage(block: () -> T): T? = try {
    block()
} catch (cancel: CancellationException) {
    throw cancel
} catch (_: Exception) {
    null
} catch (_: StackOverflowError) {
    // Regex/container parsers over crafted headers can recurse on ICU.
    null
}

/** Unknown/failed header analysis must not poison the revision cache. */
internal fun infoBadgeObservation(parsedHeader: Result<AiDetection?>?, name: String): BadgeFlags? =
    parsedHeader?.let { parseStage { BadgeFlags(ai = thumbnailAiDetection(it.getOrThrow(), name) != null) } }

internal suspend fun readMediaInfo(context: Context, item: MediaItem): MediaInfo =
    withContext(Dispatchers.IO) {
        val traces = LinkedHashMap<String, Trace>()
        var info = MediaInfo()

        // Satu kali buka stream: header yang sama dipakai untuk
        // penanda metadata dan EXIF terstruktur.
        val header = parseStage {
            // URI original agar GPS EXIF tidak ter-redact scoped storage.
            context.contentResolver.openInputStream(originalMediaUri(context, item.uri))?.use { input ->
                input.readNBytesCompat(512 * 1024)
            }
        }
        var aiDetection: AiDetection? = null
        var badgeObservation: BadgeFlags? = null
        if (header != null) {
            // Header bytes are untrusted input. Each parse stage is
            // isolated so a pathological metadata block (regex blowup on
            // Android ICU, malformed container) degrades to "unknown
            // source" in the Info sheet instead of crashing it. This
            // tail previously ran unguarded in a LaunchedEffect.
            val parsedHeader = parseStage { Result.success(detectAiSource(header)) }
            val headerDetection = parsedHeader?.getOrNull()
            badgeObservation = infoBadgeObservation(parsedHeader, item.name)
            aiDetection = parseStage {
                thumbnailAiDetection(headerDetection, item.name) ?: headerDetection
            }
            parseStage { scanHeader(header, aiDetection = headerDetection) }
                ?.forEach { traces[it.label] = it }
        }

        // 2) EXIF terstruktur (foto saja).
        if (!item.isVideo && header != null) {
            parseStage {
                run {
                    val exif = ExifInterface(java.io.ByteArrayInputStream(header))
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.take(80)
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.take(80)
                    val camera = listOfNotNull(make, model).distinct()
                        .joinToString(" ").ifBlank { null }
                    val latLong = exif.latLong
                    val location = latLong?.let {
                        String.format(Locale.US, "%.5f, %.5f", it[0], it[1])
                    }
                    if (location != null) {
                        traces["Lokasi GPS"] = Trace(
                            "Lokasi GPS",
                            "Koordinat tersimpan di EXIF ($location)",
                        )
                    }
                    if (camera != null) {
                        traces.putIfAbsent(
                            "Info perangkat",
                            Trace("Info perangkat", "Merek/model kamera ada di EXIF"),
                        )
                    }
                    val software = exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim()
                        ?.take(120)?.ifBlank { null }
                    info = MediaInfo(
                        camera = camera,
                        lens = exif.getAttribute(ExifInterface.TAG_LENS_MODEL)?.trim()
                            ?.take(120)?.ifBlank { null },
                        iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                            ?.trim()?.take(16)?.ifBlank { null }?.let { "ISO $it" },
                        aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)
                            ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                            ?.let { "f/${trimNumber(it)}" },
                        shutter = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
                            ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                            ?.let { formatShutter(it) }?.ifBlank { null },
                        focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
                            ?.let { parseRational(it) }
                            ?.takeIf { it.isFinite() && it > 0 }
                            ?.let { "${trimNumber(it)} mm" },
                        takenAt = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                            ?.trim()?.take(32)?.ifBlank { null },
                        software = software,
                        editAttribution = describeEditAttribution(
                            software, parseStage { exif.getAttributeBytes(ExifInterface.TAG_XMP) },
                        ),
                        location = location,
                    )
                }
            }
        }
        val legacy = aiDetection ?: parseStage { detectAiSourceFromFileName(item.name) }
        val mediaTail = if (item.isVideo) readVideoMetadataTail(context, item.uri) else null
        val provenance = parseStage {
            describeAiProvenance(listOfNotNull(header, mediaTail), legacy, info.software)
        }
        if (header != null && header.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            badgeObservation?.let { cacheBadgeObservation(item, it) }
        }
        info.copy(
            aiName = aiDetection?.displayName,
            aiEvidence = aiDetection?.evidence,
            aiSource = aiDetection?.source,
            aiConfidence = aiDetection?.confidence,
            aiField = aiDetection?.field,
            traces = traces.values.toList(),
            aiProvenance = provenance,
            editAttribution = parseStage {
                mediaSoftwareAttribution(info.editAttribution, listOfNotNull(header, mediaTail), item.isVideo)
            } ?: info.editAttribution,
            sourceHeaderReadable = header != null && header.isNotEmpty(),
        )
    }

/** This tool reads only the bounded provenance blocks, not GPS/EXIF or pixels. */
internal suspend fun readAiCollectionLabel(context: Context, item: MediaItem): ObservedAiLabel? =
    runInterruptible(Dispatchers.IO) {
        val header = (try {
            context.contentResolver.openInputStream(item.uri)?.use { it.readNBytesCompat(512 * 1024) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { null })
        ?.takeIf { it.isNotEmpty() } ?: return@runInterruptible null
        val tail = if (item.isVideo) readVideoMetadataTail(context, item.uri) else null
        val parsedHeader = parseStage { Result.success(detectAiSource(header)) } ?: return@runInterruptible null
        val headerDetection = parsedHeader.getOrNull()
        val legacy = thumbnailAiDetection(headerDetection, item.name) ?: headerDetection
        val software = if (item.isVideo) null else parseStage {
            ExifInterface(java.io.ByteArrayInputStream(header)).getAttribute(ExifInterface.TAG_SOFTWARE)
        }
        if (Thread.currentThread().isInterrupted) throw CancellationException("Scan cancelled")
        val parsedProvenance = parseStage { Result.success(describeAiProvenance(listOfNotNull(header, tail), legacy, software)) }
            ?: return@runInterruptible null
        val group = parsedProvenance.getOrNull()?.let(::aiCollectionGroup)
        if (Thread.currentThread().isInterrupted) throw CancellationException("Scan cancelled")
        cacheBadgeObservation(item, BadgeFlags(ai = group != null ||
            thumbnailAiDetection(headerDetection, item.name) != null))
        ObservedAiLabel(group)
    }

/** Some MP4/MOV encoders append metadata after the video data. Details only. */
private fun readVideoMetadataTail(context: Context, uri: Uri): ByteArray? = parseStage {
    val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return@parseStage null
    android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input ->
        val channel = input.channel
        val size = channel.size()
        if (size <= 512 * 1024) return@use null
        channel.position(size - 256 * 1024)
        input.readNBytesCompat(256 * 1024)
    }
}

/** Neutral AI badge observation; GPS remains available in full metadata review. */
data class BadgeFlags(val ai: Boolean = false)

/** Different bounded readers may see different portions of the same revision. */
internal fun mergeBadgeObservation(previous: BadgeFlags?, next: BadgeFlags): BadgeFlags =
    BadgeFlags(ai = previous?.ai == true || next.ai)

// Cache LRU hasil pindai badge: grid hanya memindai sel yang terlihat,
// dan item yang sama tidak dibaca ulang saat scroll bolak-balik.
// Kunci menyertakan ukuran+tanggal ubah supaya file yang diganti
// (edit eksternal) tidak memakai hasil lama.
internal data class BadgeRevisionKey(
    val uri: String,
    val bytes: Long,
    val added: Long,
    val generation: Long,
    val modified: Long,
    val video: Boolean,
    val sourceName: String = "",
)

internal fun badgeRevisionKey(item: MediaItem) =
    BadgeRevisionKey(item.key, item.sizeBytes, item.dateAddedSec, item.generationModified,
        item.dateModifiedSec, item.isVideo, item.name)

private val badgeCache = object : LinkedHashMap<BadgeRevisionKey, BadgeFlags>(256, 0.75f, true) {
    // Only booleans and revision keys, never photos, coordinates or raw metadata.
    override fun removeEldestEntry(eldest: Map.Entry<BadgeRevisionKey, BadgeFlags>) = size > 4096
}

/** Cache lookup has no I/O; safe even while scrolling or saving power. */
internal fun cachedBadgeFlags(key: BadgeRevisionKey): BadgeFlags? =
    synchronized(badgeCache) { badgeCache[key] }

internal fun knownBadgeFlags(key: BadgeRevisionKey): BadgeFlags =
    cachedBadgeFlags(key) ?: BadgeFlags()

internal fun clearBadgeObservations() = synchronized(badgeCache) { badgeCache.clear() }

internal fun cacheBadgeObservation(item: MediaItem, flags: BadgeFlags) {
    if (item.id < 0 || item.uri.authority != "media" || item.trashed) return
    val key = badgeRevisionKey(item)
    synchronized(badgeCache) {
        badgeCache[key] = mergeBadgeObservation(badgeCache[key], flags)
    }
}

/** Lightweight AI badge scan, separate from full GPS/metadata review. */
suspend fun scanBadgeFlags(context: Context, item: MediaItem): BadgeFlags {
    val key = badgeRevisionKey(item)
    cachedBadgeFlags(key)?.let { return it }
    if (thumbnailAiDetection(null, item.name) != null) return BadgeFlags(ai = true)
    val flags = runInterruptible(Dispatchers.IO) {
        // Another cell may have finished while this scan was queued.
        cachedBadgeFlags(key)?.let { return@runInterruptible it }
        val header = try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                input.readNBytesCompat(128 * 1024)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }?.takeIf { it.isNotEmpty() } ?: return@runInterruptible null

        // Low-confidence hints also receive the neutral AI badge. No GPS
        // marker or EXIF parse is needed on the settled thumbnail viewport.
        // A parse failure is a failed read, not a negative finding:
        // return null so it is never cached as "not AI". A null
        // detection from a successful parse is a real negative.
        val parsed = parseStage { Result.success(detectAiSource(header)) }
            ?: return@runInterruptible null
        BadgeFlags(ai = thumbnailAiDetection(parsed.getOrNull(), item.name) != null)
    } ?: return knownBadgeFlags(key)
    // Failed reads are never cached as negative findings.
    currentCoroutineContext().ensureActive()
    cacheBadgeObservation(item, flags)
    return cachedBadgeFlags(key) ?: flags
}

/** Pindai ulang file hasil Share Aman: jejak yang masih tersisa. */
suspend fun scanUriTraces(context: Context, uri: Uri): List<Trace> =
    withContext(Dispatchers.IO) {
        val traces = LinkedHashMap<String, Trace>()
        val header = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readNBytesCompat(512 * 1024)
            }
        }.getOrNull()
        if (header == null || header.isEmpty()) {
            return@withContext listOf(Trace("Verification unavailable", "Output header could not be read"))
        }
        val scanned = parseStage { scanHeader(header) }
        if (scanned == null) {
            traces["Verification unavailable"] =
                Trace("Verification unavailable", "Output header could not be checked")
        } else {
            scanned.forEach { traces[it.label] = it }
        }
        runCatching {
            val exif = ExifInterface(java.io.ByteArrayInputStream(header))
            if (exif.latLong != null) {
                traces["Lokasi GPS"] = Trace("Lokasi GPS", "Koordinat masih ada di EXIF")
            }
            if (listOf(ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL,
                    ExifInterface.TAG_LENS_MODEL, ExifInterface.TAG_SOFTWARE).any {
                    !exif.getAttribute(it).isNullOrBlank()
                }) {
                traces["Info perangkat"] = Trace("Info perangkat", "Merek/model kamera ada di EXIF")
            }
            if (listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME,
                    ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER,
                    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_FOCAL_LENGTH,
                    ExifInterface.TAG_WHITE_BALANCE, ExifInterface.TAG_FLASH).any {
                    !exif.getAttribute(it).isNullOrBlank()
                }) {
                traces["Capture details"] = Trace("Capture details", "Date or capture settings remain in EXIF")
            }
        }.onFailure {
            traces["Verification unavailable"] = Trace("Verification unavailable", "EXIF could not be fully checked")
        }
        traces.values.toList()
    }

internal fun scanHeader(
    header: ByteArray,
    length: Int = header.size,
    aiDetection: AiDetection? = detectAiSource(header, length),
): List<Trace> {
    // Pencarian byte ASCII case-insensitive langsung di buffer:
    // tanpa String Latin-1 + lowercase copy (2x alokasi sebesar
    // header per berkas — berat saat dashboard memindai ribuan item).
    val out = ArrayList<Trace>()
    fun has(pattern: String): Boolean = containsAsciiIgnoreCase(header, length, pattern)
    if (aiDetection != null) {
        if (aiDetection.source == AiSource.Generic) {
            out += Trace(
                "Label AI / C2PA",
                "Content Credentials / penanda AI terdeteksi di file",
            )
        } else {
            out += Trace(
                "AI · ${aiDetection.displayName}",
                "Sumber AI terdeteksi dari metadata (${aiDetection.evidence})",
            )
        }
    }
    if (has("http://ns.adobe.com/xap/1.0/") || has("<x:xmpmeta")) {
        out += Trace("Metadata XMP", "Blok XMP tersimpan di file")
    }
    if (has("photoshop 3.0") || (has("8bim") && has("iptc"))) {
        out += Trace("Metadata IPTC", "Blok IPTC/Photoshop tersimpan di file")
    }
    // Hanya penanda GPS tekstual spesifik (XMP). Heuristik lama
    // ("exif" + "gps" di mana pun) false-positive dari byte acak
    // data piksel terkompresi; GPS EXIF biner dideteksi terstruktur
    // lewat ExifInterface.latLong oleh pemanggil.
    if (hasGpsHeaderMarker(header, length)) {
        out += Trace("Lokasi GPS", "Penanda GPS ditemukan di metadata file")
    }
    return out
}

/** Match only explicit textual GPS fields; used by grid and full review. */
internal fun hasGpsHeaderMarker(header: ByteArray, length: Int = header.size): Boolean =
    containsAsciiIgnoreCase(header, length, "gpslatitude") ||
        containsAsciiIgnoreCase(header, length, "gpslongitude") ||
        containsAsciiIgnoreCase(header, length, "gpsposition")

private fun containsAsciiIgnoreCase(
    haystack: ByteArray,
    length: Int,
    needle: String,
): Boolean {
    val n = needle.length
    val limit = minOf(length, haystack.size) - n
    if (limit < 0) return false
    val first = needle[0].lowercaseChar().code
    for (i in 0..limit) {
        var b = haystack[i].toInt() and 0xFF
        if (b in 65..90) b += 32
        if (b != first) continue
        var matched = true
        for (j in 1 until n) {
            var c = haystack[i + j].toInt() and 0xFF
            if (c in 65..90) c += 32
            if (c != needle[j].lowercaseChar().code) {
                matched = false
                break
            }
        }
        if (matched) return true
    }
    return false
}

private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
    val buffer = ByteArray(max)
    var total = 0
    while (total < max) {
        val read = read(buffer, total, max - total)
        if (read <= 0) break
        total += read
    }
    return if (total == max) buffer else buffer.copyOf(total)
}

internal fun trimNumber(value: Double): String = when {
    !value.isFinite() -> ""
    value == value.roundToInt().toDouble() -> value.roundToInt().toString()
    else -> String.format(Locale.US, "%.1f", value)
}

internal fun formatShutter(seconds: Double): String = when {
    !seconds.isFinite() || seconds <= 0 -> ""
    seconds >= 1 -> "${trimNumber(seconds)} dtk"
    else -> "1/${(1 / seconds).roundToInt()} dtk"
}

internal fun parseRational(raw: String): Double? {
    val parts = raw.trim().split("/")
    val value = if (parts.size == 2) {
        val num = parts[0].toDoubleOrNull() ?: return null
        val den = parts[1].toDoubleOrNull() ?: return null
        if (den == 0.0) return null else num / den
    } else {
        raw.toDoubleOrNull() ?: return null
    }
    // "Infinity"/"NaN" EXIF text parses as a Double; one bad field must
    // drop only itself, not throw and blank the whole EXIF block.
    return value.takeIf { it.isFinite() }
}
