package com.limaraya.raya.data

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlbumRemovalRulesTest {
    @get:Rule val temp = TemporaryFolder()

    private val source = AlbumFolderIdentity("external_primary", "Pictures/My Album/")
    @Test fun physicalAlbumRequiresOneExactFolderAndVolume() {
        assertEquals(source, exactAlbumFolder(listOf(source, source.copy(path = "Pictures/My Album"))))
        assertNull(exactAlbumFolder(listOf(source, source.copy(path = "Pictures/my Album/"))))
        assertNull(exactAlbumFolder(listOf(source, source.copy(volume = "ab12-cd34"))))
        assertNull(exactAlbumFolder(listOf(source.copy(path = "../DCIM/"))))
        assertNull(exactAlbumFolder(listOf(source.copy(volume = "external"))))
    }
    @Test fun protectedPathsAndWrongTreeCannotBeRemoved() {
        assertTrue(removableAlbumFolder(source))
        assertFalse(removableAlbumFolder(source.copy(path = "Pictures/")))
        assertFalse(removableAlbumFolder(source.copy(path = "Android/media/app/")))
        assertFalse(removableAlbumFolder(source.copy(path = "Pictures/.hidden/")))
        assertTrue(albumTreeMatches(source, "primary:Pictures/My Album"))
        assertFalse(albumTreeMatches(source, "primary:Pictures"))
        assertFalse(albumTreeMatches(source, "primary:Pictures/my Album"))
        assertFalse(albumTreeMatches(source, "ab12-cd34:Pictures/My Album"))
        assertFalse(albumTreeMatches(source, "primary:Pictures/../My Album"))
    }
    @Test fun moveOutsideSourceOnSameVolumeOnly() {
        assertFalse(albumMoveDestination(source, source))
        assertFalse(albumMoveDestination(source, source.copy(path = "Pictures/MY ALBUM/child/")))
        assertFalse(albumMoveDestination(source, source.copy(volume = "ab12-cd34", path = "Pictures/Other/")))
        assertTrue(albumMoveDestination(source, source.copy(path = "Pictures/Other/")))
    }
    @Test fun changedOrDuplicatedMediaMustStopActions() {
        val row = AlbumMediaStamp(1, 10, 11, 12, 100, "photo.jpg")
        assertTrue(albumRowsUnchanged(listOf(row), listOf(row)))
        assertFalse(albumRowsUnchanged(listOf(row), listOf(row.copy(generation = 13))))
        assertFalse(albumRowsUnchanged(listOf(row), listOf(row, row)))
        assertFalse(albumRowsUnchanged(listOf(row, row), listOf(row, row)))
    }
    @Test fun emptyOnlyPrimitiveKeepsNonMediaFilesAndSubfolders() {
        val pictures = temp.newFolder("Pictures")
        val album = File(pictures, "My Album").apply { mkdir() }
        val note = File(album, "notes.txt").apply { writeText("keep") }
        runCatching { deleteOnlyEmptyAlbumDirectory(temp.root, source.path) }
        assertEquals("keep", note.readText())
        note.delete()
        val subfolder = File(album, "nested").apply { mkdir() }
        runCatching { deleteOnlyEmptyAlbumDirectory(temp.root, source.path) }
        assertTrue(subfolder.isDirectory)
        subfolder.delete()
        val removed = deleteOnlyEmptyAlbumDirectory(temp.root, source.path)
        assertEquals(!removed, album.exists())
        assertTrue(pictures.isDirectory)
    }
    @Test fun emptyOnlyPrimitiveDoesNotDeleteReplacementRegularFile() {
        val pictures = temp.newFolder("Pictures")
        val replacement = File(pictures, "My Album").apply { writeText("keep") }
        runCatching { deleteOnlyEmptyAlbumDirectory(temp.root, source.path) }
        assertEquals("keep", replacement.readText())
    }
    @Test fun parentSymlinkIsNeverFollowed() {
        val real = temp.newFolder("Real")
        val album = File(real, "My Album").apply { mkdir() }
        val link = File(temp.root, "Pictures")
        if (runCatching { Files.createSymbolicLink(link.toPath(), real.toPath()) }.isFailure) return
        runCatching { deleteOnlyEmptyAlbumDirectory(temp.root, source.path) }
        assertTrue(album.isDirectory)
        assertTrue(Files.isSymbolicLink(link.toPath()))
    }
}
