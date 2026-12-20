package com.limaraya.raya.data

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val Context.collectionDataStore by preferencesDataStore(name = "raya_collections")

internal class RayaCollectionsStore(context: Context) {
    private val store = context.applicationContext.collectionDataStore
    private val key = stringPreferencesKey("collections_v1")
    val collections: Flow<List<RayaCollection>> = store.data
        .map { saved -> decodeCollections(saved[key]) ?: emptyList() }
        .distinctUntilChanged()
        .catch { error -> if (error is IOException) emit(emptyList()) else throw error }
        .flowOn(Dispatchers.Default)

    suspend fun create(name: String): String? {
        val title = normalizedCollectionName(name) ?: return null
        val id = UUID.randomUUID().toString()
        return if (mutate { current ->
            if (current.any { it.name.equals(title, ignoreCase = true) }) current
            else current + RayaCollection(id, title)
        }) id else null
    }

    /** Save selected references in one transaction; never leaves behind an empty collection. */
    suspend fun createWithItems(name: String, items: List<MediaItem>): String? {
        val title = normalizedCollectionName(name) ?: return null
        val id = UUID.randomUUID().toString()
        return if (mutate { current ->
            if (current.any { it.name.equals(title, ignoreCase = true) }) current
            else {
                val collection = insertCollectionItems(RayaCollection(id, title), items.map(::collectionMediaRef))
                if (collection.mediaKeys.isEmpty()) current else current + collection
            }
        }) id else null
    }

    suspend fun rename(id: String, name: String): Boolean {
        val title = normalizedCollectionName(name) ?: return false
        return mutate { current ->
            if (current.any { it.id != id && it.name.equals(title, ignoreCase = true) }) current
            else current.map { if (it.id == id) it.copy(name = title) else it }
        }
    }

    suspend fun delete(id: String): Boolean = mutate { current -> current.filterNot { it.id == id } }

    suspend fun addItems(collectionIds: Set<String>, items: List<MediaItem>): Boolean {
        val refs = items.map(::collectionMediaRef)
        return updateCollections(collectionIds) { insertCollectionItems(it, refs) }
    }

    suspend fun addFolders(collectionIds: Set<String>, folders: Set<CollectionFolderKey>): Boolean =
        updateCollections(collectionIds) { it.copy(folderKeys = it.folderKeys + folders) }

    suspend fun addReferences(id: String, items: List<MediaItem>, albums: Set<CollectionFolderKey>): Boolean =
        updateCollections(setOf(id)) { addCollectionReferences(it, items.map(::collectionMediaRef), albums) }

    suspend fun removeDirectItems(id: String, items: List<MediaItem>): Boolean =
        updateCollections(setOf(id)) { removeDirectCollectionItems(it, items.map(::collectionMediaRef)) }

    suspend fun removeItems(id: String, items: List<MediaItem>): Boolean {
        val refs = items.map(::collectionMediaRef)
        return updateCollections(setOf(id)) { excludeCollectionItems(it, refs) }
    }

    suspend fun removeFolders(id: String, folders: Set<CollectionFolderKey>): Boolean =
        updateCollections(setOf(id)) { it.copy(folderKeys = it.folderKeys - folders) }

    suspend fun relinkFolder(id: String, from: CollectionFolderKey, to: CollectionFolderKey): Boolean =
        updateCollections(setOf(id)) { replaceCollectionFolder(it, from, to) }

    suspend fun moveItems(sourceId: String, destinationIds: Set<String>, items: List<MediaItem>): Boolean {
        val refs = items.map(::collectionMediaRef)
        return mutate { moveCollectionItems(it, sourceId, destinationIds, refs) }
    }

    private suspend fun updateCollections(ids: Set<String>, block: (RayaCollection) -> RayaCollection): Boolean =
        mutate { current -> current.map { if (it.id in ids) block(it) else it } }

    /** Decode inside DataStore's atomic transaction; a malformed record is never overwritten. */
    private suspend fun mutate(update: (List<RayaCollection>) -> List<RayaCollection>): Boolean =
        withContext(Dispatchers.Default) {
            var changed = false
            try {
                store.edit { saved ->
                    val before = decodeCollections(saved[key]) ?: return@edit
                    val after = update(before)
                    if (after != before) {
                        saved[key] = encodeCollections(after)
                        changed = true
                    }
                }
            } catch (_: IOException) {
                return@withContext false
            }
            changed
        }
}

internal fun encodeCollections(collections: List<RayaCollection>): String =
    JSONObject().apply {
        put("version", 1)
        put("collections", JSONArray().also { rows ->
            collections.forEach { collection ->
                rows.put(JSONObject().apply {
                    put("id", collection.id)
                    put("name", collection.name)
                    put("files", JSONArray(collection.mediaKeys.toList()))
                    put("excluded", JSONArray(collection.excludedKeys.toList()))
                    put("folders", JSONArray().also { folders ->
                        collection.folderKeys.forEach { key ->
                            folders.put(JSONObject().put("volume", key.volume).put("path", key.relativePath))
                        }
                    })
                })
            }
        })
    }.toString()

/** Null means the file is structurally unreadable; the caller must not replace it. */
internal fun decodeCollections(raw: String?): List<RayaCollection>? {
    if (raw == null) return emptyList()
    fun JSONArray.keys(): Set<String> = buildSet {
        for (i in 0 until length()) add(getString(i))
    }
    return try {
        val json = JSONObject(raw)
        if (json.getInt("version") != 1) return null
        val rows = json.getJSONArray("collections")
        val ids = HashSet<String>()
        buildList {
            for (index in 0 until rows.length()) {
                val row = rows.getJSONObject(index)
                val id = row.getString("id")
                if (id.isBlank() || !ids.add(id)) return null
                val name = normalizedCollectionName(row.getString("name")) ?: return null
                val files = row.getJSONArray("files").keys()
                val excluded = row.getJSONArray("excluded").keys()
                val folders = row.getJSONArray("folders")
                val keys = buildSet {
                    for (folderIndex in 0 until folders.length()) {
                        val folder = folders.getJSONObject(folderIndex)
                        val key = collectionFolderKey(folder.getString("volume"), folder.getString("path"))
                            ?: return null
                        add(key)
                    }
                }
                add(RayaCollection(id, name, keys, files, excluded))
            }
        }
    } catch (_: JSONException) {
        null
    }
}
