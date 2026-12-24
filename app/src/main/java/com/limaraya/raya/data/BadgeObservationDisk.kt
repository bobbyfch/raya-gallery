package com.limaraya.raya.data

import android.content.Context
import android.os.SystemClock
import android.provider.MediaStore
import android.util.AtomicFile
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Only hashed, versioned visible MediaStore revisions + two booleans are persisted.
 * No filenames, coordinates, original metadata, or images. The cache is disposable,
 * app-private, excluded from backup, and never used to discover media. */
internal data class BadgeDiskRequest(val item: MediaItem, val key: BadgeRevisionKey)

internal object BadgeObservationDisk {
    private const val schema = 1
    internal const val maxEntries = 6000
    private const val writeIntervalMs = 15_000L
    private val lock = Mutex()
    private var rows: LinkedHashMap<String, BadgeFlags>? = null
    private var lastVersions: Map<String, String> = emptyMap()
    private var lastWrite = 0L
    private var dirty = false

    internal fun read(input: DataInputStream): Map<String, BadgeFlags> {
        if (input.readInt() != schema || input.readUTF() != AI_LABEL_DB_VERSION) return emptyMap()
        val count = input.readInt()
        require(count in 0..maxEntries)
        return buildMap(count) {
            repeat(count) {
                val key = input.readUTF()
                val bits = input.readUnsignedByte()
                require(key.length == 65 && key.last() in '1'..'3' &&
                    key.dropLast(1).all { it in '0'..'9' || it in 'a'..'f' } && bits in 0..3)
                put(key, BadgeFlags(gps = (bits and 1) != 0, ai = (bits and 2) != 0))
            }
        }
    }

    internal fun write(output: DataOutputStream, values: Map<String, BadgeFlags>) {
        val entries = values.entries.asSequence().drop((values.size - maxEntries).coerceAtLeast(0)).toList()
        output.writeInt(schema)
        output.writeUTF(AI_LABEL_DB_VERSION)
        output.writeInt(entries.size)
        entries.forEach { (key, flags) ->
            output.writeUTF(key)
            output.writeByte((if (flags.gps) 1 else 0) or (if (flags.ai) 2 else 0))
        }
    }

    private fun file(context: Context) = AtomicFile(File(context.cacheDir, "gallery-badge-observations.bin"))

    /** Refresh mounted-provider versions once per authoritative grid source, not per cell. */
    suspend fun prepare(context: Context): Map<String, String> = withContext(Dispatchers.IO) {
        val volumes = try { MediaStore.getExternalVolumeNames(context) } catch (_: Exception) { emptySet() }
        val versions = mediaVolumeVersions(context, volumes)
        lock.withLock {
            if (lastVersions.isNotEmpty() && lastVersions != versions) clearBadgeObservations()
            lastVersions = versions
            if (rows == null) {
                val cache = file(context)
                val saved = if (cache.baseFile.length() <= 1_000_000L)
                    cache.readToolState(::read).orEmpty() else emptyMap()
                rows = LinkedHashMap<String, BadgeFlags>(256, 0.75f, true).apply { putAll(saved) }
            }
            versions
        }
    }

    private fun prefix(request: BadgeDiskRequest, versions: Map<String, String>): String? {
        val item = request.item
        if (item.id < 0 || item.uri.authority != "media" || item.trashed || item.generationModified <= 0L) return null
        val version = versions[item.volumeName] ?: return null
        return item.galleryToolRevision(version)
    }

    private fun mask(key: BadgeRevisionKey): Int = (if (key.gps) 1 else 0) or (if (key.ai) 2 else 0)

    internal fun lookup(rows: Map<String, BadgeFlags>, prefix: String, mask: Int): BadgeFlags? {
        if (mask == 0) return BadgeFlags()
        fun masked(flags: BadgeFlags) = BadgeFlags((mask and 1) != 0 && flags.gps, (mask and 2) != 0 && flags.ai)
        rows["$prefix$mask"]?.let { return masked(it) }
        rows["${prefix}3"]?.let { return masked(it) }
        if (mask == 3) {
            val gps = rows["${prefix}1"] ?: return null
            val ai = rows["${prefix}2"] ?: return null
            return BadgeFlags(gps.gps, ai.ai)
        }
        return null
    }

    /** Read only the requests in the current settled viewport. */
    suspend fun restore(requests: List<BadgeDiskRequest>, versions: Map<String, String>): Map<BadgeRevisionKey, BadgeFlags> =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val cache = rows ?: return@withLock emptyMap()
                if (versions != lastVersions) return@withLock emptyMap()
                buildMap {
                    requests.forEach { request ->
                        val prefix = prefix(request, versions) ?: return@forEach
                        val bits = mask(request.key)
                        val full = lookup(cache, prefix, bits)
                        if (full != null) put(request.key, full)
                        else if (bits == 3) {
                            lookup(cache, prefix, 1)?.let { put(request.key.copy(ai = false), it) }
                            lookup(cache, prefix, 2)?.let { put(request.key.copy(gps = false), it) }
                        }
                    }
                }
            }
        }

    /** One coalesced write after successful idle scans, never one write per thumbnail.
     * A cancelled/failed scan is not recorded. If the process dies before a write,
     * the next launch simply scans that viewport again. */
    suspend fun record(context: Context, requests: List<BadgeDiskRequest>, versions: Map<String, String>) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val cache = rows ?: return@withLock
                if (versions != lastVersions) return@withLock
                for (request in requests) {
                    val prefix = prefix(request, versions) ?: continue
                    val bits = mask(request.key)
                    if (bits == 0) continue
                    val flags = cachedBadgeFlags(request.key) ?: continue
                    if (cache.put("$prefix$bits", flags) != flags) dirty = true
                }
                while (cache.size > maxEntries) cache.remove(cache.keys.first())
                val now = SystemClock.elapsedRealtime()
                if (dirty && (lastWrite == 0L || now - lastWrite >= writeIntervalMs)) {
                    try {
                        file(context).writeToolState { write(it, cache) }
                        lastWrite = now
                        dirty = false
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Cache failure must never delay or disable gallery browsing.
                    }
                }
            }
        }
}
