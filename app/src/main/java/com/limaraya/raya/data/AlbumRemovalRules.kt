package com.limaraya.raya.data

import java.util.Locale
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SecureDirectoryStream

internal data class AlbumFolderIdentity(val volume: String, val path: String)

internal fun exactAlbumFolder(rows: List<AlbumFolderIdentity>): AlbumFolderIdentity? {
    if (rows.isEmpty()) return null
    val normalized = rows.map { row ->
        val path = selectionFolderPath(row.path) ?: return null
        if (!row.volume.matches(Regex("[A-Za-z0-9_-]+")) || row.volume in setOf("external", "internal")) return null
        AlbumFolderIdentity(row.volume, path)
    }
    return normalized.distinct().singleOrNull()
}

/** Only leaf-like album paths, never storage roots, Android/private or hidden directories. */
internal fun removableAlbumFolder(identity: AlbumFolderIdentity): Boolean {
    val path = selectionFolderPath(identity.path) ?: return false
    if (identity.volume in setOf("external", "internal") || !identity.volume.matches(Regex("[A-Za-z0-9_-]+"))) return false
    val parts = path.trimEnd('/').split('/')
    return parts.size >= 2 && !parts.first().equals("Android", true) && parts.none { it.startsWith('.') }
}

internal fun albumTreeMatches(expected: AlbumFolderIdentity, documentId: String): Boolean {
    if (!removableAlbumFolder(expected)) return false
    val colon = documentId.indexOf(':')
    if (colon <= 0) return false
    val root = documentId.substring(0, colon)
    val volume = if (root.equals("primary", true)) "external_primary" else root.lowercase(Locale.ROOT)
    val path = selectionFolderPath(documentId.substring(colon + 1)) ?: return false
    return volume.equals(expected.volume, ignoreCase = true) && path == selectionFolderPath(expected.path)
}

/** A move into the same folder or its descendants can't empty the old folder. */
internal fun albumMoveDestination(source: AlbumFolderIdentity, destination: AlbumFolderIdentity): Boolean {
    val from = selectionFolderPath(source.path) ?: return false
    val to = selectionFolderPath(destination.path) ?: return false
    return source.volume == destination.volume && !to.startsWith(from, ignoreCase = true)
}

internal data class AlbumMediaStamp(
    val id: Long, val added: Long, val modified: Long, val generation: Long, val bytes: Long, val name: String,
)

internal fun albumRowsUnchanged(expected: List<AlbumMediaStamp>, actual: List<AlbumMediaStamp>): Boolean =
    expected.size == expected.distinctBy { it.id }.size && actual.size == actual.distinctBy { it.id }.size &&
        expected.size == actual.size && expected.toSet() == actual.toSet()


/** Android's UnixSecureDirectoryStream uses unlinkat(AT_REMOVEDIR), never
 * unlink on regular files and never recursive removal. A provider without
 * this facility is unsupported; no unsafe fallback. Anchor each parent and
 * reject symlink traversal, including a replacement between checks.
 */
internal fun deleteOnlyEmptyAlbumDirectory(root: File, relativePath: String): Boolean {
    val validated = selectionFolderPath(relativePath) ?: return false
    val segments = validated.trimEnd('/').split('/')
    if (segments.size < 2) return false
    fun descend(stream: SecureDirectoryStream<Path>, index: Int) {
        val name = Paths.get(segments[index])
        if (index == segments.lastIndex) stream.deleteDirectory(name)
        else stream.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS).use { descend(it, index + 1) }
    }
    if (Files.isSymbolicLink(root.toPath())) return false
    Files.newDirectoryStream(root.toPath()).use { opened ->
        val secure = opened as? SecureDirectoryStream<Path> ?: return false
        descend(secure, 0)
    }
    return true
}
