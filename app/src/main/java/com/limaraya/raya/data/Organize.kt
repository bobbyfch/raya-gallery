package com.limaraya.raya.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/**
 * Organisasi lokal Raya: tag, rating, caption, cerita foto per item + album pintar.
 * Semua tersimpan di perangkat (DataStore "raya_org", terpisah dari
 * delegate "raya" milik Prefs.kt), nol jaringan.
 *
 * Kunci meta = [MediaItem.key] (uri string), sama seperti favorit/arsip.
 */
/** User-entered precision, separate from MediaStore date/timestamp and EXIF.
 * A year-only estimate never implies January 1; a month never implies a day.
 */
data class CaptureDateEstimate(val year: Int, val month: Int? = null) {
    init {
        require(year in 1000..9999 && (month == null || month in 1..12))
    }

    val label: String get() = month?.let { "$year-${it.toString().padStart(2, '0')}" } ?: year.toString()
}

internal fun parseCaptureDateEstimate(year: String, month: String): CaptureDateEstimate? {
    val y = year.trim().takeIf { it.length == 4 && it.all { c -> c in '0'..'9' } }
        ?.toIntOrNull()?.takeIf { it in 1000..9999 } ?: return null
    val m = if (month.isBlank()) null else {
        month.trim().takeIf { it.length in 1..2 && it.all { c -> c in '0'..'9' } }
            ?.toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    }
    return CaptureDateEstimate(y, m)
}

internal fun parseCaptureDateEstimate(value: String): CaptureDateEstimate? {
    val parts = value.split('-')
    if (parts.size !in 1..2 || parts.size == 2 && parts[1].isBlank()) return null
    return parseCaptureDateEstimate(parts[0], parts.getOrNull(1).orEmpty())
}

internal fun normalizeManualPlace(raw: String): String =
    raw.filterNot(Char::isISOControl).trim().take(120)

internal fun normalizeManualPeople(values: Iterable<String>): Set<String> =
    values.asSequence().map { it.filterNot(Char::isISOControl).trim().take(64) }
        .filter(String::isNotEmpty).distinctBy { it.lowercase(java.util.Locale.ROOT) }.take(32).toSet()

/** URI keys can be recycled. For new private annotations bind to the
 * positive provider-added timestamp and volume; modified timestamps are not
 * suitable because renaming/editing a file must keep its context.
 */
data class ItemContextIdentity(val dateAddedSec: Long, val volume: String) {
    init { require(dateAddedSec > 0L) }
}

internal fun MediaItem.localContextIdentity(): ItemContextIdentity? =
    if (id >= 0 && !trashed && dateAddedSec > 0L) ItemContextIdentity(dateAddedSec,
        volumeName.ifBlank { if (uri.authority == "media") uri.pathSegments.firstOrNull().orEmpty() else "" })
    else null

data class ItemMeta(
    val tags: Set<String> = emptySet(),
    val rating: Int = 0,
    val caption: String = "",
    val captureEstimate: CaptureDateEstimate? = null,
    val placeLabel: String = "",
    val people: Set<String> = emptySet(),
    val contextIdentity: ItemContextIdentity? = null,
) {
    val hasLocalContext: Boolean get() = captureEstimate != null || placeLabel.isNotBlank() || people.isNotEmpty()
    val isEmpty: Boolean get() = tags.isEmpty() && rating <= 0 && caption.isBlank() &&
        !hasLocalContext
}

internal fun ItemMeta.forIdentity(identity: ItemContextIdentity?): ItemMeta =
    if (!hasLocalContext && contextIdentity == null || identity != null && contextIdentity == identity) this
    else copy(captureEstimate = null, placeLabel = "", people = emptySet(), contextIdentity = null)

internal fun ItemMeta.forMedia(item: MediaItem): ItemMeta = forIdentity(item.localContextIdentity())

internal fun ItemMeta.bindContext(identity: ItemContextIdentity?): ItemMeta =
    if (identity != null && hasLocalContext) copy(contextIdentity = identity)
    else copy(captureEstimate = null, placeLabel = "", people = emptySet(), contextIdentity = null)

