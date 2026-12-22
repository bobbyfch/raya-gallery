package com.limaraya.raya.data

import java.text.Collator
import java.util.Locale

enum class AlbumSort {
    Name, Newest, MostItems, Custom, Essential,
}

data class AlbumOrderEntry(
    val id: Long,
    val name: String,
    val newest: Long,
    val count: Int,
    val pinned: Boolean,
    val essential: Boolean = false,
)

/** Pinned albums stay above unpinned albums in every mode. */
fun sortedAlbumIds(
    albums: List<AlbumOrderEntry>,
    sort: AlbumSort,
    savedOrder: List<Long>,
    locale: Locale = Locale.getDefault(),
): List<Long> {
    val positions = savedOrder.withIndex().associate { it.value to it.index }
    val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
    val byName = Comparator<AlbumOrderEntry> { a, b -> collator.compare(a.name, b.name) }
    val secondary = when (sort) {
        AlbumSort.Name -> byName
        AlbumSort.Newest -> compareByDescending<AlbumOrderEntry> { it.newest }.then(byName)
        AlbumSort.MostItems -> compareByDescending<AlbumOrderEntry> { it.count }.then(byName)
        AlbumSort.Essential -> compareByDescending<AlbumOrderEntry> { it.essential }.thenByDescending { it.newest }.then(byName)
        AlbumSort.Custom -> compareBy<AlbumOrderEntry> { positions[it.id] ?: Int.MAX_VALUE }.then(byName)
    }
    return albums.sortedWith(compareByDescending<AlbumOrderEntry> { it.pinned }
        .then(secondary).thenBy { it.id }).map(AlbumOrderEntry::id)
}

/**
 * Preserve non-visible entries (e.g. partial media access) and group positions;
 * only reorder the provided section. Drop before/after by moving into the target index.
 */
fun moveAlbumOrder(
    savedOrder: List<Long>,
    section: List<Long>,
    source: Long,
    target: Long,
): List<Long> {
    val displayed = section.distinct()
    if (source == target || source !in displayed || target !in displayed) return savedOrder
    val members = displayed.toSet()
    val complete = (savedOrder + displayed).distinct()
    val reordered = complete.filter { it in members }.toMutableList()
    val index = reordered.indexOf(target)
    reordered.remove(source)
    reordered.add(index, source)
    val replacement = reordered.iterator()
    return complete.map { if (it in members) replacement.next() else it }
}

internal fun decodeAlbumOrder(raw: String?): List<Long> =
    raw.orEmpty().split(',').mapNotNull(String::toLongOrNull).distinct()
