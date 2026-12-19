package com.limaraya.raya.data

import android.content.Context
import android.provider.MediaStore
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A row with no group is a successful scan that found no supported label. */
internal data class ObservedAiLabel(val group: AiCollectionGroup?)

internal data class AiScanSource(val item: MediaItem, val revision: String, val cacheable: Boolean)
internal data class PreparedAiSources(
    val sources: List<AiScanSource>,
    val cached: Map<String, ObservedAiLabel>,
)

internal object AiCollectionsCache {
    // Increment when the AI parser or stored result format changes.
    private const val cacheSchema = 1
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
                val group = if (action == -1) null else {
                    AiCollectionGroup(AiCollectionAction.entries[action], input.readUTF().ifBlank { null })
                }
                put(revision, ObservedAiLabel(group))
            }
        }
    }

    internal fun write(output: DataOutputStream, rows: Map<String, ObservedAiLabel>) {
        val entries = rows.entries.toList().takeLast(maxEntries)
        output.writeInt(cacheSchema)
        output.writeUTF(AI_LABEL_DB_VERSION)
        output.writeInt(entries.size)
        entries.forEach { (revision, result) ->
            output.writeUTF(revision)
            output.writeInt(result.group?.action?.ordinal ?: -1)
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

    suspend fun save(context: Context, updates: Map<String, ObservedAiLabel>) {
        if (updates.isEmpty()) return
        withContext(Dispatchers.IO) {
            lock.withLock {
                val file = context.galleryToolFile("ai-collections.bin")
                val merged = readSaved(context).toMutableMap()
                updates.forEach { (revision, result) ->
                    merged.remove(revision)
                    merged[revision] = result
                }
                file.writeToolState { write(it, merged) }
            }
        }
    }
}
