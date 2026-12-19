package com.limaraya.raya.data

import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class SelectionFolder(val volume: String, val path: String, val label: String)
internal enum class SelectionTransferMode { Copy, Move }

internal enum class SelectionTransferStatus {
    Copied, Moved, SameFolder, Unsupported, CrossVolumeMove, SourceChanged,
    ReadFailed, WriteFailed, VerificationFailed, PermissionDenied,
}

internal data class SelectionTransferOutcome(val itemKey: String, val status: SelectionTransferStatus)
internal data class SelectionTransferProgress(
    val total: Int,
    val processed: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
) {
    val remaining: Int get() = total - processed

    fun record(status: SelectionTransferStatus): SelectionTransferProgress = when (status) {
        SelectionTransferStatus.Copied, SelectionTransferStatus.Moved ->
            copy(processed = processed + 1, succeeded = succeeded + 1)
        SelectionTransferStatus.SameFolder, SelectionTransferStatus.CrossVolumeMove,
        SelectionTransferStatus.Unsupported -> copy(processed = processed + 1, skipped = skipped + 1)
        else -> copy(processed = processed + 1, failed = failed + 1)
    }
}

internal data class SelectionTransferReport(
    val progress: SelectionTransferProgress,
    val outcomes: List<SelectionTransferOutcome>,
    val stopped: Boolean,
)

// Android 16+ grants no more than 2000 URIs per request; leave binder headroom.
internal const val FOLDER_WRITE_CHUNK = 1_000
private val transferVolumePattern = Regex("[A-Za-z0-9_-]+")

internal fun selectionFolderPath(path: String): String? {
    if (path.isBlank() || path.startsWith('/') || '\\' in path || path.any { it.isISOControl() }) return null
    val parts = path.trimEnd('/').split('/')
    if (parts.any { it.isBlank() || it == "." || it == ".." }) return null
    return parts.joinToString("/") + "/"
}

private fun physicalVolume(volume: String): Boolean =
    transferVolumePattern.matches(volume) && volume != "external" && volume != "internal"

internal fun selectionFolders(items: Iterable<MediaItem>): List<SelectionFolder> {
    val folders = linkedMapOf<Pair<String, String>, SelectionFolder>()
    for (item in items) {
        if (item.trashed || !physicalVolume(item.volumeName)) continue
        val path = selectionFolderPath(item.relativePath) ?: continue
        val label = item.bucketName.takeIf { it.isNotBlank() } ?: path.trimEnd('/').substringAfterLast('/')
        folders.putIfAbsent(item.volumeName to path, SelectionFolder(item.volumeName, path, label))
    }
    return folders.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
}

internal fun selectionTransferBlock(
    sourceVolume: String,
    sourcePath: String,
    destination: SelectionFolder,
    mode: SelectionTransferMode,
): SelectionTransferStatus? {
    val path = selectionFolderPath(destination.path) ?: return SelectionTransferStatus.Unsupported
    if (!physicalVolume(sourceVolume) || !physicalVolume(destination.volume)) return SelectionTransferStatus.Unsupported
    if (sourceVolume == destination.volume && selectionFolderPath(sourcePath) == path) {
        return SelectionTransferStatus.SameFolder
    }
    if (mode == SelectionTransferMode.Move && sourceVolume != destination.volume) {
        return SelectionTransferStatus.CrossVolumeMove
    }
    return null
}

private data class FolderSource(
    val uri: Uri,
    val mime: String,
    val name: String,
    val bytes: Long,
)

private fun collectionUri(folderVolume: String, isVideo: Boolean): Uri =
    if (isVideo) MediaStore.Video.Media.getContentUri(folderVolume)
    else MediaStore.Images.Media.getContentUri(folderVolume)

private fun MediaItem.canonicalSource(): Uri? {
    if (trashed || id <= 0 || uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY ||
        uri.lastPathSegment != id.toString() || !physicalVolume(volumeName)
    ) return null
    val segments = uri.pathSegments
    if (segments.firstOrNull() !in setOf("external", volumeName)) return null
    val typed = listOf(if (isVideo) "video" else "images", "media")
    if (segments.drop(1).dropLast(1) != typed && segments.drop(1).dropLast(1) != listOf("file")) return null
    return ContentUris.withAppendedId(collectionUri(volumeName, isVideo), id)
}

