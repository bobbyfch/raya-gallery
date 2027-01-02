package com.limaraya.raya.data

import android.content.Context
import android.provider.MediaStore
import java.io.DataInputStream
import java.io.DataOutputStream
import java.lang.ref.WeakReference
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

internal fun ObservedAiLabel.badgeObservation(): BadgeFlags? =
    if (unreadable) null else BadgeFlags(ai = group != null)

internal data class AiScanSource(val item: MediaItem, val revision: String, val cacheable: Boolean)

/**
 * [cached] adalah snapshot label untuk revisi dalam pustaka saat ini.
 */
internal data class PreparedAiSources(
    val sources: List<AiScanSource>,
    val cached: Map<String, ObservedAiLabel>,
)

/**
 * Indeks Sumber AI: berkas cache dibaca sekali per proses, label hidup di
 * memori, daftar sumber (hash revisi per item) di-cache per daftar pustaka
 * yang sama, dan grup+hitungan di-cache per revisi label. Membuka sheet,
 * kartu Koleksi, dan ganti chip filter sesudah itu O(1)/O(grup), bukan
 * hash ulang + baca berkas ulang + filter ulang seluruh pustaka.
 *
 * Dulu tiap checkpoint pemindaian (256 item) memicu prepare() penuh di
 * kartu+sheet: SHA-256 100k item + baca cache 30k baris + grup ulang di
 * main thread, dan save() membaca+menulis ulang seluruh berkas. Pada
 * pustaka 100k itu ratusan kali kerja O(n) untuk satu pemindaian.
 */
internal object AiCollectionsCache {
    // Increment when the AI parser or stored result format changes.
    // v3: revisi 32 byte mentah (bukan 64 char hex) + kamus provider +
    // 1 byte aksi; ~34 byte/baris vs ~72. v2 tetap dibaca agar upgrade
    // tidak memaksa pindai ulang seluruh pustaka.
    private const val cacheSchema = 3
    private const val legacyCacheSchema = 2
    // Di atas 100k agar pustaka sebesar itu tidak thrashing: cap lama 30k
    // membuat >30k item tidak pernah ter-cache dan dipindai selamanya.
    private const val maxEntries = 150_000
    /** Tulis berkas sesudah sekian label baru; sisanya di [flush]. */
    private const val writeBatch = 4_096
    private val lock = Mutex()

    private var stored: LinkedHashMap<String, ObservedAiLabel>? = null
    private var storedRevision = 0L
    private var unwritten = 0

    private class SourcesEntry(
        val items: WeakReference<List<MediaItem>>,
        val volumes: Set<String>,
        val versions: Map<String, String>,
        val sources: List<AiScanSource>,
    )

    private var sourcesEntry: SourcesEntry? = null
    private var indexEntry: Triple<List<AiScanSource>, Long, AiIndex<MediaItem>>? = null

    internal fun read(input: DataInputStream): Map<String, ObservedAiLabel> {
        val schema = input.readInt()
        if (schema != cacheSchema && schema != legacyCacheSchema) return emptyMap()
        if (input.readUTF() != AI_LABEL_DB_VERSION) return emptyMap()
        return if (schema == cacheSchema) readV3(input) else readV2(input)
    }

    private fun readV3(input: DataInputStream): Map<String, ObservedAiLabel> {
        val providerCount = input.readInt()
        require(providerCount in 0..32_766)
        // Provider dibagikan sebagai satu String per nama, bukan per baris.
        val providers = Array(providerCount + 1) { index ->
            if (index == 0) null else input.readUTF()
        }
        val count = input.readInt()
        require(count in 0..maxEntries)
        val raw = ByteArray(32)
        return buildMap(count) {
            repeat(count) {
                input.readFully(raw)
                val action = input.readByte().toInt()
                require(action in -2..AiCollectionAction.entries.lastIndex)
                val group = if (action < 0) null else {
                    val providerIndex = input.readShort().toInt()
                    require(providerIndex in 0..providerCount)
                    AiCollectionGroup(AiCollectionAction.entries[action], providers[providerIndex])
                }
                put(hexEncode(raw), ObservedAiLabel(group, unreadable = action == -2))
            }
        }
    }

