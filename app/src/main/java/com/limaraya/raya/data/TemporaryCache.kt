package com.limaraya.raya.data

import java.io.File
import java.nio.file.Files

private const val Day = 86_400_000L
private const val Hour = 3_600_000L
private val shareCopy = Regex("""(?:raya_[A-Za-z0-9_-]+|[A-Za-z0-9._-]+_[a-z0-9]+)\.(?:jpg|png|webp)""")
private val compressCopy = Regex("""compress-[A-Za-z0-9_-]+\.(?:jpg|jpeg|png|webp)""")
private val trustedUpdate = Regex("""RayaGallery-\d+\.apk|raya-gallery-(?:nightly-\d{8}-[0-9a-f]{7}|\d+\.\d+\.\d+(?:-rc\.[1-9]\d*)?)\.apk""")

private val stagedFilmDir = Regex("""raya-(?:maker|memory-film)-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}""")
private val stagedFilmFile = Regex("""(?:frame-\d+\.jpg|preview\.mp4|film\.mp4|soundtrack\.audio)""")

/** One maintenance pass per app process. Never walk the media library or
 * recurse into arbitrary cache directories. Only our known expired files. */
internal fun pruneTemporaryGalleryCache(root: File, now: Long = System.currentTimeMillis()) {
    // Refuse a symbolic root before constructing or traversing any child.
    // A child inside a symbolic parent need not be a symlink itself.
    if (Files.isSymbolicLink(root.toPath())) return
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
    // Process death can strand a private video draft. Only the exact generated
    // UUID directories and expected regular children may be retired. Do not
    // touch recent drafts or follow any symlink/unknown nested content.
    // A killed process can leave selected source snapshots in a private redaction
    // session. Retire only expired generated UUID directories and known files,
    // never a fresh session, symlink, or unexpected child.
    val redact = root.resolve("redact")
    val redactDirectory = Regex("""[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}""")
    val redactFile = Regex("""(?:raya_-?[0-9]+\.png|void_clean_-?[0-9]+\.tmp)""")
    if (!Files.isSymbolicLink(redact.toPath())) redact.listFiles()?.forEach { dir ->
        val age = dir.lastModified().takeIf { it > 0 && it <= now }?.let { now - it } ?: return@forEach
        if (age < Hour || !redactDirectory.matches(dir.name) || Files.isSymbolicLink(dir.toPath()) || !dir.isDirectory) return@forEach
        val entries = dir.listFiles() ?: return@forEach
        if (entries.any { !redactFile.matches(it.name) || Files.isSymbolicLink(it.toPath()) || !it.isFile }) return@forEach
        entries.forEach { it.delete() }
        dir.delete()
    }
    root.listFiles()?.forEach { dir ->
        val age = dir.lastModified().takeIf { it > 0 && it <= now }?.let { now - it } ?: return@forEach
        if (age < Day || !stagedFilmDir.matches(dir.name) || Files.isSymbolicLink(dir.toPath()) || !dir.isDirectory) return@forEach
        val entries = dir.listFiles() ?: return@forEach
        if (entries.any { !stagedFilmFile.matches(it.name) || Files.isSymbolicLink(it.toPath()) || !it.isFile }) return@forEach
        entries.forEach { it.delete() }
        dir.delete() // only succeeds when empty
    }
}
