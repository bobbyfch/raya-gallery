package com.limaraya.raya.data

import android.content.Context
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

internal data class SmartInsight(
    val dHash: Long? = null,
    val sharpness: Float? = null,
    val colorMask: Int = 0,
    val exactHash: String? = null,
    val camera: String? = null,
    val hasLocation: Boolean? = null,
    val hdr: Boolean? = null,
    val unreadable: Boolean = false,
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
    private const val maxEntries = 30_000
    private val lock = Mutex()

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

    private fun readSaved(context: Context): Map<String, SmartInsight> =
        context.galleryToolFile("smart-insights.bin").readToolState(::read).orEmpty()

    suspend fun prepare(context: Context, items: List<MediaItem>): PreparedSmart =
        withContext(Dispatchers.IO) {
            val visible = items.filter {
                !it.trashed && it.uri.scheme == "content" && it.uri.authority == MediaStore.AUTHORITY
            }.distinctBy { it.volumeName to it.key }
            val versions = mediaVolumeVersions(context, visible.map(MediaItem::volumeName))
            val sources = visible.map { item ->
                val version = versions[item.volumeName]
                SmartSource(item, item.galleryToolRevision(version),
                    version != null && item.generationModified > 0L)
            }
            val stored = lock.withLock { readSaved(context) }
            PreparedSmart(sources, buildMap {
                sources.forEach { s -> if (s.cacheable) stored[s.revision]?.let { put(s.revision, it) } }
            })
        }

    /** Snapshot untuk UI: hanya item yang diminta, kunci = MediaItem.key. */
    suspend fun snapshot(context: Context, items: List<MediaItem>): Map<String, SmartInsight> {
        val prepared = prepare(context, items)
        return buildMap {
            prepared.sources.forEach { s -> prepared.cached[s.revision]?.let { put(s.item.key, it) } }
        }
    }

    suspend fun save(context: Context, updates: Map<String, SmartInsight>) {
        if (updates.isEmpty()) return
        withContext(Dispatchers.IO) {
            lock.withLock {
                val file = context.galleryToolFile("smart-insights.bin")
                file.writeToolState { write(it, mergeBoundedCacheRows(readSaved(context), updates, maxEntries)) }
            }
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

/** Grup mirip union-find jarak Hamming; deterministik, tanpa bitmap. */
internal fun groupSimilarHashes(
    rows: List<Pair<MediaItem, Long>>, threshold: Int = 6,
): List<List<MediaItem>> {
    if (rows.size < 2) return emptyList()
    val parent = IntArray(rows.size) { it }
    fun find(i: Int): Int {
        var root = i; while (parent[root] != root) root = parent[root]
        var cur = i; while (parent[cur] != root) { val next = parent[cur]; parent[cur] = root; cur = next }
        return root
    }
    for (i in rows.indices) for (j in i + 1 until rows.size) {
        if (java.lang.Long.bitCount(rows[i].second xor rows[j].second) <= threshold) {
            val a = find(i); val b = find(j); if (a != b) parent[b] = a
        }
    }
    return rows.indices.groupBy(::find).values.filter { it.size > 1 }
        .map { idx -> idx.map { rows[it].first }.sortedByDescending { it.sizeBytes } }
        .sortedWith(compareByDescending<List<MediaItem>> { it.size }
            .thenByDescending { g -> g.sumOf { it.sizeBytes } }).take(200)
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
                val thumb = runCatching {
                    context.contentResolver.loadThumbnail(item.uri, Size(64, 64), CancellationSignal())
                }.getOrNull()
                if (thumb != null) {
                    try {
                        insight = analyzeBitmap(thumb)
                    } finally { thumb.recycle() }
                }
                val exifFacts = readExifFacts(context, item)
                insight = insight.copy(
                    camera = exifFacts.first, hasLocation = exifFacts.second, hdr = exifFacts.third,
                    unreadable = insight.dHash == null && exifFacts.first == null && exifFacts.second == null,
                )
            }
            insight
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
    }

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
                if (read < 0) break; total += read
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
internal suspend fun exactFileHash(context: Context, item: MediaItem): String? =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) digest.update(buffer, 0, read)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
    }

/** Kandidat duplikat persis: ukuran sama dan dimensi sama (video: durasi sama). */
internal fun exactCandidates(items: List<MediaItem>): Set<String> =
    items.filter { it.sizeBytes > 0 }
        .groupBy { listOf(it.sizeBytes, it.width, it.height, if (it.isVideo) it.durationMs else 0L) }
        .values.filter { it.size > 1 }.flatten().mapTo(mutableSetOf()) { it.key }

internal fun isNightHour(hour: Int): Boolean = hour >= 19 || hour < 5
internal fun aspectKind(width: Int, height: Int): String = when {
    width <= 0 || height <= 0 -> "unknown"
    abs(width - height).toFloat() / max(width, height) < 0.06f -> "square"
    width.toFloat() / height >= 1.9f -> "pano"
    height.toFloat() / width >= 1.9f -> "tall"
    width > height -> "wide"
    else -> "portrait"
}
