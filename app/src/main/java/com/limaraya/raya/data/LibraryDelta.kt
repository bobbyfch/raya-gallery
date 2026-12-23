package com.limaraya.raya.data

/** A smaller inventory query can detect deletion and visibility changes that
 * GENERATION_MODIFIED alone cannot represent. IDs must be unique in the
 * currently mounted volume; unsupported/ambiguous inventories fall back. */
internal data class LibraryRowStamp(
    val id: Long,
    val key: String,
    val volume: String,
    val generation: Long,
    val modified: Long,
    val trashed: Boolean,
)

internal data class LibraryDelta(
    val retainedIds: Set<Long>,
    val changedIds: Set<Long>,
)

internal fun planLibraryDelta(
    previous: List<LibraryRowStamp>,
    inventory: List<LibraryRowStamp>,
    volume: String,
): LibraryDelta? {
    fun valid(row: LibraryRowStamp) =
        row.id >= 0 && row.volume == volume && row.generation > 0 && row.key.isNotEmpty()
    val old = HashMap<Long, LibraryRowStamp>(previous.size)
    for (row in previous) {
        if (!valid(row) || old.put(row.id, row) != null) return null
    }
    val retained = HashSet<Long>()
    val changed = HashSet<Long>()
    for (row in inventory) {
        if (!valid(row) || row.id in retained || row.id in changed) return null
        if (old[row.id] == row) retained += row.id else changed += row.id
    }
    // Absent IDs are removed, including rows that became ineligible.
    return LibraryDelta(retained, changed)
}