private fun readFolderSource(context: Context, item: MediaItem, uri: Uri): FolderSource? {
    val columns = arrayOf(
        MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.RELATIVE_PATH,
        MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.IS_TRASHED, MediaStore.MediaColumns.IS_PENDING, MediaStore.MediaColumns.DATE_ADDED,
    ) + buildList {
        if (item.generationModified > 0) add(MediaStore.MediaColumns.GENERATION_MODIFIED)
        if (item.dateModifiedSec > 0) add(MediaStore.MediaColumns.DATE_MODIFIED)
    }.toTypedArray()
    return context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst() || cursor.getInt(5) != 0 || cursor.getInt(6) != 0 ||
            cursor.getString(0) != item.volumeName || cursor.getString(1)?.let(::selectionFolderPath) != selectionFolderPath(item.relativePath) ||
            (item.dateAddedSec > 0 && cursor.getLong(7) != item.dateAddedSec) ||
            (item.sizeBytes > 0 && cursor.getLong(4) != item.sizeBytes) ||
            (item.generationModified > 0 && cursor.getLong(8) != item.generationModified) ||
            (item.dateModifiedSec > 0 && cursor.getLong(if (item.generationModified > 0) 9 else 8) != item.dateModifiedSec)
        ) return@use null
        val mime = cursor.getString(2).orEmpty()
        val name = cursor.getString(3).orEmpty()
        if (!mime.startsWith(if (item.isVideo) "video/" else "image/") || mime.endsWith("/*") ||
            (item.mimeType.isNotBlank() && !item.mimeType.endsWith("/*") && !mime.equals(item.mimeType, ignoreCase = true)) ||
            name.isBlank() || name != item.name || name == "." || name == ".." || '/' in name || '\\' in name ||
            name.any { it.isISOControl() }
        ) return@use null
        FolderSource(uri, mime, name, if (cursor.isNull(4)) -1 else cursor.getLong(4))
    }
}

internal data class SelectionFolderRoute(val item: MediaItem, val destination: SelectionFolder)
private data class TransferCandidate(val item: MediaItem, val uri: Uri, val target: SelectionFolder, val path: String)

internal suspend fun transferSelectionToFolder(
    context: Context,
    items: List<MediaItem>,
    destination: SelectionFolder,
    mode: SelectionTransferMode,
    approveMove: suspend (PendingIntent) -> Boolean = { false },
    stopRequested: () -> Boolean = { false },
    onProgress: (SelectionTransferProgress) -> Unit = {},
): SelectionTransferReport = transferSelectionRoutes(
    context, items.map { SelectionFolderRoute(it, destination) }, mode, approveMove, stopRequested, onProgress,
)

