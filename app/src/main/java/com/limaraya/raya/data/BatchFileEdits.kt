package com.limaraya.raya.data

import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class BatchFileTarget(val item: MediaItem, val name: String)
internal enum class BatchFileStatus { Changed, Unchanged, Conflict, SourceChanged, Unverified }
internal data class BatchFileOutcome(val item: MediaItem, val status: BatchFileStatus)

// Resolve only canonical, typed MediaStore entries on a mounted physical volume.
private fun batchUri(item: MediaItem): Uri? {
    if (item.trashed || item.id <= 0 || item.uri.scheme != "content" ||
        item.uri.authority != MediaStore.AUTHORITY || item.uri.lastPathSegment != item.id.toString() ||
        !Regex("[A-Za-z0-9_-]+").matches(item.volumeName) ||
        item.volumeName in setOf("external", "internal")) return null
    val segments = item.uri.pathSegments
    val kind = if (item.isVideo) "video" else "images"
    if (segments.firstOrNull() !in setOf("external", item.volumeName) ||
        segments.drop(1).dropLast(1) !in listOf(listOf(kind, "media"), listOf("file"))) return null
    val collection = if (item.isVideo) MediaStore.Video.Media.getContentUri(item.volumeName)
        else MediaStore.Images.Media.getContentUri(item.volumeName)
    return ContentUris.withAppendedId(collection, item.id)
}

private fun matchesBatchSnapshot(context: Context, item: MediaItem, uri: Uri): Boolean =
    context.contentResolver.query(uri, arrayOf(
        MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.IS_TRASHED, MediaStore.MediaColumns.IS_PENDING, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.GENERATION_MODIFIED, MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns.DATE_TAKEN,
    ), null, null, null)?.use { row ->
        row.moveToFirst() && row.getString(0) == item.volumeName &&
            row.getString(1).orEmpty().trimEnd('/') == item.relativePath.trimEnd('/') &&
            row.getString(2) == item.name &&
            row.getString(3).orEmpty().equals(item.mimeType, true) &&
            row.getLong(4) == item.sizeBytes && row.getInt(5) == 0 && row.getInt(6) == 0 &&
            row.getLong(7) == item.dateAddedSec &&
            (item.generationModified <= 0 || row.getLong(8) == item.generationModified) &&
            (item.dateModifiedSec <= 0 || row.getLong(9) == item.dateModifiedSec) &&
            row.getLong(10) == item.dateTakenMs
    } == true

private fun checkedUri(context: Context, item: MediaItem): Uri? {
    val uri = batchUri(item) ?: return null
    if (item.volumeName !in MediaStore.getExternalVolumeNames(context) ||
        item.generationModified <= 0 || item.sizeBytes <= 0 || item.dateAddedSec <= 0 ||
        !item.mimeType.startsWith(if (item.isVideo) "video/" else "image/") || item.mimeType.endsWith("/*")) return null
    return uri.takeIf { matchesBatchSnapshot(context, item, it) }
}

internal suspend fun requestBatchDateWrite(context: Context, items: List<MediaItem>): PendingIntent? =
    withContext(Dispatchers.IO) {
        if (items.size !in 1..MAX_BATCH_FILE_ITEMS || items.distinctBy { it.key }.size != items.size) return@withContext null
        try {
            val uris = items.map { checkedUri(context, it) ?: return@withContext null }
            MediaStore.createWriteRequest(context.contentResolver, uris)
        } catch (_: RuntimeException) { null }
    }