internal fun normalizeItemMeta(meta: ItemMeta): ItemMeta = meta.copy(
    tags = meta.tags.map { it.trim().take(64) }
        .filter(String::isNotEmpty).toSet().take(32).toSet(),
    rating = meta.rating.coerceIn(0, 5),
    caption = meta.caption.trim().take(2000),
    placeLabel = normalizeManualPlace(meta.placeLabel),
    people = normalizeManualPeople(meta.people),
)

/** Save only the fields the user edited. If a background batch tag arrived
 * while the dialog was open, keep its additions; never reset manual context.
 */
internal fun mergeItemMetaEdits(current: ItemMeta, baseline: ItemMeta, draft: ItemMeta): ItemMeta =
    normalizeItemMeta(current.copy(
        tags = if (draft.tags == baseline.tags) current.tags
            else (current.tags - (baseline.tags - draft.tags)) + (draft.tags - baseline.tags),
        rating = if (draft.rating == baseline.rating) current.rating else draft.rating,
        caption = if (draft.caption == baseline.caption) current.caption else draft.caption,
        captureEstimate = if (draft.captureEstimate == baseline.captureEstimate)
            current.captureEstimate else draft.captureEstimate,
        placeLabel = if (draft.placeLabel == baseline.placeLabel) current.placeLabel else draft.placeLabel,
        people = if (draft.people == baseline.people) current.people
            else (current.people - (baseline.people - draft.people)) + (draft.people - baseline.people),
    ))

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
    val pinned: Boolean = false,
)

