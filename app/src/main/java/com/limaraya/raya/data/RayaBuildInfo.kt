package com.limaraya.raya.data

import java.util.Locale

fun rayaAboutBuildLabel(raw: String, locale: Locale = Locale.getDefault()): String? =
    raw.trim().takeIf { Regex("""\d+\.\d+(?:\.\d+)?""").matches(it) }?.let { "Stable · v$it" }

data class StorageAlbumUsage(val id: Long, val name: String, val itemCount: Int, val bytes: Long)

fun largestStorageAlbums(albums: Iterable<StorageAlbumUsage>, limit: Int = 3): List<StorageAlbumUsage> =
    albums.sortedWith(compareByDescending<StorageAlbumUsage> { it.bytes }
        .thenByDescending { it.itemCount }.thenBy { it.id }).take(limit.coerceAtLeast(0))
