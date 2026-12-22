package com.limaraya.raya.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/**
 * Organisasi lokal Raya: tag, rating, caption per item + album pintar.
 * Semua tersimpan di perangkat (DataStore "raya_org", terpisah dari
 * delegate "raya" milik Prefs.kt), nol jaringan.
 *
 * Kunci meta = [MediaItem.key] (uri string), sama seperti favorit/arsip.
 */
data class ItemMeta(
    val tags: Set<String> = emptySet(),
    val rating: Int = 0,
    val caption: String = "",
) {
    val isEmpty: Boolean get() = tags.isEmpty() && rating <= 0 && caption.isBlank()
}

internal const val MAX_BATCH_TAG_ITEMS = 500
data class BatchTagResult(val changed: Int, val alreadyTagged: Int, val atLimit: Int)
internal fun normalizeBatchTag(raw: String): String? =
    raw.trim().takeIf { it.isNotEmpty() && it.length <= 64 && it.none { c -> c == '"' || c.isISOControl() } }

internal fun prepareBatchTag(current: Map<String, ItemMeta>, keys: Set<String>, raw: String):
    Pair<Map<String, ItemMeta>, BatchTagResult> {
    val tag = normalizeBatchTag(raw) ?: throw IllegalArgumentException("Invalid tag")
    require(keys.size in 1..MAX_BATCH_TAG_ITEMS)
    val next = current.toMutableMap()
    var changed = 0
    var existing = 0
    var full = 0
    keys.forEach { key ->
        val previous = current[key] ?: ItemMeta()
        when {
            previous.tags.any { it.equals(tag, true) } -> existing++
            previous.tags.size >= 32 -> full++
            else -> {
                next[key] = previous.copy(tags = previous.tags + tag)
                changed++
            }
        }
    }
    return next to BatchTagResult(changed, existing, full)
}

data class SmartAlbum(
    val id: String,
    val name: String,
    val query: String,
)

private val Context.orgDataStore by preferencesDataStore(name = "raya_org")

class OrganizeStore(private val context: Context) {

    private object Keys {
        val meta = stringPreferencesKey("meta_json")
        val smartAlbums = stringPreferencesKey("smart_albums_json")
    }

    // Decode JSON di Default (bukan main thread kolektor), dan hanya
    // bila string mentahnya benar-benar berubah.
    val meta: Flow<Map<String, ItemMeta>> =
        context.orgDataStore.data
            .map { prefs -> prefs[Keys.meta] }
            .distinctUntilChanged()
            .map { raw -> decodeMeta(raw) }
            .flowOn(Dispatchers.Default)

    val smartAlbums: Flow<List<SmartAlbum>> =
        context.orgDataStore.data
            .map { prefs -> prefs[Keys.smartAlbums] }
            .distinctUntilChanged()
            .map { raw -> decodeSmartAlbums(raw) }
            .flowOn(Dispatchers.Default)

    /**
     * Simpan meta satu item. Meta kosong menghapus entri supaya peta
     * tidak membengkak oleh item yang tidak pernah diorganisasi.
     */
    suspend fun setMeta(key: String, meta: ItemMeta) {
        context.orgDataStore.edit { prefs ->
            val current = decodeMeta(prefs[Keys.meta]).toMutableMap()
            val clean = meta.copy(
                // Cap supaya satu item tidak membengkakkan DataStore.
                tags = meta.tags.map { it.trim().take(64) }
                    .filter { it.isNotEmpty() }.toSet().take(32).toSet(),
                rating = meta.rating.coerceIn(0, 5),
                caption = meta.caption.trim().take(2000),
            )
            if (clean.isEmpty) current.remove(key) else current[key] = clean
            prefs[Keys.meta] = encodeMeta(current)
        }
    }

    /** One atomic local transaction. Existing tags, rating and caption are never overwritten. */
    suspend fun addTag(keys: Set<String>, raw: String): BatchTagResult {
        var result = BatchTagResult(0, 0, 0)
        context.orgDataStore.edit { prefs ->
            val (next, plan) = prepareBatchTag(decodeMeta(prefs[Keys.meta]), keys, raw)
            if (plan.changed > 0) prefs[Keys.meta] = encodeMeta(next)
            result = plan
        }
        return result
    }

