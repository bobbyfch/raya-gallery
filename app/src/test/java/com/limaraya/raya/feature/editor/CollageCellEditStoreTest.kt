package com.limaraya.raya.feature.editor

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CollageCellEditStoreTest {
    private fun tempCache(): File = Files.createTempDirectory("raya-collage-cell-test").toFile()

    @Test
    fun cellEditLandsInPrivateCacheNeverMediaStore() {
        val cache = tempCache()
        try {
            val file = writeCollageCellEdit(cache, nowMs = 1_700_000_000_000, id = "a1") { out ->
                out.write(byteArrayOf(1, 2, 3))
                true
            }
            // Di bawah cacheDir aplikasi, di subfolder khusus sel kolase.
            assertEquals(collageCellEditDir(cache), file.parentFile)
            assertTrue(file.isFile && file.length() == 3L)
            assertTrue(isCollageCellEditUri("file://" + file.absolutePath))
            // Bukan jalur album/MediaStore yang terlihat pengguna.
            assertFalse(file.absolutePath.contains("Pictures"))
            assertFalse(isCollageCellEditUri("content://media/external/images/media/42"))
            assertFalse(isCollageCellEditUri("file:///storage/emulated/0/Pictures/Raya/edit.jpg"))
            // Tidak ada sisa berkas temp.
            assertTrue(collageCellEditDir(cache).listFiles().orEmpty().none { it.name.endsWith(".tmp") })
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun failedEncodeLeavesNoPartialCellFile() {
        val cache = tempCache()
        try {
            try {
                writeCollageCellEdit(cache, nowMs = 1_700_000_000_000, id = "bad") { false }
                fail("encode failure must throw")
            } catch (_: IllegalStateException) {
                // expected
            }
            assertTrue(collageCellEditDir(cache).listFiles().orEmpty().isEmpty())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun pruneRemovesOnlyOldCellsAndKeepsFreshOnes() {
        val cache = tempCache()
        try {
            val now = 1_700_000_000_000L
            val old = writeCollageCellEdit(cache, now - COLLAGE_CELL_MAX_AGE_MS - 1, "old") {
                it.write(1); true
            }
            old.setLastModified(now - COLLAGE_CELL_MAX_AGE_MS - 1)
            val fresh = writeCollageCellEdit(cache, now, "fresh") { it.write(2); true }
            assertFalse(old.exists())
            assertTrue(fresh.exists())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun partitionSeparatesInternalCellsFromLibraryPhotos() {
        val (cells, library) = partitionCollageCellKeys(
            listOf(
                "content://media/external/images/media/7",
                "file:///data/user/0/app/cache/collage-cells/cell-1-a.jpg",
                "content://media/external/images/media/9",
            ),
        )
        assertEquals(1, cells.size)
        assertEquals(2, library.size)
    }
}