internal suspend fun applyBatchDate(context: Context, items: List<MediaItem>, date: Long): List<BatchFileOutcome> =
    withContext(Dispatchers.IO) {
        require(items.size in 1..MAX_BATCH_FILE_ITEMS && items.distinctBy { it.key }.size == items.size)
        require(date in 0..4_102_444_800_000L)
        items.map { item ->
            ensureActive()
            val status = try {
                val uri = checkedUri(context, item)
                when {
                    uri == null -> BatchFileStatus.SourceChanged
                    item.dateTakenMs == date -> BatchFileStatus.Unchanged
                    // DATE_TAKEN index only: never write EXIF, bytes or DATE_MODIFIED.
                    context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.DATE_TAKEN, date) }, null, null) != 1 ->
                        BatchFileStatus.Unverified
                    context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATE_TAKEN), null, null, null)?.use {
                        it.moveToFirst() && it.getLong(0) == date
                    } == true -> BatchFileStatus.Changed
                    else -> BatchFileStatus.Unverified
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { BatchFileStatus.Unverified }
            BatchFileOutcome(item, status)
        }
    }

internal fun batchCopyPath(item: MediaItem): String = if (item.isVideo) "Movies/Raya/" else "Pictures/Raya/"

private fun nameExists(context: Context, path: String, name: String): Boolean =
    context.contentResolver.query(
        MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), arrayOf(MediaStore.MediaColumns._ID),
        "${MediaStore.MediaColumns.RELATIVE_PATH} = ? COLLATE NOCASE AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ? COLLATE NOCASE",
        arrayOf(path, name), null,
    )?.use { it.moveToFirst() } ?: true

internal suspend fun copyBatchFiles(context: Context, targets: List<BatchFileTarget>): List<BatchFileOutcome> =
    withContext(Dispatchers.IO) {
        require(targets.size in 1..MAX_BATCH_FILE_ITEMS && targets.distinctBy { it.item.key }.size == targets.size)
        require(targets.all { it.item.sizeBytes in 1..MAX_BATCH_COPY_BYTES } &&
            targets.sumOf { it.item.sizeBytes } <= MAX_BATCH_COPY_BYTES)
        val buffer = ByteArray(64 * 1024)
        targets.map { target ->
            ensureActive()
            val item = target.item
            val status = copyOne(context, target, buffer)
            BatchFileOutcome(item, status)
        }
    }

