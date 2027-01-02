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
    if (snapshot === live || snapshot.isEmpty() || snapshot.all { idOf(it) < 0 }) return snapshot
    // Albums and restore windows can be tiny compared to a 100k-item library.
    // Only allocate entries for the keys we will actually return.
    val wanted = snapshot.asSequence().filter { idOf(it) >= 0 }.map(keyOf).toHashSet()
    val liveByKey = HashMap<String, T>(wanted.size)
    for (item in live) {
        val key = keyOf(item)
        if (key in wanted) liveByKey[key] = item
    }
    val trashedByKey = if (fromTrash) {
        val result = HashMap<String, T>()
        for (item in trashed) {
            val key = keyOf(item)
            if (key in wanted && key !in liveByKey) result[key] = item
        }
        result
    } else emptyMap()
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
    // ArrayList, bukan subList: hasil ini disimpan rememberSaveable;
    // AbstractList$SubList tidak Serializable dan crash saat
    // onSaveInstanceState sesudah Viewer dibuka lalu Home ditekan.
    return ArrayList(keys.subList(from, to))
}

/** Save only the local window, not a temporary list of every library key. */
internal fun <T> localViewerRestoreWindow(
    items: List<T>, currentKey: String?, keyOf: (T) -> String, idOf: (T) -> Long,
): List<String> {
    if (currentKey == null || items.any { idOf(it) < 0L }) return emptyList()
    val center = items.indexOfFirst { keyOf(it) == currentKey }
    if (center < 0) return emptyList()
    val from = (center - 250).coerceAtLeast(0)
    val end = (center.toLong() + 251).coerceAtMost(items.size.toLong()).toInt()
    return ArrayList(items.subList(from, end).map(keyOf))
}

/** Bangun ulang daftar viewer dari kunci tersimpan sesudah process death. */
internal fun <T> restoreViewerItems(
    keys: List<String>,
    live: List<T>,
    trashed: List<T>,
    keyOf: (T) -> String,
): List<T> {
    if (keys.isEmpty()) return emptyList()
    val wanted = keys.toHashSet()
    val byKey = HashMap<String, T>(wanted.size)
    trashed.forEach { item -> keyOf(item).let { if (it in wanted) byKey[it] = item } }
    live.forEach { item -> keyOf(item).let { if (it in wanted) byKey[it] = item } }
    val seen = HashSet<String>()
    return keys.mapNotNull { key -> byKey[key]?.takeIf { seen.add(key) } }
}

internal fun restoreViewerItems(
    keys: List<String>,
    live: List<MediaItem>,
    trashed: List<MediaItem>,
): List<MediaItem> = restoreViewerItems(keys, live, trashed, MediaItem::key)
