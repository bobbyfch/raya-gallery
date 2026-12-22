package com.limaraya.raya.data

import java.io.File
import java.nio.file.Files

private const val Day = 86_400_000L
private val shareCopy = Regex("""(?:raya_[A-Za-z0-9_-]+|[A-Za-z0-9._-]+_[a-z0-9]+)\.(?:jpg|png|webp)""")
private val compressCopy = Regex("""compress-[A-Za-z0-9_-]+\.(?:jpg|jpeg|png|webp)""")
private val trustedUpdate = Regex("""raya-gallery-(?:nightly-\d{8}-[0-9a-f]{7}|\d+\.\d+\.\d+(?:-rc\.[1-9]\d*)?)\.apk""")

/** One maintenance pass per app process. Never walk the media library or delete directories. */
internal fun pruneTemporaryGalleryCache(root: File, now: Long = System.currentTimeMillis()) {
    fun prune(dir: File, names: Regex, maxAge: Long) {
        if (Files.isSymbolicLink(dir.toPath())) return
        dir.listFiles()?.forEach { candidate ->
            val age = candidate.lastModified().takeIf { it > 0 && it <= now }?.let { now - it } ?: return@forEach
            if (age >= maxAge && names.matches(candidate.name) && !Files.isSymbolicLink(candidate.toPath()) &&
                candidate.isFile) candidate.delete()
        }
    }
    prune(root, compressCopy, Day)
    prune(root.resolve("share"), shareCopy, Day)
    prune(root.resolve("updates"), trustedUpdate, 7 * Day)
}
