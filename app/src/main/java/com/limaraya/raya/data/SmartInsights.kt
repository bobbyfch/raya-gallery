package com.limaraya.raya.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import java.io.DataInputStream
import java.io.DataOutputStream
import java.lang.ref.WeakReference
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Indeks smart lokal tanpa model: satu thumbnail kecil per foto memberi
 * dHash, ketajaman, dan palet; header EXIF memberi kamera + ada/tidak
 * lokasi (koordinat tidak pernah disimpan). Cache per revisi berkas di
 * no-backup storage, sama seperti cache Sumber AI.
 */
enum class PhotoColor(val token: String) {
    Red("red"), Orange("orange"), Yellow("yellow"), Green("green"),
    Teal("teal"), Blue("blue"), Purple("purple"), Pink("pink"),
    Brown("brown"), Gray("gray"), Black("black"), White("white");

    val label: String get() = when (this) {
        Red -> t("Red", "Merah"); Orange -> t("Orange", "Oranye")
        Yellow -> t("Yellow", "Kuning"); Green -> t("Green", "Hijau")
        Teal -> t("Teal", "Toska"); Blue -> t("Blue", "Biru")
        Purple -> t("Purple", "Ungu"); Pink -> t("Pink", "Merah muda")
        Brown -> t("Brown", "Cokelat"); Gray -> t("Gray", "Abu-abu")
        Black -> t("Black", "Hitam"); White -> t("White", "Putih")
    }

    companion object {
        fun fromToken(token: String): PhotoColor? = entries.firstOrNull {
            it.token == token || when (token) {
                "merah" -> it == Red; "oranye" -> it == Orange; "kuning" -> it == Yellow
                "hijau" -> it == Green; "toska" -> it == Teal; "biru" -> it == Blue
                "ungu" -> it == Purple; "pink" -> it == Pink; "cokelat" -> it == Brown
                "abu", "abu-abu" -> it == Gray; "hitam" -> it == Black; "putih" -> it == White
                else -> false
            }
        }
    }
}

data class SmartInsight(
    val dHash: Long? = null,
    val sharpness: Float? = null,
    val colorMask: Int = 0,
    val exactHash: String? = null,
    val camera: String? = null,
    val hasLocation: Boolean? = null,
    val hdr: Boolean? = null,
    val unreadable: Boolean = false,
    val exactHashAttempted: Boolean = false,
    val visualAttempted: Boolean = false,
) {
    val colors: Set<PhotoColor> get() = PhotoColor.entries.filterTo(mutableSetOf()) {
        colorMask and (1 shl it.ordinal) != 0
    }
    val possiblyBlurry: Boolean get() = sharpness != null && sharpness < BLUR_SHARPNESS
    companion object { const val BLUR_SHARPNESS = 55f }
}

internal data class SmartSource(val item: MediaItem, val revision: String, val cacheable: Boolean)
internal data class PreparedSmart(
    val sources: List<SmartSource>,
    val cached: Map<String, SmartInsight>,
)

internal object SmartInsightsCache {
    private const val schema = 1
    private const val maxEntries = 150_000
    private const val writeBatch = 4_096
    private var stored: LinkedHashMap<String, SmartInsight>? = null
    private var unwritten = 0
    private val lock = Mutex()
    private data class SourcesEntry(
        val items: WeakReference<List<MediaItem>>,
        val volumes: Set<String>,
        val versions: Map<String, String>,
        val sources: List<SmartSource>,
    )
    private var sourcesEntry: SourcesEntry? = null

    internal fun read(input: DataInputStream): Map<String, SmartInsight> {
        if (input.readInt() != schema) return emptyMap()
        val count = input.readInt(); require(count in 0..maxEntries)
        return buildMap(count) {
            repeat(count) {
                val revision = input.readUTF(); require(revision.length == 64)
                val flags = input.readInt()
                put(revision, SmartInsight(
                    dHash = if (flags and 1 != 0) input.readLong() else null,
                    sharpness = if (flags and 2 != 0) input.readFloat() else null,
                    colorMask = input.readInt(),
                    exactHash = if (flags and 4 != 0) input.readUTF().takeIf { it.length == 64 } else null,
                    camera = if (flags and 8 != 0) input.readUTF().ifBlank { null } else null,
                    hasLocation = when (input.readByte().toInt()) { 1 -> true; 0 -> false; else -> null },
                    hdr = when (input.readByte().toInt()) { 1 -> true; 0 -> false; else -> null },
                    unreadable = flags and 16 != 0,
                    exactHashAttempted = flags and 32 != 0,
                    visualAttempted = flags and 64 != 0,
                ))
            }
        }
    }