    /** Tambah album pintar baru atau timpa yang id-nya sama. */
    suspend fun saveSmartAlbum(album: SmartAlbum) {
        context.orgDataStore.edit { prefs ->
            val current = decodeSmartAlbums(prefs[Keys.smartAlbums]).toMutableList()
            val idx = current.indexOfFirst { it.id == album.id }
            if (idx >= 0) current[idx] = album else current.add(album)
            prefs[Keys.smartAlbums] = encodeSmartAlbums(current)
        }
    }

    suspend fun deleteSmartAlbum(id: String) {
        context.orgDataStore.edit { prefs ->
            val current = decodeSmartAlbums(prefs[Keys.smartAlbums])
                .filterNot { it.id == id }
            prefs[Keys.smartAlbums] = encodeSmartAlbums(current)
        }
    }

    private fun encodeMeta(map: Map<String, ItemMeta>): String {
        val root = JSONObject()
        for ((key, m) in map) {
            val obj = JSONObject()
            obj.put("tags", JSONArray(m.tags.toList()))
            obj.put("rating", m.rating)
            obj.put("caption", m.caption)
            root.put(key, obj)
        }
        return root.toString()
    }

    private fun decodeMeta(raw: String?): Map<String, ItemMeta> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, ItemMeta>()
            root.keys().forEach { key ->
                val obj = root.optJSONObject(key) ?: return@forEach
                val tagsArr = obj.optJSONArray("tags")
                val tags = mutableSetOf<String>()
                if (tagsArr != null) {
                    for (i in 0 until tagsArr.length()) {
                        tagsArr.optString(i).trim().takeIf { it.isNotEmpty() }
                            ?.let { tags.add(it) }
                    }
                }
                val meta = ItemMeta(
                    tags = tags,
                    rating = obj.optInt("rating", 0).coerceIn(0, 5),
                    caption = obj.optString("caption", ""),
                )
                if (!meta.isEmpty) result[key] = meta
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeSmartAlbums(albums: List<SmartAlbum>): String {
        val arr = JSONArray()
        for (album in albums) {
            arr.put(
                JSONObject()
                    .put("id", album.id)
                    .put("name", album.name)
                    .put("query", album.query),
            )
        }
        return arr.toString()
    }

    private fun decodeSmartAlbums(raw: String?): List<SmartAlbum> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                val seenIds = HashSet<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank() || !seenIds.add(id)) continue
                    add(
                        SmartAlbum(
                            id = id,
                            name = obj.optString("name"),
                            query = obj.optString("query"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Evaluasi query album pintar.
 *
 * Sintaks: query alami yang sama dengan pencarian ([searchMedia]:
 * "video minggu lalu", ">50mb", "foto 2024", kata fuzzy nama/album)
 * ditambah token khusus:
 * - `tag:liburan` — item harus punya tag itu (boleh diulang, semua wajib).
 * - `rating:4` — rating minimal 4; `rating:>=4`, `rating:>3`,
 *   `rating:<=2`, `rating:<3`, `rating:=5` (persis) juga bisa.
 *
 * Batas jujur: overload tanpa [meta] tidak punya data tag/rating, jadi
 * token `tag:`/`rating:` di sana tidak akan pernah cocok (hasil kosong)
 * alih-alih diam-diam diabaikan dan album jadi lebih luas dari maksudnya.
 * Pakai overload dengan meta dari [OrganizeStore.meta] untuk album
 * yang memakai token tersebut.
 *
 * Query kosong = semua item, terbaru dulu.
 */
fun evalSmartAlbum(query: String, items: List<MediaItem>): List<MediaItem> =
    evalSmartAlbum(query, items, emptyMap())

fun evalSmartAlbum(
    query: String,
    items: List<MediaItem>,
    meta: Map<String, ItemMeta>,
): List<MediaItem> = if (query.isBlank()) items.sortedByDescending { it.sortTimeMs }
    else searchMedia(items, query, meta = meta)
