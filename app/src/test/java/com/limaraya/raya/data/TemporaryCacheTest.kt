package com.limaraya.raya.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assume.assumeNoException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TemporaryCacheTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun expiresOnlyRecognizedPrivateTemporaryFiles() {
        val root = tmp.root
        val now = 1_790_000_000_000L
        val day = 86_400_000L
        val expiredShare = make(root, "share/raya_9fe18a2c.jpg", now - day)
        val recentShare = make(root, "share/raya_9fa2.png", now - day + 1000)
        val expiredCompression = make(root, "compress-114.webp", now - day)
        val recentUpdate = make(root, "updates/raya-gallery-nightly-20261219-ab12345.apk", now - 6 * day)
        val expiredUpdate = make(root, "updates/raya-gallery-1.0.0.apk", now - 8 * day)
        val unknown = make(root, "share/notes.txt", now - 12 * day)
        val nonShare = make(root, "drafts/raya_9fa2.png", now - 12 * day)
        val future = make(root, "compress-future.webp", now + day)

        pruneTemporaryGalleryCache(root, now)

        assertFalse(expiredShare.exists())
        assertFalse(expiredCompression.exists())
        assertFalse(expiredUpdate.exists())
        for (keep in listOf(recentShare, recentUpdate, unknown, nonShare, future)) assertTrue(keep.path, keep.exists())
    }

    @Test fun expiresOnlyOldRecognizedFilmStagingDirectories() {
        val root = tmp.root
        val now = 1_790_000_000_000L
        val old = now - 86_400_000L
        val expired = root.resolve("raya-maker-11111111-1111-1111-1111-111111111111").apply {
            mkdir(); resolve("preview.mp4").writeText("temporary"); check(setLastModified(old))
        }
        val current = root.resolve("raya-maker-22222222-2222-2222-2222-222222222222").apply {
            mkdir(); resolve("frame-1.jpg").writeText("temporary"); check(setLastModified(now))
        }
        val unknown = root.resolve("raya-memory-film-33333333-3333-3333-3333-333333333333").apply {
            mkdir(); resolve("unexpected.txt").writeText("leave"); check(setLastModified(old))
        }
        pruneTemporaryGalleryCache(root, now)
        assertFalse(expired.exists())
        assertTrue(current.exists())
        assertTrue(unknown.exists())
    }

    @Test fun expiresOnlyRecognizedOldRedactionSnapshots() {
        val now = 1_790_000_000_000L
        val root = tmp.root
        val old = root.resolve("redact/11111111-1111-1111-1111-111111111111").apply { mkdirs() }
        old.resolve("raya_123.png").writeText("snapshot")
        old.resolve("void_clean_456.tmp").writeText("temporary")
        check(old.setLastModified(now - 3_600_000L))
        val fresh = root.resolve("redact/22222222-2222-2222-2222-222222222222").apply { mkdirs() }
        fresh.resolve("raya_789.png").writeText("active")
        check(fresh.setLastModified(now))
        val unknown = root.resolve("redact/33333333-3333-3333-3333-333333333333").apply { mkdirs() }
        unknown.resolve("keep.txt").writeText("unknown")
        check(unknown.setLastModified(now - 7_200_000L))
        pruneTemporaryGalleryCache(root, now)
        assertFalse(old.exists())
        assertTrue(fresh.exists())
        assertTrue(unknown.exists())
    }

    @Test fun symbolicRootDoesNotAllowPruningThroughNonSymbolicChildren() {
        val now = 1_790_000_000_000L
        val day = 86_400_000L
        val target = tmp.newFolder("target")
        val share = make(target, "share/raya_9fe18a2c.jpg", now - day)
        val update = make(target, "updates/raya-gallery-1.0.0.apk", now - 8 * day)
        val compression = make(target, "compress-114.webp", now - day)
        val link = tmp.root.resolve("linked-cache").toPath()
        try {
            Files.createSymbolicLink(link, target.toPath())
        } catch (error: UnsupportedOperationException) {
            assumeNoException(error)
        } catch (error: IOException) {
            // Some developer platforms deny creation of a symbolic link.
            assumeNoException(error)
        } catch (error: SecurityException) {
            assumeNoException(error)
        }
        try {
            pruneTemporaryGalleryCache(link.toFile(), now)
            for (keep in listOf(share, update, compression)) assertTrue(keep.path, keep.exists())
        } finally {
            Files.deleteIfExists(link)
        }
    }

    private fun make(root: File, path: String, timestamp: Long): File =
        root.resolve(path).apply {
            parentFile?.mkdirs()
            writeText("temporary")
            check(setLastModified(timestamp))
        }
}