    private fun readV2(input: DataInputStream): Map<String, ObservedAiLabel> {
        val count = input.readInt()
        require(count in 0..maxEntries)
        val interned = HashMap<String, String>()
        return buildMap(count) {
            repeat(count) {
                val revision = input.readUTF()
                require(revision.length == 64)
                val action = input.readInt()
                require(action in -2..AiCollectionAction.entries.lastIndex)
                // -1 = terbaca tanpa label AI, -2 = gagal dibaca revisi ini.
                val group = if (action < 0) null else {
                    val provider = input.readUTF().ifBlank { null }
                        ?.let { interned.getOrPut(it) { it } }
                    AiCollectionGroup(AiCollectionAction.entries[action], provider)
                }
                put(revision, ObservedAiLabel(group, unreadable = action == -2))
            }
        }
    }

    internal fun write(output: DataOutputStream, rows: Map<String, ObservedAiLabel>) {
        val entries = rows.entries.asSequence()
            .drop((rows.size - maxEntries).coerceAtLeast(0))
            .filter { isHexRevision(it.key) }
            .toList()
        val providers = LinkedHashMap<String, Int>()
        entries.forEach { (_, result) ->
            val provider = result.group?.provider?.take(100)?.takeIf { it.isNotBlank() }
            if (provider != null && provider !in providers && providers.size < 32_766) {
                providers[provider] = providers.size + 1
            }
        }
        output.writeInt(cacheSchema)
        output.writeUTF(AI_LABEL_DB_VERSION)
        output.writeInt(providers.size)
        providers.keys.forEach(output::writeUTF)
        output.writeInt(entries.size)
        val raw = ByteArray(32)
        entries.forEach { (revision, result) ->
            hexDecode(revision, raw)
            output.write(raw)
            output.writeByte(
                result.group?.action?.ordinal ?: if (result.unreadable) -2 else -1)
            result.group?.let {
                val provider = it.provider?.take(100)?.takeIf { name -> name.isNotBlank() }
                output.writeShort(provider?.let(providers::get) ?: 0)
            }
        }
    }

    private fun isHexRevision(revision: String): Boolean =
        revision.length == 64 && revision.all { nibble(it) >= 0 }