    internal fun write(output: DataOutputStream, rows: Map<String, SmartInsight>) {
        val entries = rows.entries.asSequence().drop((rows.size - maxEntries).coerceAtLeast(0)).toList()
        output.writeInt(schema); output.writeInt(entries.size)
        entries.forEach { (revision, row) ->
            output.writeUTF(revision)
            var flags = 0
            if (row.dHash != null) flags = flags or 1
            if (row.sharpness != null) flags = flags or 2
            if (row.exactHash != null) flags = flags or 4
            if (row.camera != null) flags = flags or 8
            if (row.unreadable) flags = flags or 16
            if (row.exactHashAttempted) flags = flags or 32
            if (row.visualAttempted) flags = flags or 64
            output.writeInt(flags)
            row.dHash?.let(output::writeLong)
            row.sharpness?.let(output::writeFloat)
            output.writeInt(row.colorMask)
            row.exactHash?.let(output::writeUTF)
            row.camera?.let { output.writeUTF(it.take(80)) }
            output.writeByte(when (row.hasLocation) { true -> 1; false -> 0; null -> -1 })
            output.writeByte(when (row.hdr) { true -> 1; false -> 0; null -> -1 })
        }
    }

    private fun loadLocked(context: Context): LinkedHashMap<String, SmartInsight> =
        stored ?: LinkedHashMap(
            context.galleryToolFile("smart-insights.bin").readToolState(::read).orEmpty()
        ).also { stored = it }

    private fun writeLocked(context: Context) {
        val rows = stored ?: return
        context.galleryToolFile("smart-insights.bin").writeToolState { write(it, rows) }
        unwritten = 0
    }

    suspend fun prepare(context: Context, items: List<MediaItem>): PreparedSmart =
        withContext(Dispatchers.IO) {
            val entry = lock.withLock { sourcesEntry }
            val sources = if (entry != null && entry.items.get() === items &&
                mediaVolumeVersions(context, entry.volumes) == entry.versions) entry.sources
            else {
                val visible = items.filter {
                    !it.trashed && it.uri.scheme == "content" && it.uri.authority == MediaStore.AUTHORITY
                }.distinctBy { it.volumeName to it.key }
                val volumes = visible.mapTo(mutableSetOf(), MediaItem::volumeName)
                val versions = mediaVolumeVersions(context, volumes)
                visible.map { item ->
                    SmartSource(item, item.galleryScanRevision(versions[item.volumeName]), true)
                }.also { built ->
                    lock.withLock { sourcesEntry = SourcesEntry(WeakReference(items), volumes, versions, built) }
                }
            }
            val cached = lock.withLock {
                val rows = loadLocked(context)
                buildMap {
                    sources.forEach { source -> rows[source.revision]?.let { put(source.revision, it) } }
                }
            }
            PreparedSmart(sources, cached)
        }

    /** Snapshot untuk UI: hanya item yang diminta, kunci = MediaItem.key. */
    suspend fun snapshot(context: Context, items: List<MediaItem>): Map<String, SmartInsight> = withContext(Dispatchers.Default) {
        val prepared = prepare(context, items)
        buildMap {
            prepared.sources.forEach { s -> prepared.cached[s.revision]?.let { put(s.item.key, it) } }
        }
    }

    suspend fun save(context: Context, updates: Map<String, SmartInsight>) {
        if (updates.isEmpty()) return
        withContext(Dispatchers.IO) {
            lock.withLock {
                val rows = loadLocked(context)
                for ((revision, row) in updates) {
                    rows.remove(revision)
                    rows[revision] = row
                    if (rows.size > maxEntries) {
                        val it = rows.keys.iterator()
                        it.next()
                        it.remove()
                    }
                }
                unwritten += updates.size
                if (unwritten >= writeBatch) writeLocked(context)
            }
        }
    }

    suspend fun flush(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock { if (unwritten > 0) writeLocked(context) }
    }

    suspend fun forgetUnreadable(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            val rows = loadLocked(context)
            val removed = rows.entries.removeAll { (_, row) ->
                row.unreadable || (row.exactHashAttempted && row.exactHash == null)
            }
            if (removed) writeLocked(context)
        }
    }
}

// ---- Analisis murni (teruji unit) ---------------------------------------

