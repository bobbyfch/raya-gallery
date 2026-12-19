package com.limaraya.raya.data

import java.io.File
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

    private fun make(root: File, path: String, timestamp: Long): File =
        root.resolve(path).apply {
            parentFile?.mkdirs()
            writeText("temporary")
            check(setLastModified(timestamp))
        }
}
