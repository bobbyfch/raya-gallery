package com.limaraya.raya.data

import android.content.Context
import android.provider.MediaStore
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A row with no group is a successful scan that found no supported label.
 * [unreadable] remembers a failed read for this exact file revision so the
 * automatic background scan terminates instead of retrying the same broken
 * file on every trigger; a changed revision is scanned again.
 */
internal data class ObservedAiLabel(
    val group: AiCollectionGroup?,
    val unreadable: Boolean = false,
)

internal data class AiScanSource(val item: MediaItem, val revision: String, val cacheable: Boolean)
internal data class PreparedAiSources(
    val sources: List<AiScanSource>,
    val cached: Map<String, ObservedAiLabel>,
)

internal object AiCollectionsCache {
    // Increment when the AI parser or stored result format changes.
    private const val cacheSchema = 2
    private const val maxEntries = 30_000
    private val lock = Mutex()

    internal fun read(input: DataInputStream): Map<String, ObservedAiLabel> {
        if (input.readInt() != cacheSchema || input.readUTF() != AI_LABEL_DB_VERSION) return emptyMap()
        val count = input.readInt()
        require(count in 0..maxEntries)
        return buildMap(count) {
            repeat(count) {
                val revision = input.readUTF()
                require(revision.length == 64)
                val action = input.readInt()
                // -1 = terbaca tanpa label AI, -2 = gagal dibaca revisi ini.
                val group = if (action < 0) null else {
                    AiCollectionGroup(AiCollectionAction.entries[action], input.readUTF().ifBlank { null })
                }
                put(revision, ObservedAiLabel(group, unreadable = action == -2))
            }
        }
    }

    internal fun write(output: DataOutputStream, rows: Map<String, ObservedAiLabel>) {
        val entries = rows.entries.asSequence().drop((rows.size - maxEntries).coerceAtLeast(0)).toList()
        output.writeInt(cacheSchema)
        output.writeUTF(AI_LABEL_DB_VERSION)
        output.writeInt(entries.size)
        entries.forEach { (revision, result) ->
            output.writeUTF(revision)
            output.writeInt(
                result.group?.action?.ordinal ?: if (result.unreadable) -2 else -1)
            result.group?.let { output.writeUTF(it.provider.orEmpty().take(100)) }
        }
    }

    private fun readSaved(context: Context): Map<String, ObservedAiLabel> =
        context.galleryToolFile("ai-collections.bin").readToolState(::read).orEmpty()

    suspend fun prepare(context: Context, items: List<MediaItem>): PreparedAiSources =
        withContext(Dispatchers.IO) {
            val visible = items.filter { !it.trashed && it.uri.scheme == "content" && it.uri.authority == MediaStore.AUTHORITY }
                .distinctBy { it.volumeName to it.key }
            val versions = mediaVolumeVersions(context, visible.map(MediaItem::volumeName))
            val sources = visible.map { item ->
                val version = versions[item.volumeName]
                AiScanSource(
                    item, item.galleryToolRevision(version),
                    version != null && item.generationModified > 0L,
                )
            }
            val stored = lock.withLock { readSaved(context) }
            PreparedAiSources(sources, buildMap {
                sources.forEach { source ->
                    if (source.cacheable) stored[source.revision]?.let { put(source.revision, it) }
                }
            })
        }

    /** Lupakan kegagalan baca agar pemindaian berikutnya mencobanya lagi. */
    suspend fun forgetUnreadable(context: Context) {
        withContext(Dispatchers.IO) {
            lock.withLock {
                val saved = readSaved(context)
                val kept = saved.filterValues { !it.unreadable }
                if (kept.size != saved.size) {
                    context.galleryToolFile("ai-collections.bin")
                        .writeToolState { write(it, kept) }
                }
            }
        }
    }

    suspend fun save(context: Context, updates: Map<String, ObservedAiLabel>) {
        if (updates.isEmpty()) return
        withContext(Dispatchers.IO) {
            lock.withLock {
                val file = context.galleryToolFile("ai-collections.bin")
                val merged = mergeBoundedCacheRows(readSaved(context), updates, maxEntries)
                file.writeToolState { write(it, merged) }
            }
        }
    }
}
