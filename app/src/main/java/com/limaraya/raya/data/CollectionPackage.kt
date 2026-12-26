package com.limaraya.raya.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

internal const val MAX_KEEPSAKE_ITEMS = 2_000

internal enum class CollectionPackageMode {
    /** Existing strictly verified Void container, no original fallback. */
    VoidStills,
    /** User opted in to unmodified files, including video and animated media. */
    Originals,
}

internal data class CollectionPackageProgress(val processed: Int, val total: Int, val written: Int, val skipped: Int)
internal data class CollectionPackageResult(val written: Int, val skipped: Int)
internal class CollectionPackageStale : IOException("Collection media scope changed")

internal fun packageOriginalBytes(sizes: Iterable<Long>): Long {
    var total = 0L
    for (size in sizes) {
        val positive = size.coerceAtLeast(0)
        if (positive > Long.MAX_VALUE - total) return Long.MAX_VALUE
        total += positive
    }
    return total
}

/** NEVER include the original name, URI or folder path in the ZIP entry. */
internal fun collectionPackageEntry(ordinal: Int, suffix: String): String {
    require(ordinal in 1..MAX_KEEPSAKE_ITEMS)
    val extension = suffix.lowercase(Locale.ROOT)
        .takeIf { it.length in 1..8 && it.all { char -> char in 'a'..'z' || char in '0'..'9' } }
        ?: "bin"
    return "media/${ordinal.toString().padStart(4, '0')}.$extension"
}

internal data class CollectionPackageEntry(
    val name: String,
    val size: Long,
    val sha256: String,
    val isVideo: Boolean,
    val caption: String? = null,
)

internal fun collectionPackageManifest(
    mode: CollectionPackageMode,
    entries: List<CollectionPackageEntry>,
    skipped: Int,
    cover: String?,
    title: String?,
    story: String?,
): ByteArray {
    require(entries.isNotEmpty())
    require(cover == null || entries.any { it.name == cover })
    return JSONObject().apply {
        put("format", "raya-keepsake")
        put("version", 1)
        // Written last. Interrupted ZIPs without this manifest are not complete.
        put("complete", true)
        put("mode", if (mode == CollectionPackageMode.VoidStills) "void-stills" else "original-media")
        put("written", entries.size)
        put("skipped", skipped)
        cover?.let { put("cover", it) }
        title?.take(64)?.takeIf(String::isNotBlank)?.let { put("title", it) }
        story?.take(MAX_COLLECTION_DESCRIPTION)?.takeIf(String::isNotBlank)?.let { put("story", it) }
        put("media", JSONArray().apply {
            for (entry in entries) put(JSONObject().apply {
                put("entry", entry.name)
                put("bytes", entry.size)
                put("sha256", entry.sha256)
                put("type", if (entry.isVideo) "video" else "image")
                entry.caption?.take(2_000)?.takeIf(String::isNotBlank)?.let { put("caption", it) }
            })
        })
    }.toString(2).toByteArray(Charsets.UTF_8)
}

private suspend fun requirePackageScope(stillCurrent: suspend () -> Boolean) {
    coroutineContext.ensureActive()
    if (!stillCurrent()) throw CollectionPackageStale()
}

/** Hash and stream one entry, with bounded buffer; verify current scope periodically.
 * Any mid-entry error aborts the package (no complete manifest is written). */
private suspend fun streamPackageEntry(
    zip: ZipOutputStream,
    source: InputStream,
    name: String,
    expectedBytes: Long,
    stillCurrent: suspend () -> Boolean,
): Pair<Long, String> {
    requirePackageScope(stillCurrent)
    zip.putNextEntry(ZipEntry(name).apply { time = 0L })
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var bytes = 0L
    var checkAt = 4L * 1024 * 1024
    while (true) {
        coroutineContext.ensureActive()
        val next = source.read(buffer)
        if (next < 0) break
        if (next == 0) {
            val one = source.read()
            if (one < 0) break
            zip.write(one)
            digest.update(one.toByte())
            bytes++
        } else {
            zip.write(buffer, 0, next)
            digest.update(buffer, 0, next)
            bytes += next
        }
        if (bytes >= checkAt) {
            requirePackageScope(stillCurrent)
            checkAt = bytes + 4L * 1024 * 1024
        }
    }
    if (expectedBytes > 0 && bytes != expectedBytes) throw IOException("Source size changed during export")
    requirePackageScope(stillCurrent)
    zip.closeEntry()
    return bytes to digest.digest().joinToString("") { "%02x".format(it) }
}