internal fun grayOf(pixel: Int): Int {
    val r = (pixel shr 16) and 0xFF; val g = (pixel shr 8) and 0xFF; val b = pixel and 0xFF
    return (r * 299 + g * 587 + b * 114) / 1000
}

/** dHash 64-bit dari matriks abu-abu 9x8. */
internal fun differenceHash(gray9x8: IntArray): Long {
    require(gray9x8.size == 72)
    var hash = 0L; var bit = 0
    for (y in 0 until 8) for (x in 1 until 9) {
        if (gray9x8[y * 9 + x - 1] > gray9x8[y * 9 + x]) hash = hash or (1L shl bit)
        bit++
    }
    return hash
}

/** Varians Laplacian: tepi tajam menaikkan nilai, foto buram rendah. */
internal fun laplacianVariance(gray: IntArray, width: Int, height: Int): Float {
    if (width < 3 || height < 3 || gray.size < width * height) return 0f
    var sum = 0.0; var sumSq = 0.0; var n = 0
    for (y in 1 until height - 1) for (x in 1 until width - 1) {
        val i = y * width + x
        val lap = 4 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - width] - gray[i + width]
        sum += lap; sumSq += lap.toDouble() * lap; n++
    }
    if (n == 0) return 0f
    val mean = sum / n
    return (sumSq / n - mean * mean).toFloat().coerceAtLeast(0f)
}

internal fun classifyColor(pixel: Int): PhotoColor {
    val r = ((pixel shr 16) and 0xFF) / 255f
    val g = ((pixel shr 8) and 0xFF) / 255f
    val b = (pixel and 0xFF) / 255f
    val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val delta = mx - mn
    if (mx < 0.12f) return PhotoColor.Black
    if (mn > 0.88f && delta < 0.10f) return PhotoColor.White
    val saturation = if (mx == 0f) 0f else delta / mx
    if (saturation < 0.14f) return if (mx > 0.82f) PhotoColor.White else PhotoColor.Gray
    var hue = when (mx) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    if (hue < 0f) hue += 360f
    return when {
        hue < 12f || hue >= 345f -> if (mx < 0.45f && saturation < 0.75f) PhotoColor.Brown else PhotoColor.Red
        hue < 42f -> if (mx < 0.42f) PhotoColor.Brown else PhotoColor.Orange
        hue < 72f -> PhotoColor.Yellow
        hue < 160f -> PhotoColor.Green
        hue < 195f -> PhotoColor.Teal
        hue < 258f -> PhotoColor.Blue
        hue < 292f -> PhotoColor.Purple
        else -> PhotoColor.Pink
    }
}

/** Warna dominan: >=12% piksel, atau dua teratas bila >=8%. */
internal fun dominantColorMask(pixels: IntArray): Int {
    if (pixels.isEmpty()) return 0
    val counts = IntArray(PhotoColor.entries.size)
    var counted = 0
    for (pixel in pixels) {
        if (((pixel ushr 24) and 0xFF) < 128) continue
        counts[classifyColor(pixel).ordinal]++; counted++
    }
    if (counted == 0) return 0
    val ranked = counts.indices.sortedByDescending { counts[it] }
    var mask = 0
    ranked.forEachIndexed { index, ordinal ->
        val share = counts[ordinal].toFloat() / counted
        if (share >= 0.12f || (index < 2 && share >= 0.08f)) mask = mask or (1 shl ordinal)
    }
    if (mask == 0) mask = 1 shl ranked.first()
    return mask
}

internal fun analyzePixels(pixels32: IntArray, gray9x8: IntArray): SmartInsight {
    val gray = IntArray(pixels32.size) { grayOf(pixels32[it]) }
    return SmartInsight(
        dHash = differenceHash(gray9x8),
        sharpness = laplacianVariance(gray, 32, 32),
        colorMask = dominantColorMask(pixels32),
    )
}

/**
 * Exact band index of group anchors. A 64-bit signature split into r+1
 * disjoint bands guarantees that any Hamming distance <= r shares at least
 * one unchanged band. Deduplicate candidates, then check their real distance.
 * Every member must match its own anchor, not a transitive chain; obsolete
 * calculations stop promptly via the cancellation callback.
 */
