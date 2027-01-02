package com.limaraya.raya.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal enum class PhotoVersionOperation { Edit, Crop, CropAndEdit, Compression }

internal data class PhotoVersionIdentity(
    val volume: String,
    val id: Long,
    val dateAdded: Long,
    val generationAdded: Long,
)

internal data class PhotoVersionEdge(
    val source: PhotoVersionIdentity,
    val copy: PhotoVersionIdentity,
    val operation: PhotoVersionOperation,
    val ratio: String?,
    val format: String,
)

internal data class PhotoVersion(
    val identity: PhotoVersionIdentity,
    val operation: PhotoVersionOperation?,
    val ratio: String? = null,
    val format: String? = null,
) {
    val uri: Uri get() = ContentUris.withAppendedId(
        MediaStore.Images.Media.getContentUri(identity.volume), identity.id,
    )
}

internal fun photoVersionFamily(
    current: PhotoVersionIdentity,
    edges: List<PhotoVersionEdge>,
    available: (PhotoVersionIdentity) -> Boolean,
): List<PhotoVersion> {
    val linked = edges.groupBy { it.source }
    val parents = edges.associateBy { it.copy }
    var root = current
    val ancestors = mutableSetOf(root)
    while (true) {
        val parent = parents[root]?.source ?: break
        if (!ancestors.add(parent)) return emptyList()
        root = parent
    }
    val checked = mutableSetOf(root)
    val queue = ArrayDeque<PhotoVersion>().apply { add(PhotoVersion(root, null)) }
    val result = mutableListOf<PhotoVersion>()
    while (queue.isNotEmpty()) {
        val version = queue.removeFirst()
        if (available(version.identity)) result.add(version)
        linked[version.identity].orEmpty().forEach { edge ->
            if (checked.add(edge.copy)) queue.add(PhotoVersion(edge.copy, edge.operation, edge.ratio, edge.format))
        }
    }
    return result.takeIf { it.size > 1 && it.any { row -> row.identity == current } }.orEmpty()
}

internal const val MAX_PHOTO_VERSION_EDGES = 512
internal const val MAX_PHOTO_VERSION_JSON_CHARS = 1_000_000

internal object PhotoVersions {
    private const val STORE = "raya_photo_versions_v1"
    private const val KEY = "links"
    private val lock = Any()

    // Export callers invoke this on their IO dispatcher only after publication succeeds.
    fun record(
        context: Context,
        original: Uri,
        savedCopy: Uri,
        operation: PhotoVersionOperation,
        format: String,
        ratio: String? = null,
    ) {
        runCatching {
            val source = identity(context, original) ?: return
            val copy = identity(context, savedCopy) ?: return
            if (source == copy) return
            synchronized(lock) {
                val prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                val history = read(storedLinks(prefs)).filterNot { it.copy == copy }
                // Bounded history: this list is parsed on every Info
                // open, so it must not grow for the life of the install.
                val updated = (history + PhotoVersionEdge(source, copy, operation, ratio, format))
                    .takeLast(MAX_PHOTO_VERSION_EDGES)
                prefs.edit().putString(KEY, JSONArray().apply { updated.forEach { put(it.json()) } }.toString()).apply()
            }
        }
    }

    suspend fun versions(context: Context, item: MediaItem): List<PhotoVersion> = withContext(Dispatchers.IO) {
        if (item.isVideo || item.trashed) return@withContext emptyList()
        val current = identity(context, item.uri) ?: return@withContext emptyList()
        val history = synchronized(lock) {
            read(storedLinks(context.getSharedPreferences(STORE, Context.MODE_PRIVATE)))
        }
        photoVersionFamily(current, history) { expected ->
            expected == current || identity(
                context, ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(expected.volume), expected.id),
            ) == expected
        }
    }

    fun reset(context: Context) = synchronized(lock) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    private fun identity(context: Context, uri: Uri): PhotoVersionIdentity? = runCatching {
        val path = uri.pathSegments
        if (uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY ||
            path.size != 4 || path[1] != "images" || path[2] != "media") return null
        val id = path[3].toLongOrNull()?.takeIf { it > 0 } ?: return null
        val base = listOf("volume_name", "date_added", "is_pending")
        val projection = (if (Build.VERSION.SDK_INT >= 30) base + listOf("is_trashed", "generation_added") else base)
            .toTypedArray()
        context.contentResolver.query(uri, projection, null, null, null)?.use { row ->
            if (!row.moveToFirst() || row.getInt(2) != 0 ||
                (Build.VERSION.SDK_INT >= 30 && row.getInt(3) != 0)) return null
            val volume = row.getString(0)?.takeIf { it.isNotBlank() && it != MediaStore.VOLUME_EXTERNAL } ?: return null
            val added = row.getLong(1).takeIf { it > 0 } ?: return null
            PhotoVersionIdentity(volume, id, added, if (Build.VERSION.SDK_INT >= 30) row.getLong(4) else 0)
        }
    }.getOrNull()

    /**
     * A restored/downgraded prefs file can hold another type under KEY;
     * getString then throws ClassCastException. That once reached the
     * Info sheet's LaunchedEffect unguarded and crashed every photo's
     * Info. Wrong type reads as no history.
     */
    private fun storedLinks(prefs: android.content.SharedPreferences): String? =
        runCatching { prefs.getString(KEY, null) }.getOrNull()

    internal fun read(value: String?): List<PhotoVersionEdge> {
        if (value == null || value.length > MAX_PHOTO_VERSION_JSON_CHARS) return emptyList()
        val array = runCatching { JSONArray(value) }.getOrNull() ?: return emptyList()
        val start = (array.length() - MAX_PHOTO_VERSION_EDGES).coerceAtLeast(0)
        return (start until array.length()).mapNotNull { index ->
            runCatching {
                val row = array.getJSONObject(index)
                PhotoVersionEdge(
                    row.getJSONObject("source").identity(),
                    row.getJSONObject("copy").identity(),
                    PhotoVersionOperation.valueOf(row.getString("operation")),
                    row.optString("ratio").takeIf(String::isNotBlank),
                    row.getString("format"),
                )
            }.getOrNull()
        }
    }

    private fun JSONObject.identity() = PhotoVersionIdentity(
        getString("volume"), getLong("id"), getLong("added"), getLong("generation"),
    )

    private fun PhotoVersionIdentity.json() = JSONObject()
        .put("volume", volume).put("id", id).put("added", dateAdded).put("generation", generationAdded)

    private fun PhotoVersionEdge.json() = JSONObject().put("source", source.json()).put("copy", copy.json())
        .put("operation", operation.name).put("ratio", ratio.orEmpty()).put("format", format)
}
