package com.limaraya.raya.data

/** The same relative folder path on two volumes represents two different folders. */
internal data class CollectionFolderKey(val volume: String, val relativePath: String)

/** A template is a user-chosen collection label, never a separate archive or physical folder. */
internal enum class CollectionKind {
    General, Chapter, Journey, Exhibition, Inspiration, People, PhotoWalk
}

internal data class RayaCollection(
    val id: String,
    val name: String,
    val folderKeys: Set<CollectionFolderKey> = emptySet(),
    val mediaKeys: Set<String> = emptySet(),
    val excludedKeys: Set<String> = emptySet(),
    val description: String = "",
    val kind: CollectionKind = CollectionKind.General,
    /** Sampul pilihan manual; null = sampul bawaan otomatis. */
    val coverChoice: CoverChoice? = null,
    val pinned: Boolean = false,
) {
    /** Kunci referensi sampul, turunan coverChoice agar tidak drift. */
    val preferredCoverKey: String? get() = coverChoice?.refKey
}

/** Contains references only. No source items are copied, rewritten or moved. */
internal data class CollectionMediaRef(
    val key: String,
    val folder: CollectionFolderKey?,
    val trashed: Boolean = false,
)

internal fun collectionFolderKey(volume: String, relativePath: String): CollectionFolderKey? {
    val path = relativePath.trim('/').split('/').filter(String::isNotEmpty)
    if (volume.isBlank() || path.isEmpty() || path.any { it == "." || it == ".." }) return null
    return CollectionFolderKey(volume, path.joinToString("/"))
}

private fun collectionVolume(item: MediaItem): String = item.volumeName.ifBlank {
    if (item.uri.authority == "media") item.uri.pathSegments.firstOrNull().orEmpty() else ""
}

internal fun collectionFolderKey(item: MediaItem): CollectionFolderKey? =
    collectionFolderKey(item.volumeName, item.relativePath)

internal fun collectionMediaRef(item: MediaItem): CollectionMediaRef {
    val volume = collectionVolume(item)
    return CollectionMediaRef(
        key = "${volume.length}:$volume${item.key}",
        folder = collectionFolderKey(item),
        trashed = item.trashed,
    )
}

internal fun normalizedCollectionName(name: String): String? =
    name.trim().takeIf { it.isNotEmpty() && it.length <= 64 && it.none(Char::isISOControl) }

internal const val MAX_COLLECTION_DESCRIPTION = 500
internal fun normalizedCollectionDescription(description: String): String? =
    description.trim().takeIf { it.length <= MAX_COLLECTION_DESCRIPTION &&
        it.none { char -> char.isISOControl() && char != '\n' } }

/** Reject a stale or excluded cover at selection time. A missing reference may return later
 * (for example an unmounted SD card); display resolves to a visible fallback meanwhile. */
internal fun setCollectionCoverChoice(collection: RayaCollection, choice: CoverChoice?): RayaCollection {
    if (choice == null) return collection.copy(coverChoice = null)
    if (!choice.valid()) return collection
    val ref = CollectionMediaRef(choice.refKey, choice.folder)
    return if (collection.includes(ref)) collection.copy(coverChoice = choice) else collection
}

internal fun setCollectionCover(collection: RayaCollection, ref: CollectionMediaRef?): RayaCollection =
    if (ref?.trashed == true) collection
    else setCollectionCoverChoice(collection, ref?.let { CoverChoice.legacy(it.key, it.folder) })

/** Sampul terbukti bukan anggota lagi tanpa perlu fotonya tampil. */
internal fun collectionCoverStructurallyGone(collection: RayaCollection): Boolean {
    val choice = collection.coverChoice ?: return false
    if (!choice.valid() || choice.refKey in collection.excludedKeys) return true
    if (choice.refKey in collection.mediaKeys) return false
    val folder = choice.folder ?: return false
    return folder !in collection.folderKeys
}

/** Koleksi yang sampulnya terbukti harus direset ke sampul bawaan. */
internal fun collectionCoverResets(
    collections: List<RayaCollection>,
    visible: List<CoverIdentity>,
    trashed: List<CoverIdentity>,
    archivedKeys: Set<String>,
): Set<String> {
    val byRef = visible.associateBy(CoverIdentity::refKey)
    val byUri = visible.associateBy(CoverIdentity::uri)
    val trashByUri = trashed.associateBy(CoverIdentity::uri)
    return collections.mapNotNull { collection ->
        val choice = collection.coverChoice ?: return@mapNotNull null
        if (collectionCoverStructurallyGone(collection)) return@mapNotNull collection.id
        val uri = choice.effectiveUri()
        val candidate = byRef[choice.refKey] ?: byUri[uri]
        val inTrash = trashByUri[uri]?.let(choice::matches) == true
        val memberNow = candidate?.let {
            collection.includes(CollectionMediaRef(it.refKey, it.folder, it.trashed))
        }
        collection.id.takeIf {
            coverShouldReset(choice, candidate, memberNow, archivedKeys, inTrash)
        }
    }.toSet()
}