/** The user-selected SAF destination is written only after explicit confirmation.
 * A provider can leave a partial file on interruption; only a final manifest with
 * complete=true indicates success. No raw media is copied into RAM. */
internal suspend fun exportCollectionPackage(
    context: Context,
    destination: Uri,
    collection: RayaCollection,
    selected: List<MediaItem>,
    captions: Map<String, String>,
    includeStory: Boolean,
    mode: CollectionPackageMode,
    settings: RayaSettings,
    stillCurrent: suspend () -> Boolean,
    onProgress: (CollectionPackageProgress) -> Unit = {},
): CollectionPackageResult = withContext(Dispatchers.IO) {
    val items = selected.distinctBy { it.key }
    require(items.isNotEmpty() && items.size <= MAX_KEEPSAKE_ITEMS)
    require(items.none { it.trashed || it.uri.scheme != "content" || it.uri.authority != "media" }) {
        "Only visible MediaStore items may be exported from a collection"
    }
    require(destination.scheme == "content")
    requirePackageScope(stillCurrent)
    var skipped = 0
    val rows = ArrayList<CollectionPackageEntry>(items.size)
    var chosenCover: String? = null
    var fallbackCover: String? = null
    val resolver = context.contentResolver
    val output = resolver.openOutputStream(destination, "wt") ?: throw IOException("Destination unavailable")
    ZipOutputStream(output.buffered()).use { zip ->
        // Media is already compressed. Avoid heavy recompression and avoid seeking.
        zip.setLevel(Deflater.NO_COMPRESSION)
        for ((index, item) in items.withIndex()) {
            requirePackageScope(stillCurrent)
            var temporary: File? = null
            try {
                val source: InputStream?
                val suffix: String
                val expectedBytes: Long
                if (mode == CollectionPackageMode.VoidStills) {
                    temporary = if (supportsVoid(item)) encodeVoid(context, item, settings) else null
                    requirePackageScope(stillCurrent)
                    if (temporary == null) {
                        skipped++
                        onProgress(CollectionPackageProgress(index + 1, items.size, rows.size, skipped))
                        continue
                    }
                    source = temporary.inputStream()
                    suffix = temporary.extension
                    expectedBytes = temporary.length()
                } else {
                    source = try {
                        resolver.openInputStream(item.uri)
                    } catch (_: java.io.FileNotFoundException) {
                        null
                    } catch (_: SecurityException) {
                        requirePackageScope(stillCurrent)
                        null
                    }
                    suffix = item.formatExt
                    expectedBytes = item.sizeBytes
                }
                if (source == null) {
                    skipped++
                } else {
                    val name = collectionPackageEntry(index + 1, suffix)
                    val (size, sha256) = source.use { streamPackageEntry(zip, it, name, expectedBytes, stillCurrent) }
                    rows += CollectionPackageEntry(name, size, sha256, item.isVideo,
                        captions[item.key].takeIf { includeStory })
                    if (!item.isVideo && fallbackCover == null) fallbackCover = name
                    if (!item.isVideo && collection.coverChoice?.matches(item.coverIdentity()) == true) {
                        chosenCover = name
                    }
                }
            } finally {
                temporary?.delete()
            }
            onProgress(CollectionPackageProgress(index + 1, items.size, rows.size, skipped))
        }
        requirePackageScope(stillCurrent)
        if (rows.isEmpty()) throw IOException("No selected media could be exported")
        val manifest = collectionPackageManifest(mode, rows, skipped, chosenCover ?: fallbackCover,
            collection.name.takeIf { includeStory }, collection.description.takeIf { includeStory })
        // Scope is checked immediately before the terminal manifest. If it
        // fails, closing the ZIP cannot produce a complete manifest.
        requirePackageScope(stillCurrent)
        zip.putNextEntry(ZipEntry("manifest.json").apply { time = 0L })
        zip.write(manifest)
        zip.closeEntry()
        zip.finish()
    }
    CollectionPackageResult(rows.size, skipped)
}
