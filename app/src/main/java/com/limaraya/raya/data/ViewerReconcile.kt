package com.limaraya.raya.data

/**
 * Snapshot viewer mengikuti library hidup: urutan snapshot dipertahankan,
 * tetapi item yang sudah masuk Sampah (dari layar mana pun) atau hilang
 * dari library tidak lagi bisa dibuka dari snapshot lama. Viewer yang
 * memang dibuka dari Sampah tetap menampilkan item sampahnya. Item
 * eksternal (id < 0, grant URI sendiri) tidak disentuh.
 */
internal fun <T> reconcileViewerSnapshot(
    snapshot: List<T>,
    live: List<T>,
    trashed: List<T>,
    fromTrash: Boolean,
    keyOf: (T) -> String,
    idOf: (T) -> Long,
): List<T> {
    if (snapshot.isEmpty() || snapshot.all { idOf(it) < 0 }) return snapshot
    val liveByKey = live.associateBy(keyOf)
    val trashedByKey = trashed.associateBy(keyOf)
    return snapshot.mapNotNull { item ->
        val key = keyOf(item)
        when {
            idOf(item) < 0 -> item
            key in liveByKey -> liveByKey.getValue(key)
            fromTrash && key in trashedByKey -> trashedByKey.getValue(key)
            else -> null
        }
    }
}

internal fun reconcileViewerSnapshot(
    snapshot: List<MediaItem>,
    live: List<MediaItem>,
    trashed: List<MediaItem>,
    fromTrash: Boolean,
): List<MediaItem> = reconcileViewerSnapshot(
    snapshot, live, trashed, fromTrash, MediaItem::key, MediaItem::id,
)

/** Jendela kunci snapshot di sekitar posisi sekarang, untuk saved state. */
internal fun viewerRestoreWindow(
    keys: List<String>,
    currentKey: String?,
    radius: Int = 250,
): List<String> {
    if (keys.isEmpty()) return emptyList()
    val center = keys.indexOf(currentKey).takeIf { it >= 0 } ?: 0
    val from = (center - radius).coerceAtLeast(0)
    val to = (center + radius + 1).coerceAtMost(keys.size)
    return keys.subList(from, to)
}

/** Bangun ulang daftar viewer dari kunci tersimpan sesudah process death. */
internal fun <T> restoreViewerItems(
    keys: List<String>,
    live: List<T>,
    trashed: List<T>,
    keyOf: (T) -> String,
): List<T> {
    if (keys.isEmpty()) return emptyList()
    val byKey = HashMap<String, T>(live.size + trashed.size)
    trashed.forEach { byKey[keyOf(it)] = it }
    live.forEach { byKey[keyOf(it)] = it }
    val seen = HashSet<String>()
    return keys.mapNotNull { key -> byKey[key]?.takeIf { seen.add(key) } }
}

internal fun restoreViewerItems(
    keys: List<String>,
    live: List<MediaItem>,
    trashed: List<MediaItem>,
): List<MediaItem> = restoreViewerItems(keys, live, trashed, MediaItem::key)