internal fun groupSimilarHashes(
    rows: List<Pair<MediaItem, Long>>, threshold: Int = 6,
    checkCancelled: () -> Unit = {},
): List<List<MediaItem>> {
    val ordered = rows.asSequence()
        // Flat/monotone signatures collide even across unrelated scenes.
        .filter { !it.first.isVideo && it.second != 0L && it.second != -1L }
        .distinctBy { it.first.key }
        .sortedWith(compareByDescending<Pair<MediaItem, Long>> { it.first.sizeBytes }
            .thenByDescending { it.first.sortTimeMs }.thenBy { it.first.key })
        .toList()
    return anchoredHashGroups(ordered, threshold, checkCancelled)
        .sortedWith(compareByDescending<List<MediaItem>> { it.size }
            .thenByDescending { group -> group.sumOf { it.sizeBytes } }
            .thenBy { it.first().key })
}

internal fun <T> anchoredHashGroups(
    ordered: List<Pair<T, Long>>, threshold: Int,
    checkCancelled: () -> Unit = {},
): List<List<T>> {
    if (ordered.size < 2) return emptyList()
    val radius = threshold.coerceIn(0, 8)
    val bandCount = radius + 1
    val bands = Array(bandCount) { HashMap<Long, MutableList<Int>>() }
    val widths = IntArray(bandCount) { 64 / bandCount + if (it < 64 % bandCount) 1 else 0 }
    val offsets = IntArray(bandCount)
    for (i in 1 until bandCount) offsets[i] = offsets[i - 1] + widths[i - 1]
    val masks = LongArray(bandCount) { if (widths[it] == 64) -1L else (1L shl widths[it]) - 1L }
    fun key(hash: Long, band: Int) = (hash ushr offsets[band]) and masks[band]

    val hashes = LongArray(ordered.size)
    val groups = ArrayList<MutableList<T>>()
    // Each group anchor can appear in multiple matching-band buckets.
    val seen = IntArray(ordered.size)
    for ((rowIndex, row) in ordered.withIndex()) {
        checkCancelled()
        val (item, hash) = row
        val stamp = rowIndex + 1
        var best = -1
        var bestDistance = radius + 1
        var checks = 0
        search@ for (band in bands.indices) {
            for (candidate in bands[band][key(hash, band)].orEmpty()) {
                if ((++checks and 127) == 0) checkCancelled()
                if (seen[candidate] == stamp) continue
                seen[candidate] = stamp
                val d = java.lang.Long.bitCount(hash xor hashes[candidate])
                if (d <= radius && (d < bestDistance || (d == bestDistance && candidate < best))) {
                    best = candidate
                    bestDistance = d
                    // Repeated full hashes have exactly one possible anchor.
                    if (d == 0) break@search
                }
            }
        }
        if (best >= 0) {
            groups[best].add(item)
        } else {
            val index = groups.size
            hashes[index] = hash
            groups.add(mutableListOf(item))
            for (band in bands.indices) {
                bands[band].getOrPut(key(hash, band)) { mutableListOf() }.add(index)
            }
        }
    }
    checkCancelled()
    return groups.filter { it.size > 1 }
}

internal fun exactDuplicateGroups(
    items: List<MediaItem>, insights: Map<String, SmartInsight>,
): List<List<MediaItem>> = items
    .filter { insights[it.key]?.exactHash != null }
    .groupBy { insights.getValue(it.key).exactHash }
    .values.filter { it.size > 1 }
    .map { it.sortedByDescending { item -> item.sortTimeMs } }
    .sortedByDescending { g -> g.first().sizeBytes * (g.size - 1) }

/** Ruang yang bisa dibebaskan bila salinan selain keeper dibuang. */
internal fun reclaimableBytes(groups: List<List<MediaItem>>): Long =
    groups.sumOf { g -> g.sumOf { it.sizeBytes } - (g.maxOfOrNull { it.sizeBytes } ?: 0L) }

// ---- Pembacaan perangkat (worker saja) ----------------------------------

internal suspend fun readSmartInsight(context: Context, item: MediaItem): SmartInsight? =
    withContext(Dispatchers.IO) {
        try {
            var insight = SmartInsight()
            if (!item.isVideo) {
                val thumb = runInterruptible(Dispatchers.IO) {
                    try {
                        context.contentResolver.loadThumbnail(item.uri, Size(64, 64), CancellationSignal())
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Some OEM providers cannot supply a thumbnail even for
                        // a readable file. Decode a bounded sample, not the original.
                        decodeSmartSample(context, item)
                    }
                }
                if (thumb != null) {
                    try {
                        currentCoroutineContext().ensureActive()
                        insight = analyzeBitmap(thumb)
                    } finally { thumb.recycle() }
                }
                val exifFacts = runInterruptible(Dispatchers.IO) { readExifFacts(context, item) }
                insight = insight.copy(
                    camera = exifFacts.first, hasLocation = exifFacts.second, hdr = exifFacts.third,
                    unreadable = insight.dHash == null,
                )
            }
            insight
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
    }

private fun decodeSmartSample(context: Context, item: MediaItem): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null else {
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 128) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
} catch (cancelled: CancellationException) { throw cancelled }
catch (_: Exception) { null }

