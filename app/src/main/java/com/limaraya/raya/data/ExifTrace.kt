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
internal suspend fun readMediaInfo(context: Context, item: MediaItem): MediaInfo =
    withContext(Dispatchers.IO) {
        val traces = LinkedHashMap<String, Trace>()
        var info = MediaInfo()

        // Satu kali buka stream: header yang sama dipakai untuk
        // penanda metadata dan EXIF terstruktur.
        val header = runCatching {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                input.readNBytesCompat(512 * 1024)
            }
        }.getOrNull()
        var aiDetection: AiDetection? = null
        if (header != null) {
            val headerDetection = detectAiSource(header)
            aiDetection = thumbnailAiDetection(headerDetection, item.name) ?: headerDetection
            scanHeader(header, aiDetection = headerDetection).forEach { traces[it.label] = it }
        }

        // 2) EXIF terstruktur (foto saja).
        if (!item.isVideo && header != null) {
            runCatching {
                run {
                    val exif = ExifInterface(java.io.ByteArrayInputStream(header))
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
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
                    val software = exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim()?.ifBlank { null }
                    info = MediaInfo(
                        camera = camera,
                        lens = exif.getAttribute(ExifInterface.TAG_LENS_MODEL)?.trim()
                            ?.ifBlank { null },
                        iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                            ?.trim()?.ifBlank { null }?.let { "ISO $it" },
                        aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)
                            ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                            ?.let { "f/${trimNumber(it)}" },
                        shutter = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
                            ?.toDoubleOrNull()?.let { formatShutter(it) },
                        focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
                            ?.let { parseRational(it) }?.let { "${trimNumber(it)} mm" },
                        takenAt = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                        software = software,
                        editAttribution = describeEditAttribution(
                            software, runCatching { exif.getAttributeBytes(ExifInterface.TAG_XMP) }.getOrNull(),
                        ),
                        location = location,
                    )
                }
            }
        }
        val legacy = aiDetection ?: detectAiSourceFromFileName(item.name)
        val mediaTail = if (item.isVideo) readVideoMetadataTail(context, item.uri) else null
        val provenance = describeAiProvenance(listOfNotNull(header, mediaTail), legacy, info.software)
        if (header != null && header.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            cacheBadgeObservation(item, true, true, BadgeFlags(
                gps = info.location != null || hasGpsHeaderMarker(header),
                ai = thumbnailAiDetection(aiDetection, item.name) != null,
            ))
        }
        info.copy(
            aiName = aiDetection?.displayName,
            aiEvidence = aiDetection?.evidence,
            aiSource = aiDetection?.source,
            aiConfidence = aiDetection?.confidence,
            aiField = aiDetection?.field,
            traces = traces.values.toList(),
            aiProvenance = provenance,
            editAttribution = mediaSoftwareAttribution(info.editAttribution, listOfNotNull(header, mediaTail), item.isVideo),
            sourceHeaderReadable = header != null && header.isNotEmpty(),
        )
    }

/** This tool reads only the bounded provenance blocks, not GPS/EXIF or pixels. */
internal suspend fun readAiCollectionLabel(context: Context, item: MediaItem): ObservedAiLabel? =
    withContext(Dispatchers.IO) {
        val header = runCatching {
            context.contentResolver.openInputStream(item.uri)?.use { it.readNBytesCompat(512 * 1024) }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return@withContext null
        val tail = if (item.isVideo) readVideoMetadataTail(context, item.uri) else null
        val headerDetection = detectAiSource(header)
        val legacy = thumbnailAiDetection(headerDetection, item.name) ?: headerDetection
        val software = if (item.isVideo) null else runCatching {
            ExifInterface(java.io.ByteArrayInputStream(header)).getAttribute(ExifInterface.TAG_SOFTWARE)
        }.getOrNull()
        currentCoroutineContext().ensureActive()
        cacheBadgeObservation(item, false, true,
            BadgeFlags(ai = thumbnailAiDetection(headerDetection, item.name) != null))
        ObservedAiLabel(describeAiProvenance(listOfNotNull(header, tail), legacy, software)?.let(::aiCollectionGroup))
    }

/** Some MP4/MOV encoders append metadata after the video data. Details only. */
private fun readVideoMetadataTail(context: Context, uri: Uri): ByteArray? = runCatching {
    val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching null
    android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input ->
        val channel = input.channel
        val size = channel.size()
        if (size <= 512 * 1024) return@use null
        channel.position(size - 256 * 1024)
        input.readNBytesCompat(256 * 1024)
    }
}.getOrNull()

/** Bendera badge grid: GPS dan/atau label AI terdeteksi di header. */
data class BadgeFlags(
    val gps: Boolean = false,
    val ai: Boolean = false,
)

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
    val gps: Boolean,
    val ai: Boolean,
    val sourceName: String = "",
)