internal suspend fun transferSelectionRoutes(
    context: Context,
    routes: List<SelectionFolderRoute>,
    mode: SelectionTransferMode,
    approveMove: suspend (PendingIntent) -> Boolean,
    stopRequested: () -> Boolean,
    onProgress: (SelectionTransferProgress) -> Unit,
    skipVisibleNameConflicts: Boolean = false,
    expectedVolumeVersions: Map<String, String> = emptyMap(),
    onOutcome: suspend (MediaItem, SelectionTransferStatus) -> Unit = { _, _ -> },
): SelectionTransferReport {
    val selected = withContext(Dispatchers.Default) { routes.distinctBy { it.item.volumeName to it.item.key } }
    val mounted = withContext(Dispatchers.IO) {
        try { MediaStore.getExternalVolumeNames(context) } catch (_: SecurityException) { emptySet() }
    }
    val outcomes = ArrayList<SelectionTransferOutcome>(selected.size)
    var progress = SelectionTransferProgress(selected.size)
    var stopped = false
    val currentVersions = withContext(Dispatchers.IO) { mediaVolumeVersions(context, expectedVolumeVersions.keys) }
    fun changedVolume(volume: String): Boolean =
        expectedVolumeVersions[volume]?.let { it != currentVersions[volume] } == true
    suspend fun record(item: MediaItem, status: SelectionTransferStatus) {
        outcomes += SelectionTransferOutcome(item.key, status)
        progress = progress.record(status)
        onProgress(progress)
        onOutcome(item, status)
    }
    fun liveConflict(candidate: TransferCandidate): Boolean =
        skipVisibleNameConflicts && folderNameExists(context, candidate.target.volume, candidate.path, candidate.item.name)

    onProgress(progress)
    val chunkSize = if (mode == SelectionTransferMode.Move) FOLDER_WRITE_CHUNK else 1
    val buffer = if (mode == SelectionTransferMode.Copy) ByteArray(64 * 1024) else null
    for (chunk in selected.asSequence().chunked(chunkSize)) {
        if (stopRequested()) { stopped = true; break }
        val candidates = ArrayList<TransferCandidate>(chunk.size)
        for ((item, destination) in chunk) {
            if (stopRequested()) { stopped = true; break }
            val uri = item.canonicalSource()
            val path = selectionFolderPath(destination.path)
            val blocked = selectionTransferBlock(item.volumeName, item.relativePath, destination, mode)
            when {
                uri == null || path == null -> record(item, SelectionTransferStatus.Unsupported)
                blocked != null -> record(item, blocked)
                changedVolume(item.volumeName) || changedVolume(destination.volume) ->
                    record(item, SelectionTransferStatus.SourceChanged)
                destination.volume !in mounted -> record(item, SelectionTransferStatus.WriteFailed)
                else -> candidates += TransferCandidate(item, uri, destination, path)
            }
        }
        if (stopped) break
        if (candidates.isEmpty()) continue
        if (mode == SelectionTransferMode.Move) {
            val eligible = ArrayList<TransferCandidate>(candidates.size)
            for (candidate in candidates) {
                if (stopRequested()) { stopped = true; break }
                val status = withContext(Dispatchers.IO) {
                    verifyMoveSource(context, candidate.item, candidate.uri)
                        ?: if (liveConflict(candidate)) SelectionTransferStatus.WriteFailed else null
                }
                if (status == null) eligible += candidate else record(candidate.item, status)
            }
            if (stopped) break
            if (eligible.isEmpty()) continue
            val request = withContext(Dispatchers.IO) {
                try {
                    MediaStore.createWriteRequest(context.contentResolver, eligible.map { it.uri })
                } catch (_: SecurityException) { null }
                catch (_: IllegalArgumentException) { null }
                catch (_: IllegalStateException) { null }
            }
            if (request == null) {
                eligible.forEach { record(it.item, SelectionTransferStatus.PermissionDenied) }
                continue
            }
            if (stopRequested()) { stopped = true; break }
            if (!approveMove(request)) {
                eligible.forEach { record(it.item, SelectionTransferStatus.PermissionDenied) }
                stopped = true
                break
            }
            for (candidate in eligible) {
                if (stopRequested()) { stopped = true; break }
                record(candidate.item, withContext(Dispatchers.IO) {
                    if (liveConflict(candidate)) SelectionTransferStatus.WriteFailed
                    else moveFolderSource(context, candidate.item, candidate.uri, candidate.path)
                })
            }
            if (stopped) break
        } else {
            val candidate = candidates.single()
            val conflict = withContext(Dispatchers.IO) { liveConflict(candidate) }
            record(candidate.item, if (conflict) SelectionTransferStatus.WriteFailed else copyFolderSource(
                context, candidate.item, candidate.uri, candidate.target.volume, candidate.path, checkNotNull(buffer),
            ))
        }
    }
    return SelectionTransferReport(progress, outcomes.toList(), stopped)
}

/** The provider itself chooses an unused filename even if an inaccessible/racing row isn't visible. */
private fun folderNameExists(context: Context, volume: String, path: String, name: String): Boolean =
    try {
        context.contentResolver.query(
            MediaStore.Files.getContentUri(volume), arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? COLLATE NOCASE AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? COLLATE NOCASE",
            arrayOf(path, name), null,
        )?.use { it.moveToFirst() } ?: true
    } catch (error: RuntimeException) {
        if (error is CancellationException) throw error
        true // Fail closed on an OEM that cannot reliably perform the collision check.
    }