internal fun insertCollectionItems(collection: RayaCollection, items: Iterable<CollectionMediaRef>): RayaCollection {
    val keys = items.filterNot { it.trashed }.mapTo(HashSet()) { it.key }
    return collection.copy(mediaKeys = collection.mediaKeys + keys, excludedKeys = collection.excludedKeys - keys)
}

internal fun excludeCollectionItems(collection: RayaCollection, items: Iterable<CollectionMediaRef>): RayaCollection {
    val refs = items.toList()
    val keys = refs.mapTo(HashSet()) { it.key }
    val inherited = refs.filter { it.folder.linkedIn(collection) }.mapTo(HashSet()) { it.key }
    val next = collection.copy(
        mediaKeys = collection.mediaKeys - keys,
        excludedKeys = collection.excludedKeys + inherited,
    )
    return if (collectionCoverStructurallyGone(next)) next.copy(coverChoice = null) else next
}

internal fun moveCollectionItems(
    collections: List<RayaCollection>,
    sourceId: String,
    destinationIds: Set<String>,
    refs: List<CollectionMediaRef>,
): List<RayaCollection> {
    val source = collections.firstOrNull { it.id == sourceId } ?: return collections
    val destinations = collections.filter { it.id != sourceId && it.id in destinationIds }
    if (destinations.isEmpty()) return collections
    val eligible = refs.filter(source::includes)
    if (eligible.isEmpty()) return collections
    return collections.map {
        when {
            it.id == sourceId -> excludeCollectionItems(it, eligible)
            it.id in destinationIds -> insertCollectionItems(it, eligible)
            else -> it
        }
    }
}

internal enum class CollectionFolderVisibility { StorageUnavailable, AccessLimited, NotInLibrary }

internal fun missingCollectionFolders(
    followed: Set<CollectionFolderKey>,
    indexed: Set<CollectionFolderKey>,
    mountedVolumes: Set<String>?,
    fullMediaAccess: Boolean,
): Map<CollectionFolderKey, CollectionFolderVisibility> = buildMap {
    for (folder in followed - indexed) {
        val reason = when {
            mountedVolumes != null && folder.volume !in mountedVolumes -> CollectionFolderVisibility.StorageUnavailable
            !fullMediaAccess -> CollectionFolderVisibility.AccessLimited
            else -> CollectionFolderVisibility.NotInLibrary
        }
        put(folder, reason)
    }
}

internal fun replaceCollectionFolder(
    collection: RayaCollection,
    from: CollectionFolderKey,
    to: CollectionFolderKey,
): RayaCollection {
    if (from == to || from !in collection.folderKeys) return collection
    val canonical = collectionFolderKey(to.volume, to.relativePath) ?: return collection
    if (canonical == from) return collection
    val next = collection.copy(folderKeys = collection.folderKeys - from + canonical)
    return if (collectionCoverStructurallyGone(next)) next.copy(coverChoice = null) else next
}

private fun CollectionFolderKey?.linkedIn(collection: RayaCollection): Boolean =
    this != null && this in collection.folderKeys

internal fun RayaCollection.includes(ref: CollectionMediaRef): Boolean =
    !ref.trashed && ref.key !in excludedKeys && (ref.key in mediaKeys || ref.folder.linkedIn(this))

internal fun <T> resolveCollection(
    collection: RayaCollection,
    items: Iterable<T>,
    refOf: (T) -> CollectionMediaRef,
): List<T> {
    val seen = HashSet<String>()
    return items.filter { item ->
        val ref = refOf(item)
        collection.includes(ref) && seen.add(ref.key)
    }
}

internal fun resolveCollectionItems(collection: RayaCollection, items: Iterable<MediaItem>): List<MediaItem> =
    resolveCollection(collection, items, ::collectionMediaRef)

/** Build once per library revision; each count touches only the collection's references. */
internal class CollectionRefIndex(refs: Iterable<CollectionMediaRef>) {
    private data class Indexed(val ordinal: Int, val ref: CollectionMediaRef)
    private val byKey = HashMap<String, Indexed>()
    private val byFolder = HashMap<CollectionFolderKey, MutableList<Indexed>>()

    init {
        for ((ordinal, ref) in refs.withIndex()) {
            if (ref.trashed) continue
            val indexed = Indexed(ordinal, ref)
            if (byKey.putIfAbsent(ref.key, indexed) != null) continue
            ref.folder?.let { folder -> byFolder.getOrPut(folder) { ArrayList() }.add(indexed) }
        }
    }

    fun count(collection: RayaCollection): Int =
        collection.folderKeys.sumOf { byFolder[it]?.size ?: 0 } +
            collection.mediaKeys.count { key ->
                val ref = byKey[key]?.ref
                ref != null && !ref.folder.linkedIn(collection) && key !in collection.excludedKeys
            } -
            collection.excludedKeys.count { byKey[it]?.ref?.folder.linkedIn(collection) }

