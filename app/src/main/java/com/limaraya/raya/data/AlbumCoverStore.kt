package com.limaraya.raya.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.albumCoverDataStore by preferencesDataStore(name = "raya_album_covers", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

/**
 * Sampul pilihan album folder (termasuk album tertaut, kunci yang sama).
 * Koleksi manual menyimpan pilihannya di baris koleksi sendiri.
 * Album pintar/Sumber AI tidak punya entri di sini: sampul otomatis.
 */
internal class AlbumCoverStore(context: Context) {
    private val store = context.applicationContext.albumCoverDataStore
    private val key = stringPreferencesKey("album_covers_v1")

    val covers: Flow<Map<String, CoverChoice>> = store.data
        .map { saved -> decodeAlbumCovers(saved[key]) ?: emptyMap() }
        .distinctUntilChanged()
        .catch { error -> if (error is kotlinx.coroutines.CancellationException) throw error else emit(emptyMap()) }
        .flowOn(Dispatchers.Default)

    /** Pasang sampul; ditolak bila foto bukan anggota folder saat ini. */
    suspend fun setCover(owner: String, item: MediaItem, members: List<MediaItem>): Boolean {
        val choice = item.coverChoice() ?: return false
        val identities = members.map { it.coverIdentity() }
        return mutate { current -> setFolderCover(current, owner, choice, identities) }
    }

    /** Hapus pilihan: kembali sampul bawaan otomatis. */
    suspend fun clearCover(owner: String): Boolean = mutate { it - owner }

    /** Reset massal yang terbukti definitif; satu transaksi. */
    suspend fun clearCovers(owners: Set<String>): Boolean =
        if (owners.isEmpty()) false else mutate { it - owners }

    /**
     * Gabung hasil restore cadangan yang sudah divalidasi ulang.
     * Pilihan yang sudah ada tidak ditimpa, sama seperti koleksi.
     */
    suspend fun restoreCovers(validated: Map<String, CoverChoice>): Boolean =
        if (validated.isEmpty()) false
        else mutate { current -> (validated + current).entries.take(MAX_ALBUM_COVERS).associate { it.key to it.value } }

    /** Decode di dalam transaksi atomik; catatan rusak tidak ditimpa. */
    private suspend fun mutate(
        update: (Map<String, CoverChoice>) -> Map<String, CoverChoice>,
    ): Boolean = withContext(Dispatchers.Default) {
        var changed = false
        try {
            store.edit { saved ->
                val before = decodeAlbumCovers(saved[key]) ?: return@edit
                val after = update(before)
                if (after != before) {
                    saved[key] = encodeAlbumCovers(after)
                    changed = true
                }
            }
        } catch (_: IOException) {
            return@withContext false
        }
        changed
    }
}