private val Context.orgDataStore by preferencesDataStore(name = "raya_org", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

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
            .map { raw -> decodeItemMeta(raw) }
            .catch { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                emit(emptyMap())
            }
            .flowOn(Dispatchers.Default)

    val smartAlbums: Flow<List<SmartAlbum>> =
        context.orgDataStore.data
            .map { prefs -> prefs[Keys.smartAlbums] }
            .distinctUntilChanged()
            .map { raw -> decodeSmartAlbums(raw) }
            .catch { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                emit(emptyList())
            }
            .flowOn(Dispatchers.Default)

    /**
     * Simpan meta satu item. Meta kosong menghapus entri supaya peta
     * tidak membengkak oleh item yang tidak pernah diorganisasi.
     */
    suspend fun setMeta(key: String, meta: ItemMeta) {
        context.orgDataStore.edit { prefs ->
            val current = decodeItemMeta(prefs[Keys.meta]).toMutableMap()
            val clean = normalizeItemMeta(meta)
            if (clean.isEmpty) current.remove(key) else current[key] = clean
            prefs[Keys.meta] = encodeItemMeta(current)
        }
    }

    /** Writes dialog edits atomically against the current row, returning the saved version. */
    suspend fun applyInfoEdits(key: String, baseline: ItemMeta, draft: ItemMeta, identity: ItemContextIdentity?): ItemMeta {
        var result = ItemMeta()
        context.orgDataStore.edit { prefs ->
            val current = decodeItemMeta(prefs[Keys.meta]).toMutableMap()
            result = mergeItemMetaEdits((current[key] ?: ItemMeta()).forIdentity(identity), baseline, draft).bindContext(identity)
            if (result.isEmpty) current.remove(key) else current[key] = result
            prefs[Keys.meta] = encodeItemMeta(current)
        }
        return result
    }

    /** One atomic local transaction. Existing tags, rating and caption are never overwritten. */
    suspend fun addTag(keys: Set<String>, raw: String): BatchTagResult {
        var result = BatchTagResult(0, 0, 0)
        context.orgDataStore.edit { prefs ->
            val (next, plan) = prepareBatchTag(decodeItemMeta(prefs[Keys.meta]), keys, raw)
            if (plan.changed > 0) prefs[Keys.meta] = encodeItemMeta(next)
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

    suspend fun setSmartPinnedSelected(expected: List<SmartAlbum>, pinned: Boolean): Boolean {
        var changed = false
        context.orgDataStore.edit { prefs ->
            val current = decodeSmartAlbums(prefs[Keys.smartAlbums])
            if (expected.isNotEmpty() && current.containsAll(expected)) {
                val ids = expected.mapTo(HashSet()) { it.id }
                val after = current.map { if (it.id in ids) it.copy(pinned = pinned) else it }
                if (after != current) { prefs[Keys.smartAlbums] = encodeSmartAlbums(after); changed = true }
            }
        }
        return changed
    }

    /** Removes rules only, using the exact selected rows. Original files are untouched. */
    suspend fun deleteSmartAlbumsSelected(expected: List<SmartAlbum>): Boolean {
        var changed = false
        context.orgDataStore.edit { prefs ->
            val current = decodeSmartAlbums(prefs[Keys.smartAlbums])
            if (expected.isNotEmpty() && current.containsAll(expected)) {
                val ids = expected.mapTo(HashSet()) { it.id }
                prefs[Keys.smartAlbums] = encodeSmartAlbums(current.filterNot { it.id in ids })
                changed = true
            }
        }
        return changed
    }

    private fun encodeSmartAlbums(albums: List<SmartAlbum>): String {
        val arr = JSONArray()
        for (album in albums) {
            arr.put(
                JSONObject()
                    .put("id", album.id)
                    .put("name", album.name)
                    .put("query", album.query).put("pinned", album.pinned),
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
                            pinned = obj.optBoolean("pinned", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/** Existing key/schema remain compatible. Optional fields omitted when empty,
 * so legacy rows remain compact. These annotations are not file metadata.
 */
internal fun encodeItemMeta(map: Map<String, ItemMeta>): String {
    val root = JSONObject()
    for ((key, m) in map) {
        val obj = JSONObject()
        obj.put("tags", JSONArray(m.tags.toList()))
        obj.put("rating", m.rating)
        obj.put("caption", m.caption)
        m.captureEstimate?.let { date ->
            obj.put("captureEstimate", JSONObject().put("year", date.year).apply {
                date.month?.let { put("month", it) }
            })
        }
        if (m.placeLabel.isNotBlank()) obj.put("placeLabel", m.placeLabel)
        if (m.people.isNotEmpty()) obj.put("people", JSONArray(m.people.toList()))
        m.contextIdentity?.let { identity ->
            if (m.hasLocalContext) obj.put("contextIdentity", JSONObject()
                .put("dateAddedSec", identity.dateAddedSec).put("volume", identity.volume))
        }
        root.put(key, obj)
    }
    return root.toString()
}

internal fun decodeItemMeta(raw: String?): Map<String, ItemMeta> {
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
                    tagsArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { tags.add(it) }
                }
            }
            val date = obj.optJSONObject("captureEstimate")?.let {
                // Unknown month is omitted; malformed precision is not converted to a date.
                val year = it.opt("year") as? Int
                val month = it.opt("month")
                if (year != null && year in 1000..9999 &&
                    (!it.has("month") || month is Int && month in 1..12)
                ) CaptureDateEstimate(year, month as? Int) else null
            }
            val peopleArray = obj.optJSONArray("people")
            val people = if (peopleArray == null) emptySet() else normalizeManualPeople(buildList {
                for (i in 0 until peopleArray.length()) {
                    (peopleArray.opt(i) as? String)?.let(::add)
                }
            })
            val identity = obj.optJSONObject("contextIdentity")?.let {
                val added = it.optLong("dateAddedSec", -1L)
                val volume = it.opt("volume") as? String
                if (added > 0L && volume != null && volume.length <= 80) ItemContextIdentity(added, volume)
                else null
            }
            val meta = ItemMeta(
                tags = tags,
                rating = obj.optInt("rating", 0).coerceIn(0, 5),
                caption = obj.optString("caption", ""),
                captureEstimate = date,
                placeLabel = normalizeManualPlace((obj.opt("placeLabel") as? String).orEmpty()),
                people = people,
                contextIdentity = identity,
            )
            if (!meta.isEmpty) result[key] = meta
        }
        result
    }.getOrDefault(emptyMap())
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
    insights: Map<String, SmartInsight> = emptyMap(),
): List<MediaItem> = if (query.isBlank()) items.sortedByDescending { it.sortTimeMs }
    else searchMedia(items, query, meta = meta, insights = insights)
