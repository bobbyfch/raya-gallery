package com.limaraya.raya.data

internal enum class MediaAccess { None, Limited, Full }

internal fun resolveMediaAccess(
    apiLevel: Int,
    legacyStorage: Boolean = false,
    photos: Boolean = false,
    videos: Boolean = false,
    selected: Boolean = false,
): MediaAccess = when {
    apiLevel < 33 -> if (legacyStorage) MediaAccess.Full else MediaAccess.None
    photos && videos -> MediaAccess.Full
    photos || videos || (apiLevel >= 34 && selected) -> MediaAccess.Limited
    else -> MediaAccess.None
}

/** Default scope for browse, recommendations and local export pickers. Vault items are not MediaStore entries. */
internal fun inVisibleLibrary(
    key: String,
    bucket: Long,
    trashed: Boolean,
    hiddenBuckets: Set<Long>,
    archivedKeys: Set<String>,
    includeArchive: Boolean = false,
): Boolean = !trashed && bucket !in hiddenBuckets && (includeArchive || key !in archivedKeys)

internal fun List<MediaItem>.visibleLibrary(
    hiddenBuckets: Set<Long>,
    archivedKeys: Set<String>,
    includeArchive: Boolean = false,
): List<MediaItem> = filter {
    inVisibleLibrary(it.key, it.bucketId, it.trashed, hiddenBuckets, archivedKeys, includeArchive)
}

/** The global browse and archive scopes share one ordered projection. */
internal fun partitionGalleryScope(
    source: List<MediaItem>, hiddenBuckets: Set<Long>, archivedKeys: Set<String>,
): Pair<List<MediaItem>, List<MediaItem>> = partitionRetainingSource(source) { item ->
    when {
        item.trashed || item.bucketId in hiddenBuckets -> GalleryRowGroup.Excluded
        item.key in archivedKeys -> GalleryRowGroup.Secondary
        else -> GalleryRowGroup.Primary
    }
}