private suspend fun copyOne(context: Context, target: BatchFileTarget, buffer: ByteArray): BatchFileStatus =
    withContext(Dispatchers.IO) {
        val item = target.item
        val resolver = context.contentResolver
        val path = batchCopyPath(item)
        var pending: Uri? = null
        var published = false
        try {
            val source = checkedUri(context, item) ?: return@withContext BatchFileStatus.SourceChanged
            if (nameExists(context, path, target.name)) return@withContext BatchFileStatus.Conflict
            val collection = if (item.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val dest = resolver.insert(collection, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, target.name)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, path)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (item.dateTakenMs > 0) put(MediaStore.MediaColumns.DATE_TAKEN, item.dateTakenMs)
            }) ?: return@withContext BatchFileStatus.Unverified
            pending = dest
            // Provider may add a suffix if another app raced us; never silently accept a different name.
            fun destinationNameMatches() = resolver.query(dest, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use {
                it.moveToFirst() && it.getString(0) == target.name &&
                    it.getString(1).orEmpty().trimEnd('/') == path.trimEnd('/')
            } == true
            if (!destinationNameMatches()) return@withContext BatchFileStatus.Conflict
            val expected = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            resolver.openInputStream(source)?.use { input ->
                resolver.openOutputStream(dest, "w")?.use { output ->
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        copied += n
                        if (copied > item.sizeBytes) return@withContext BatchFileStatus.SourceChanged
                        output.write(buffer, 0, n)
                        expected.update(buffer, 0, n)
                    }
                } ?: return@withContext BatchFileStatus.Unverified
            } ?: return@withContext BatchFileStatus.Unverified
            if (copied != item.sizeBytes) return@withContext BatchFileStatus.SourceChanged
            val actual = MessageDigest.getInstance("SHA-256")
            var verified = 0L
            resolver.openInputStream(dest)?.use { input ->
                while (true) {
                    ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    verified += n
                    if (verified > copied) return@withContext BatchFileStatus.Unverified
                    actual.update(buffer, 0, n)
                }
            } ?: return@withContext BatchFileStatus.Unverified
            if (verified != copied || !expected.digest().contentEquals(actual.digest())) return@withContext BatchFileStatus.Unverified
            if (checkedUri(context, item) != source) return@withContext BatchFileStatus.SourceChanged
            if (!destinationNameMatches()) return@withContext BatchFileStatus.Conflict
            ensureActive()
            published = resolver.update(dest, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1
            if (published && destinationNameMatches()) BatchFileStatus.Changed else BatchFileStatus.Unverified
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { BatchFileStatus.Unverified }
        finally {
            // Only clean up a record created by this invocation, never a selected original.
            if (!published) pending?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }


/** Request Android consent for actual rename targets; date and rename share identical URI/snapshot checks. */
internal suspend fun requestBatchRenameWrite(context: Context, targets: List<BatchFileTarget>): PendingIntent? {
    if (!validRenameBatch(targets)) return null
    return requestBatchDateWrite(context, targets.map { it.item })
}

private fun validRenameBatch(targets: List<BatchFileTarget>): Boolean =
    targets.size in 1..MAX_BATCH_FILE_ITEMS &&
        targets.distinctBy { it.item.key }.size == targets.size &&
        targets.all { validRenameTarget(it.item.name, it.name) } &&
        targets.distinctBy { batchFileConflictKey(it.item.volumeName, it.item.relativePath, it.name) }.size == targets.size

private fun renameTargetOccupied(context: Context, target: BatchFileTarget): Boolean {
    val item = target.item
    // Include photos and videos in the destination folder on the same volume.
    // Partial-read permissions may hide other files. MediaProvider chooses a
    // unique physical destination; never write a raw path or delete conflicts.
    val path = item.relativePath.trimEnd('/')
    return context.contentResolver.query(
        MediaStore.Files.getContentUri(item.volumeName),
        arrayOf(MediaStore.MediaColumns._ID),
        "(${MediaStore.MediaColumns.RELATIVE_PATH} = ? COLLATE NOCASE OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ? COLLATE NOCASE) AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ? COLLATE NOCASE AND ${MediaStore.MediaColumns._ID} != ?",
        arrayOf(path, "$path/", target.name, item.id.toString()), null,
    )?.use { it.moveToFirst() } ?: true
}

/** Change only the MediaStore display name; never copy, overwrite, or delete file bytes. */
internal suspend fun applyBatchRename(context: Context, targets: List<BatchFileTarget>): List<BatchFileOutcome> =
    withContext(Dispatchers.IO) {
        require(validRenameBatch(targets))
        val occupiedOriginals = targets.mapTo(HashSet()) {
            batchFileConflictKey(it.item.volumeName, it.item.relativePath, it.item.name)
        }
        targets.map { target ->
            ensureActive()
            val item = target.item
            val status = try {
                val uri = checkedUri(context, item)
                when {
                    uri == null -> BatchFileStatus.SourceChanged
                    target.name == item.name -> BatchFileStatus.Unchanged
                    batchFileConflictKey(item.volumeName, item.relativePath, target.name) in occupiedOriginals ->
                        BatchFileStatus.Conflict
                    renameTargetOccupied(context, target) -> BatchFileStatus.Conflict
                    context.contentResolver.update(uri, ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, target.name)
                    }, null, null) != 1 -> BatchFileStatus.Unverified
                    context.contentResolver.query(uri, arrayOf(
                        MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH,
                        MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.SIZE,
                        MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.IS_TRASHED,
                        MediaStore.MediaColumns.IS_PENDING,
                    ), null, null, null)?.use { row ->
                        row.moveToFirst() && row.getString(0) == target.name &&
                            row.getString(1).orEmpty().trimEnd('/') == item.relativePath.trimEnd('/') &&
                            row.getString(2) == item.volumeName && row.getLong(3) == item.sizeBytes &&
                            row.getString(4).orEmpty().equals(item.mimeType, true) &&
                            row.getInt(5) == 0 && row.getInt(6) == 0
                    } == true -> BatchFileStatus.Changed
                    else -> BatchFileStatus.Unverified
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { BatchFileStatus.Unverified }
            BatchFileOutcome(item, status)
        }
    }