internal fun badgeRevisionKey(item: MediaItem, scanGps: Boolean, scanAi: Boolean) =
    BadgeRevisionKey(item.key, item.sizeBytes, item.dateAddedSec, item.generationModified,
        item.dateModifiedSec, item.isVideo, scanGps, scanAi, item.name)

private val badgeCache = object : LinkedHashMap<BadgeRevisionKey, BadgeFlags>(256, 0.75f, true) {
    // Only booleans and revision keys, never photos, coordinates or raw metadata.
    override fun removeEldestEntry(eldest: Map.Entry<BadgeRevisionKey, BadgeFlags>) = size > 4096
}

/** A successful full read can answer either toggle and successful separate
 * reads can be combined. Never treat a missing result as a negative. */
internal fun resolveBadgeFlags(cache: Map<BadgeRevisionKey, BadgeFlags>, key: BadgeRevisionKey): BadgeFlags? {
    if (!key.gps && !key.ai) return BadgeFlags()
    fun mask(flags: BadgeFlags) = BadgeFlags(key.gps && flags.gps, key.ai && flags.ai)
    cache[key]?.let { return mask(it) }
    cache[key.copy(gps = true, ai = true)]?.let { return mask(it) }
    if (key.gps && key.ai) {
        val gps = cache[key.copy(ai = false)] ?: return null
        val ai = cache[key.copy(gps = false)] ?: return null
        return BadgeFlags(gps.gps, ai.ai)
    }
    return null
}

/** Cache lookup has no I/O; safe even while scrolling or saving power. */
internal fun cachedBadgeFlags(key: BadgeRevisionKey): BadgeFlags? =
    synchronized(badgeCache) { resolveBadgeFlags(badgeCache, key) }

/** Show a successfully observed partial flag even when the other toggle
 * has not been scanned yet. The scan itself still needs both answers. */
internal fun knownBadgeFlags(cache: Map<BadgeRevisionKey, BadgeFlags>, key: BadgeRevisionKey): BadgeFlags =
    resolveBadgeFlags(cache, key) ?: BadgeFlags(
        gps = key.gps && resolveBadgeFlags(cache, key.copy(ai = false))?.gps == true,
        ai = key.ai && resolveBadgeFlags(cache, key.copy(gps = false))?.ai == true,
    )

internal fun knownBadgeFlags(key: BadgeRevisionKey): BadgeFlags =
    synchronized(badgeCache) { knownBadgeFlags(badgeCache, key) }

internal fun clearBadgeObservations() = synchronized(badgeCache) { badgeCache.clear() }

internal fun cacheBadgeObservation(item: MediaItem, scanGps: Boolean, scanAi: Boolean, flags: BadgeFlags) {
    if (item.id < 0 || item.uri.authority != "media" || item.trashed) return
    val key = badgeRevisionKey(item, scanGps, scanAi)
    synchronized(badgeCache) { badgeCache[key] = flags }
}

/** Lightweight grid badges, separate from full metadata review. */
suspend fun scanBadgeFlags(
    context: Context, item: MediaItem, scanGps: Boolean = true, scanAi: Boolean = true,
): BadgeFlags {
    if (!scanGps && !scanAi) return BadgeFlags()
    val key = badgeRevisionKey(item, scanGps, scanAi)
    cachedBadgeFlags(key)?.let { return it }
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

        // Low-confidence hints also receive the same neutral AI badge. Filename
        // fallback is cheap; no full metadata or model scan during scrolling.
        val aiDetection = if (scanAi) thumbnailAiDetection(detectAiSource(header), item.name) else null
        var gps = scanGps && hasGpsHeaderMarker(header)
        if (scanGps && !gps && !item.isVideo) {
            gps = runCatching {
                ExifInterface(java.io.ByteArrayInputStream(header)).latLong != null
            }.getOrDefault(false)
        }
        BadgeFlags(gps = gps, ai = aiDetection != null)
    } ?: return knownBadgeFlags(key).let { known ->
        if (scanAi && thumbnailAiDetection(null, item.name) != null) known.copy(ai = true) else known
    }
    // Failed reads are never cached as negative findings.
    currentCoroutineContext().ensureActive()
    cacheBadgeObservation(item, scanGps, scanAi, flags)
    return flags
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
        scanHeader(header).forEach { traces[it.label] = it }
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

private fun trimNumber(value: Double): String =
    if (value == value.roundToInt().toDouble()) value.roundToInt().toString()
    else String.format(Locale.US, "%.1f", value)

private fun formatShutter(seconds: Double): String = when {
    seconds <= 0 -> ""
    seconds >= 1 -> "${trimNumber(seconds)} dtk"
    else -> "1/${(1 / seconds).roundToInt()} dtk"
}

private fun parseRational(raw: String): Double? {
    val parts = raw.trim().split("/")
    return if (parts.size == 2) {
        val num = parts[0].toDoubleOrNull() ?: return null
        val den = parts[1].toDoubleOrNull() ?: return null
        if (den == 0.0) null else num / den
    } else {
        raw.toDoubleOrNull()
    }
}
