package com.limaraya.raya.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class RayaBuildInfo(val version: String, val nightlyDate: String? = null, val revision: String? = null)

private val nightlyVersion = Regex("""^(\d+\.\d+\.\d+)-nightly\.(\d{8})\+([a-fA-F0-9]{7,40})$""")

fun rayaBuildInfo(raw: String, locale: Locale = Locale.getDefault()): RayaBuildInfo {
    val parsed = nightlyVersion.matchEntire(raw) ?: return RayaBuildInfo(raw)
    val (version, date, revision) = parsed.destructured
    val day = runCatching { LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE) }
        .getOrNull() ?: return RayaBuildInfo(raw)
    return RayaBuildInfo(version, day.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)), revision)
}

data class StorageAlbumUsage(val id: Long, val name: String, val itemCount: Int, val bytes: Long)

fun largestStorageAlbums(albums: Iterable<StorageAlbumUsage>, limit: Int = 3): List<StorageAlbumUsage> =
    albums.sortedWith(compareByDescending<StorageAlbumUsage> { it.bytes }
        .thenByDescending { it.itemCount }.thenBy { it.id }).take(limit.coerceAtLeast(0))