private fun verifyMoveSource(context: Context, item: MediaItem, uri: Uri): SelectionTransferStatus? =
    try {
        if (readFolderSource(context, item, uri) == null) SelectionTransferStatus.SourceChanged else null
    } catch (_: SecurityException) {
        SelectionTransferStatus.ReadFailed
    } catch (_: IllegalArgumentException) {
        SelectionTransferStatus.ReadFailed
    } catch (_: IOException) {
        SelectionTransferStatus.ReadFailed
    } catch (_: IllegalStateException) {
        SelectionTransferStatus.ReadFailed
    }

private fun moveFolderSource(context: Context, item: MediaItem, uri: Uri, path: String): SelectionTransferStatus {
    val sourceIssue = verifyMoveSource(context, item, uri)
    if (sourceIssue != null) return sourceIssue
    val change = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, path) }
    return try {
        if (context.contentResolver.update(uri, change, null, null) == 1) SelectionTransferStatus.Moved
        else SelectionTransferStatus.WriteFailed
    } catch (_: SecurityException) {
        SelectionTransferStatus.PermissionDenied
    } catch (_: IllegalArgumentException) {
        SelectionTransferStatus.WriteFailed
    } catch (_: IllegalStateException) {
        SelectionTransferStatus.WriteFailed
    }
}

private suspend fun copyFolderSource(
    context: Context,
    item: MediaItem,
    sourceUri: Uri,
    volume: String,
    path: String,
    buffer: ByteArray,
): SelectionTransferStatus = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    var pending: Uri? = null
    var published = false
    var failure = SelectionTransferStatus.ReadFailed
    try {
        val source = readFolderSource(context, item, sourceUri)
            ?: return@withContext SelectionTransferStatus.SourceChanged
        val input = resolver.openInputStream(source.uri) ?: return@withContext SelectionTransferStatus.ReadFailed
        input.use {
            failure = SelectionTransferStatus.WriteFailed
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
                put(MediaStore.MediaColumns.MIME_TYPE, source.mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, path)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (item.dateTakenMs > 0) put(MediaStore.MediaColumns.DATE_TAKEN, item.dateTakenMs)
            }
            val destination = resolver.insert(collectionUri(volume, item.isVideo), values)
                ?: return@withContext SelectionTransferStatus.WriteFailed
            pending = destination
            val first = MessageDigest.getInstance("SHA-256")
            var written = 0L
            resolver.openOutputStream(destination, "w")?.use { output ->
                while (true) {
                    ensureActive()
                    failure = SelectionTransferStatus.ReadFailed
                    val count = input.read(buffer)
                    if (count < 0) break
                    failure = SelectionTransferStatus.WriteFailed
                    if (count == 0) continue
                    output.write(buffer, 0, count)
                    first.update(buffer, 0, count)
                    written += count
                }
                failure = SelectionTransferStatus.WriteFailed
            } ?: return@withContext SelectionTransferStatus.WriteFailed
            if (written <= 0L || (source.bytes >= 0L && written != source.bytes)) {
                return@withContext SelectionTransferStatus.VerificationFailed
            }
            failure = SelectionTransferStatus.VerificationFailed
            val second = MessageDigest.getInstance("SHA-256")
            var verified = 0L
            resolver.openInputStream(destination)?.use { review ->
                while (true) {
                    ensureActive()
                    val count = review.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    verified += count
                    if (verified > written) return@withContext SelectionTransferStatus.VerificationFailed
                    second.update(buffer, 0, count)
                }
            } ?: return@withContext SelectionTransferStatus.VerificationFailed
            if (verified != written || !first.digest().contentEquals(second.digest())) {
                return@withContext SelectionTransferStatus.VerificationFailed
            }
            ensureActive()
            if (readFolderSource(context, item, sourceUri) == null) {
                return@withContext SelectionTransferStatus.SourceChanged
            }
            failure = SelectionTransferStatus.WriteFailed
            val complete = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            published = resolver.update(destination, complete, null, null) == 1
            if (published) SelectionTransferStatus.Copied else SelectionTransferStatus.WriteFailed
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SecurityException) {
        failure
    } catch (_: IOException) {
        failure
    } catch (_: IllegalArgumentException) {
        failure
    } catch (_: IllegalStateException) {
        failure
    } finally {
        if (!published) pending?.let { runCatching { resolver.delete(it, null, null) } }
    }
}