    fun coverKey(collection: RayaCollection): String? {
        collection.preferredCoverKey?.let { key ->
            val candidate = byKey[key]?.ref
            if (candidate != null && collection.includes(candidate)) return key
        }
        var cover: Indexed? = null
        fun consider(candidate: Indexed) {
            if (candidate.ordinal < (cover?.ordinal ?: Int.MAX_VALUE)) cover = candidate
        }
        for (key in collection.mediaKeys) {
            if (key !in collection.excludedKeys) byKey[key]?.let(::consider)
        }
        for (folder in collection.folderKeys) {
            byFolder[folder]?.firstOrNull { it.ref.key !in collection.excludedKeys }?.let(::consider)
        }
        return cover?.ref?.key
    }
}

internal class CollectionLibraryIndex(items: Iterable<MediaItem>) {
    private val itemsByKey = HashMap<String, MediaItem>()
    private val refs = CollectionRefIndex(items.asSequence().filterNot { it.trashed }.map {
        collectionMediaRef(it).also { ref -> itemsByKey.putIfAbsent(ref.key, it) }
    }.asIterable())

    fun count(collection: RayaCollection): Int = refs.count(collection)
    fun cover(collection: RayaCollection): MediaItem? {
        // Pilihan penuh wajib cocok id+uri+revision, bukan hanya refKey:
        // id yang dipakai ulang foto lain tidak boleh jadi sampul.
        val choice = collection.coverChoice
        if (choice != null && choice.valid()) {
            val candidate = itemsByKey[choice.refKey]
            if (candidate != null && !candidate.trashed && choice.matches(candidate.coverIdentity()) &&
                collection.includes(collectionMediaRef(candidate))
            ) return candidate
            return refs.coverKey(collection.copy(coverChoice = null))?.let(itemsByKey::get)
        }
        return refs.coverKey(collection)?.let(itemsByKey::get)
    }
}

/** A direct pick and an album link are independent references. */
internal fun removeDirectCollectionItems(collection: RayaCollection, items: Iterable<CollectionMediaRef>): RayaCollection {
    val next = collection.copy(mediaKeys = collection.mediaKeys - items.map { it.key }.toSet())
    return if (collectionCoverStructurallyGone(next)) next.copy(coverChoice = null) else next
}

/** Lepas tautan folder; sampul dari folder itu ikut reset ke bawaan. */
internal fun removeCollectionFolders(
    collection: RayaCollection,
    folders: Set<CollectionFolderKey>,
): RayaCollection {
    val next = collection.copy(folderKeys = collection.folderKeys - folders)
    return if (collectionCoverStructurallyGone(next)) next.copy(coverChoice = null) else next
}

internal fun addCollectionReferences(
    collection: RayaCollection,
    items: Iterable<CollectionMediaRef>,
    folders: Set<CollectionFolderKey>,
): RayaCollection = insertCollectionItems(collection.copy(folderKeys = collection.folderKeys + folders), items)

internal data class CollectionWorkspace<T>(
    val byAlbum: Map<CollectionFolderKey, List<T>>,
    val direct: List<T>,
    val all: List<T>,
)

internal fun <T> collectionWorkspace(
    collection: RayaCollection,
    items: Iterable<T>,
    refOf: (T) -> CollectionMediaRef,
): CollectionWorkspace<T> {
    val albums = collection.folderKeys.associateWith { ArrayList<T>() }
    val direct = ArrayList<T>()
    val all = ArrayList<T>()
    val seen = HashSet<String>()
    for (item in items) {
        val ref = refOf(item)
        if (!collection.includes(ref) || !seen.add(ref.key)) continue
        ref.folder?.let { albums[it]?.add(item) }
        if (ref.key in collection.mediaKeys) direct.add(item)
        all.add(item)
    }
    return CollectionWorkspace(albums, direct, all)
}

/** Both tabs share one in-memory selection until it is confirmed or discarded. */
internal data class CollectionSelection(
    val media: Set<String> = emptySet(),
    val albums: Set<CollectionFolderKey> = emptySet(),
) {
    val isNotEmpty: Boolean get() = media.isNotEmpty() || albums.isNotEmpty()
    fun toggleMedia(key: String) = copy(media = if (key in media) media - key else media + key)
    fun toggleAlbum(key: CollectionFolderKey) = copy(albums = if (key in albums) albums - key else albums + key)
}


/** Lossless union of references when no exclusion would need interpretation across folders.
 * The source collections are left intact; no library snapshot or media transfer is involved. */
internal fun mergeManualCollectionReferences(
    sources: List<RayaCollection>,
    id: String,
    name: String,
): RayaCollection? {
    if (sources.size < 2 || sources.any { it.excludedKeys.isNotEmpty() }) return null
    val title = normalizedCollectionName(name) ?: return null
    return RayaCollection(
        id, title, sources.flatMapTo(HashSet()) { it.folderKeys },
        sources.flatMapTo(HashSet()) { it.mediaKeys },
    )
}