    private fun nibble(char: Char): Int = when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + 10
        in 'A'..'F' -> char - 'A' + 10
        else -> -1
    }

    private fun hexDecode(revision: String, out: ByteArray) {
        for (index in out.indices) {
            out[index] = ((nibble(revision[index * 2]) shl 4) or
                nibble(revision[index * 2 + 1])).toByte()
        }
    }

    private fun hexEncode(raw: ByteArray): String {
        val hex = "0123456789abcdef"
        return CharArray(raw.size * 2).apply {
            raw.forEachIndexed { index, byte ->
                val number = byte.toInt() and 255
                this[index * 2] = hex[number ushr 4]
                this[index * 2 + 1] = hex[number and 15]
            }
        }.concatToString()
    }

    /** Caller holds [lock]. Berkas hanya dibaca pada akses pertama per proses. */
    private fun loadLocked(context: Context): LinkedHashMap<String, ObservedAiLabel> =
        stored ?: LinkedHashMap(
            context.galleryToolFile("ai-collections.bin").readToolState(::read).orEmpty(),
        ).also { stored = it }

    /** Caller holds [lock]. */
    private fun writeLocked(context: Context) {
        val rows = stored ?: return
        context.galleryToolFile("ai-collections.bin").writeToolState { write(it, rows) }
        unwritten = 0
    }

    suspend fun prepare(context: Context, items: List<MediaItem>): PreparedAiSources =
        withContext(Dispatchers.IO) {
            val sources = sourcesFor(context, items)
            val cached = lock.withLock {
                val labels = loadLocked(context)
                buildMap {
                    sources.forEach { source -> labels[source.revision]?.let { put(source.revision, it) } }
                }
            }
            PreparedAiSources(sources, cached)
        }

    /**
     * Grup + hitungan untuk [items], ter-cache per (daftar sumber, revisi
     * label): kartu dan sheet berbagi hasil yang sama, membuka sheet
     * sesudah kartu tampil tidak mengulang kerja apa pun. Bangun ulang
     * hanya sesudah label berubah, satu pass di Default, bukan main thread.
     */
    suspend fun index(context: Context, items: List<MediaItem>): AiIndex<MediaItem> = withContext(Dispatchers.IO) {
        val sources = withContext(Dispatchers.IO) { sourcesFor(context, items) }
        val snapshot = lock.withLock {
            val labels = loadLocked(context)
            indexEntry?.takeIf { it.first === sources && it.second == storedRevision }
                ?.let { return@withContext it.third }
            // Salin referensi label selaras sumber di bawah kunci, bangun
            // grup di luar kunci agar save worker tidak tertahan.
            storedRevision to Array(sources.size) { index ->
                val source = sources[index]
                if (source.cacheable) labels[source.revision] else null
            }
        }
        val built = withContext(Dispatchers.Default) {
            val builder = AiIndexBuilder<MediaItem>()
            sources.forEachIndexed { index, source ->
                builder.add(snapshot.second[index], source.item)
            }
            builder.build()
        }
        lock.withLock {
            if (storedRevision == snapshot.first) {
                indexEntry = Triple(sources, snapshot.first, built)
            }
        }
        built
    }

    private suspend fun sourcesFor(context: Context, items: List<MediaItem>): List<AiScanSource> {
        lock.withLock { sourcesEntry }?.let { entry ->
            // Daftar pustaka yang sama + versi volume sama = sumber sama;
            // hash revisi 100k item tidak diulang tiap sheet/kartu dibuka.
            if (entry.items.get() === items &&
                mediaVolumeVersions(context, entry.volumes) == entry.versions
            ) return entry.sources
        }
        val visible = ArrayList<MediaItem>(items.size)
        val seen = HashSet<String>(items.size * 2)
        val volumes = LinkedHashSet<String>()
        for (item in items) {
            if (item.trashed || item.uri.scheme != "content" ||
                item.uri.authority != MediaStore.AUTHORITY
            ) continue
            if (!seen.add(item.volumeName + '\u0000' + item.key)) continue
            visible.add(item)
            volumes.add(item.volumeName)
        }
        val versions = mediaVolumeVersions(context, volumes)
        fun sourceOf(item: MediaItem): AiScanSource {
            val version = versions[item.volumeName]
            return AiScanSource(
                item, item.galleryScanRevision(version),
                true,
            )
        }
        // Keep the first revision pass on one CPU lane rather than
        // competing with image decoding and Compose on several cores.
        val sources = visible.map(::sourceOf)
        lock.withLock {
            sourcesEntry = SourcesEntry(WeakReference(items), volumes, versions, sources)
        }
        return sources
    }

    /** Prefer the durable, more complete AI index over opening the file
     * again for its small thumbnail badge. Unreadable rows are not negatives. */
    suspend fun restoreBadges(context: Context, requests: List<BadgeDiskRequest>,
        versions: Map<String, String>): Map<BadgeRevisionKey, BadgeFlags> =
        withContext(Dispatchers.IO) {
            if (requests.isEmpty()) return@withContext emptyMap()
            val revisions = requests.mapNotNull { request ->
                val item = request.item
                if (item.id < 0 || item.trashed || item.uri.authority != MediaStore.AUTHORITY)
                    null
                else request.key to item.galleryScanRevision(versions[item.volumeName])
            }
            lock.withLock {
                val labels = loadLocked(context)
                buildMap {
                    revisions.forEach { (key, revision) ->
                        labels[revision]?.badgeObservation()?.let { flags ->
                            put(key, flags)
                        }
                    }
                }
            }
        }

    /** Lupakan kegagalan baca agar pemindaian berikutnya mencobanya lagi. */
    suspend fun forgetUnreadable(context: Context) {
        withContext(Dispatchers.IO) {
            lock.withLock {
                val labels = loadLocked(context)
                val before = labels.size
                labels.values.removeAll { it.unreadable }
                if (labels.size != before) {
                    storedRevision++
                    writeLocked(context)
                }
            }
        }
    }

    /**
     * Gabung label baru di memori O(batch). Berkas ditulis berkala, bukan
     * dibaca+ditulis ulang utuh tiap checkpoint; label yang belum tertulis
     * aman hilang bila proses mati (dihitung ulang pemindaian berikutnya),
     * dan [flush] di akhir pemindaian menuliskannya.
     */
    suspend fun save(context: Context, updates: Map<String, ObservedAiLabel>) {
        if (updates.isEmpty()) return
        withContext(Dispatchers.IO) {
            lock.withLock {
                val labels = loadLocked(context)
                for ((revision, label) in updates) {
                    labels.remove(revision)
                    labels[revision] = label
                    while (labels.size > maxEntries) {
                        val eldest = labels.keys.iterator()
                        eldest.next()
                        eldest.remove()
                    }
                }
                storedRevision++
                unwritten += updates.size
                if (unwritten >= writeBatch) writeLocked(context)
            }
        }
    }

    /** Tulis label yang masih tertahan [save]; panggil di akhir pemindaian. */
    suspend fun flush(context: Context) {
        withContext(Dispatchers.IO) {
            lock.withLock { if (unwritten > 0) writeLocked(context) }
        }
    }
}