private fun analyzeBitmap(thumb: Bitmap): SmartInsight {
    fun pixels(width: Int, height: Int): IntArray {
        val scaled = Bitmap.createScaledBitmap(thumb, width, height, true)
        try {
            val source = if (scaled.config == Bitmap.Config.HARDWARE) {
                scaled.copy(Bitmap.Config.ARGB_8888, false) ?: scaled
            } else scaled
            try {
                return IntArray(width * height).also {
                    source.getPixels(it, 0, width, 0, 0, width, height)
                }
            } finally { if (source !== scaled) source.recycle() }
        } finally { if (scaled !== thumb) scaled.recycle() }
    }
    val gray9x8 = pixels(9, 8).map(::grayOf).toIntArray()
    return analyzePixels(pixels(32, 32), gray9x8)
}

/** Kamera + ada lokasi + HDR gain-map; koordinat tidak keluar dari sini. */
private fun readExifFacts(context: Context, item: MediaItem): Triple<String?, Boolean?, Boolean?> {
    val header = runCatching {
        context.contentResolver.openInputStream(originalMediaUri(context, item.uri))?.use { input ->
            val buffer = ByteArray(256 * 1024); var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read <= 0) break; total += read
            }
            buffer.copyOf(total)
        }
    }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return Triple(null, null, null)
    val hdr = if (item.formatExt in setOf("JPG", "JPEG")) {
        runCatching { !jpegMayContainGainMap(header.inputStream()) }.getOrNull()?.let { plain -> !plain }
    } else null
    return runCatching {
        val exif = ExifInterface(header.inputStream())
        val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
        val camera = listOfNotNull(make, model).distinct().joinToString(" ").ifBlank { null }?.take(80)
        Triple(camera, exif.latLong != null, hdr)
    }.getOrElse { Triple(null, null, hdr) }
}

/** Hash penuh hanya untuk kandidat ukuran+dimensi sama. */
internal class ScanWorkDeferredException : Exception()

internal suspend fun exactFileHash(context: Context, item: MediaItem,
    shouldContinue: () -> Boolean = { true }): String? =
    runInterruptible(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var received = 0L
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw CancellationException("Hash cancelled")
                    if (!shouldContinue()) throw ScanWorkDeferredException()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read == 0) {
                        // A provider that returns zero must not leave the loop spinning.
                        val byte = input.read()
                        if (byte < 0) break
                        digest.update(byte.toByte())
                        received++
                    } else {
                        digest.update(buffer, 0, read)
                        received += read
                    }
                }
                // Never group a short/truncated provider stream as an exact copy.
                if (item.sizeBytes > 0 && received != item.sizeBytes) null
                else digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (e: CancellationException) { throw e }
        catch (e: ScanWorkDeferredException) { throw e }
        catch (_: Exception) { null }
    }

/** Byte-identical files must have the same size. Provider width/duration
 * metadata can disagree after a refresh; never exclude a candidate on that.
 * Full SHA-256, not this size prefilter, determines exact groups. */
internal fun exactCandidates(items: List<MediaItem>): Set<String> =
    items.filter { it.sizeBytes > 0 }
        .groupBy { it.sizeBytes }
        .values.filter { it.size > 1 }.flatten().mapTo(mutableSetOf()) { it.key }

internal fun needsSmartScan(isVideo: Boolean, exactCandidate: Boolean, row: SmartInsight?): Boolean =
    row == null || (!isVideo && row.dHash == null && !row.visualAttempted) ||
        (exactCandidate && row.exactHash == null && !row.exactHashAttempted)

internal fun isNightHour(hour: Int): Boolean = hour >= 19 || hour < 5
internal fun aspectKind(width: Int, height: Int): String = when {
    width <= 0 || height <= 0 -> "unknown"
    abs(width - height).toFloat() / max(width, height) < 0.06f -> "square"
    width.toFloat() / height >= 1.9f -> "pano"
    height.toFloat() / width >= 1.9f -> "tall"
    width > height -> "wide"
    else -> "portrait"
}
