package com.limaraya.raya.data

import java.util.Locale

/** Metadata-only evidence. Capture time must not be substituted by import time.
 * A physical album is identified by storage volume and normalized relative path.
 * This type deliberately has no GPS/place-name or face/model inference.
 */
internal data class RelatedMomentFact<T>(
    val item: T,
    val key: String,
    val capturedMs: Long,
    val physicalAlbum: String?,
    val tags: Set<String> = emptySet(),
    // True only when the candidate shares a verified, non-excluded collection with the source.
    val sharedCollection: Boolean = false,
    val people: Set<String> = emptySet(),
    val placeLabel: String = "",
)

internal enum class RelatedMomentReason { SharedTag, NearbyCapture, SameCollection, SameAlbum, SamePersonLabel, SamePlaceLabel }

internal data class RelatedMomentMatch<T>(
    val item: T,
    val key: String,
    val reasons: Set<RelatedMomentReason>,
    val score: Int,
    val captureDistanceMs: Long,
)

private const val NEARBY_CAPTURE_MS = 90L * 60L * 1000L

/** Stable, bounded top-k. Caller supplies only visible, authorized candidates.
 * Work is linear in the number of rows with a tiny (max 12) retained shortlist.
 * A no-op checkpoint is useful for pure tests; the UI calls ensureActive.
 */
internal fun <T> rankRelatedMoments(
    source: RelatedMomentFact<T>,
    candidates: Sequence<RelatedMomentFact<T>>,
    limit: Int = 8,
    checkpoint: () -> Unit = {},
): List<RelatedMomentMatch<T>> {
    val cap = limit.coerceIn(0, 12)
    if (cap == 0) return emptyList()
    val sourceTags = source.tags.asSequence().map { it.trim().lowercase(Locale.ROOT) }
        .filter(String::isNotEmpty).toHashSet()
    val sourcePeople = source.people.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
    val sourcePlace = source.placeLabel.takeIf { it.isNotBlank() }
    val order = compareByDescending<RelatedMomentMatch<T>> { it.score }
        .thenBy { it.captureDistanceMs }.thenBy { it.key }
    val best = ArrayList<RelatedMomentMatch<T>>(cap)
    candidates.forEachIndexed { index, candidate ->
        if (index % 256 == 0) checkpoint()
        if (candidate.key == source.key) return@forEachIndexed
        val sameAlbum = source.physicalAlbum != null && source.physicalAlbum == candidate.physicalAlbum
        val sharedTag = sourceTags.isNotEmpty() && candidate.tags.any {
            it.trim().lowercase(Locale.ROOT) in sourceTags
        }
        val samePerson = sourcePeople.isNotEmpty() && candidate.people.any { it.lowercase(Locale.ROOT) in sourcePeople }
        val samePlace = sourcePlace != null && candidate.placeLabel.equals(sourcePlace, true)
        val distance = if (source.capturedMs > 0L && candidate.capturedMs > 0L) {
            kotlin.math.abs(source.capturedMs - candidate.capturedMs)
        } else Long.MAX_VALUE
        val nearby = distance <= NEARBY_CAPTURE_MS
        if (!sameAlbum && !sharedTag && !nearby && !candidate.sharedCollection && !samePerson && !samePlace) return@forEachIndexed
        // A common label or capture window is more specific than folder membership.
        val score = (if (sharedTag) 12 else 0) + (if (nearby) 8 else 0) +
            (if (candidate.sharedCollection) 10 else 0) + (if (sameAlbum) 4 else 0) +
            (if (samePerson) 14 else 0) + (if (samePlace) 6 else 0)
        val worst = best.lastOrNull()
        if (best.size == cap && worst != null &&
            (score < worst.score || (score == worst.score && distance > worst.captureDistanceMs) ||
                (score == worst.score && distance == worst.captureDistanceMs && candidate.key >= worst.key))
        ) return@forEachIndexed
        // The library normally has unique keys, but do not show a duplicate on a stale projection.
        if (best.any { it.key == candidate.key }) return@forEachIndexed
        val match = RelatedMomentMatch(
            candidate.item, candidate.key,
            buildSet {
                if (sharedTag) add(RelatedMomentReason.SharedTag)
                if (nearby) add(RelatedMomentReason.NearbyCapture)
                if (candidate.sharedCollection) add(RelatedMomentReason.SameCollection)
                if (sameAlbum) add(RelatedMomentReason.SameAlbum)
                if (samePerson) add(RelatedMomentReason.SamePersonLabel)
                if (samePlace) add(RelatedMomentReason.SamePlaceLabel)
            },
            score, distance,
        )
        val position = best.indexOfFirst { order.compare(match, it) < 0 }
        if (position < 0) best.add(match) else best.add(position, match)
        if (best.size > cap) best.removeAt(best.lastIndex)
    }
    checkpoint()
    return best
}

internal fun relatedMomentAlbum(volumeName: String, relativePath: String): String? {
    val path = relativePath.trim('/').split('/').filter(String::isNotEmpty)
    if (volumeName.isBlank() || path.isEmpty() || path.any { it == "." || it == ".." }) return null
    return "${volumeName.length}:$volumeName/${path.joinToString("/")}"
}

/** Membership lookup only for collections that actually contain the source.
 * Direct references form a union; linked-folder exclusions form an intersection
 * over collections linking that folder, so one valid membership is sufficient.
 * Construct once, not once per candidate or per collection.
 */
internal class RelatedCollectionLookup(source: CollectionMediaRef, collections: List<RayaCollection>) {
    private val direct = HashSet<String>()
    private val byFolder = HashMap<CollectionFolderKey, Set<String>>()

    init {
        if (!source.trashed) for (collection in collections) {
            if (source.key in collection.excludedKeys) continue
            if (source.key !in collection.mediaKeys && source.folder?.let { it in collection.folderKeys } != true) continue
            collection.mediaKeys.forEach { key ->
                if (key !in collection.excludedKeys) direct.add(key)
            }
            collection.folderKeys.forEach { folder ->
                byFolder[folder] = byFolder[folder]?.intersect(collection.excludedKeys) ?: collection.excludedKeys
            }
        }
    }

    val hasMembership: Boolean get() = direct.isNotEmpty() || byFolder.isNotEmpty()

    fun contains(ref: CollectionMediaRef): Boolean =
        !ref.trashed && (ref.key in direct ||
            ref.folder?.let { folder -> byFolder[folder]?.let { ref.key !in it } } == true)
}

internal fun MediaItem.relatedMomentFact(
    meta: Map<String, ItemMeta>,
    collectionLookup: RelatedCollectionLookup? = null,
): RelatedMomentFact<MediaItem> {
    val local = meta[key]?.forMedia(this)
    return RelatedMomentFact(
        item = this, key = key, capturedMs = dateTakenMs,
        physicalAlbum = relatedMomentAlbum(volumeName, relativePath),
        tags = local?.tags.orEmpty(),
        sharedCollection = collectionLookup?.let { it.hasMembership && it.contains(collectionMediaRef(this)) } == true,
        people = local?.people.orEmpty(),
        placeLabel = local?.placeLabel.orEmpty(),
    )
}

internal fun MediaItem.isRelatedMomentVisible(hidden: Set<Long>, archived: Set<String>): Boolean =
    id >= 0 && inVisibleLibrary(key, bucketId, trashed, hidden, archived)
