package com.limaraya.raya.data

import android.Manifest
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import java.io.File
import java.nio.file.Files
import java.nio.file.DirectoryNotEmptyException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AlbumRemovalTarget(val folder: SelectionFolder, val items: List<MediaItem>, val bucketId: Long? = null) {
    val identity get() = AlbumFolderIdentity(folder.volume, folder.path)
}

internal fun physicalAlbumRemovalTarget(album: Album): AlbumRemovalTarget? {
    val identity = exactAlbumFolder(album.items.map { AlbumFolderIdentity(it.volumeName, it.relativePath) }) ?: return null
    if (album.items.any { it.trashed || canonicalAlbumMediaUri(it) == null }) return null
    return AlbumRemovalTarget(SelectionFolder(identity.volume, identity.path, album.name), album.items.toList(), album.bucketId)
}

internal fun albumFullMediaAccess(context: Context): Boolean {
    fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    return if (Build.VERSION.SDK_INT >= 33) granted(Manifest.permission.READ_MEDIA_IMAGES) && granted(Manifest.permission.READ_MEDIA_VIDEO)
    else granted(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun canonicalAlbumMediaUri(item: MediaItem): Uri? {
    if (item.id <= 0 || item.uri.authority != MediaStore.AUTHORITY || item.uri.scheme != ContentResolver.SCHEME_CONTENT ||
        item.uri.lastPathSegment != item.id.toString() || item.volumeName in setOf("external", "internal")) return null
    val segments = item.uri.pathSegments
    if (segments.firstOrNull() !in setOf("external", item.volumeName)) return null
    val collection = when (segments.drop(1).dropLast(1)) {
        listOf("images", "media") -> MediaStore.Images.Media.getContentUri(item.volumeName)
        listOf("video", "media") -> MediaStore.Video.Media.getContentUri(item.volumeName)
        listOf("file") -> MediaStore.Files.getContentUri(item.volumeName)
        else -> return null
    }
    return ContentUris.withAppendedId(collection, item.id)
}

private fun MediaItem.albumStamp() = AlbumMediaStamp(id, dateAddedSec, dateModifiedSec, generationModified, sizeBytes, name)

private data class FolderMediaRow(val stamp: AlbumMediaStamp, val trashed: Boolean, val pending: Boolean)

/** Null means unknown, not "empty". Queries exact volume/path, including Trash and pending media. */
private suspend fun readAlbumRows(context: Context, identity: AlbumFolderIdentity): List<FolderMediaRow>? =
    withContext(Dispatchers.IO) {
        if (!albumFullMediaAccess(context)) return@withContext null
        try {
            val path = selectionFolderPath(identity.path) ?: return@withContext null
            if (identity.volume !in MediaStore.getExternalVolumeNames(context)) return@withContext null
            val columns = arrayOf(
                "_id", MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.GENERATION_MODIFIED, MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.IS_TRASHED, MediaStore.MediaColumns.IS_PENDING,
            )
            val args = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION,
                    "relative_path=? AND (media_type IN (1,3) OR mime_type LIKE 'image/%' OR mime_type LIKE 'video/%')")
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(path))
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            }
            context.contentResolver.query(MediaStore.Files.getContentUri(identity.volume), columns, args, null)
                ?.use { cursor ->
                    val result = ArrayList<FolderMediaRow>()
                    while (cursor.moveToNext()) {
                        if (columns.indices.any { cursor.isNull(it) } ||
                            selectionFolderPath(cursor.getString(6)) != path || cursor.getString(7) != identity.volume) return@use null
                        result += FolderMediaRow(AlbumMediaStamp(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2),
                            cursor.getLong(3), cursor.getLong(4), cursor.getString(5)), cursor.getInt(8) != 0, cursor.getInt(9) != 0)
                    }
                    result
                }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { null }
    }

internal suspend fun albumRemovalCurrent(context: Context, target: AlbumRemovalTarget): Boolean {
    val rows = readAlbumRows(context, target.identity) ?: return false
    return rows.none { it.pending } && albumRowsUnchanged(target.items.map { it.albumStamp() },
        rows.filterNot { it.trashed }.map { it.stamp })
}

internal data class AlbumTrashResult(val verified: Int, val total: Int, val stopped: Boolean)

/** Always request recoverable Android Trash; never honor a permanent-delete preference for a whole album. */
internal suspend fun trashVerifiedAlbum(
    context: Context, target: AlbumRemovalTarget, approve: suspend (PendingIntent) -> Boolean,
    stopRequested: () -> Boolean, onProgress: (Int) -> Unit,
): AlbumTrashResult {
    var verified = 0
    val pendingItems = target.items.toMutableList()
    if (!albumRemovalCurrent(context, target)) return AlbumTrashResult(0, target.items.size, true)
    while (pendingItems.isNotEmpty()) {
        if (stopRequested() || !albumRemovalCurrent(context, target.copy(items = pendingItems.toList())))
            return AlbumTrashResult(verified, target.items.size, true)
        val chunk = pendingItems.take(FOLDER_WRITE_CHUNK)
        val request = withContext(Dispatchers.IO) {
            try {
                val uris = chunk.map { canonicalAlbumMediaUri(it) ?: return@withContext null }
                MediaStore.createTrashRequest(context.contentResolver, uris, true)
            } catch (_: Exception) { null }
        } ?: return AlbumTrashResult(verified, target.items.size, true)
        val accepted = approve(request)
        val rows = readAlbumRows(context, target.identity)
            ?: return AlbumTrashResult(verified, target.items.size, true)
        val actual = rows.filter { it.trashed && !it.pending }.associateBy { it.stamp.id }
        val confirmed = chunk.count { item -> actual[item.id]?.stamp?.let { it.added == item.dateAddedSec && it.bytes == item.sizeBytes } == true }
        verified += confirmed
        onProgress(verified)
        if (!accepted || confirmed != chunk.size) return AlbumTrashResult(verified, target.items.size, true)
        pendingItems.subList(0, chunk.size).clear()
    }
    return AlbumTrashResult(verified, target.items.size, stopRequested())
}

/** A transfer is "complete" only if each original MediaStore identity is now at the intended destination. */
internal suspend fun albumMoveVerified(context: Context, target: AlbumRemovalTarget, destination: SelectionFolder): Boolean {
    val source = readAlbumRows(context, target.identity) ?: return false
    if (source.any { !it.trashed || it.pending }) return false
    val expected = target.items.associateBy { it.id }
    val rows = readAlbumRows(context, AlbumFolderIdentity(destination.volume, destination.path)) ?: return false
    val actual = rows.filter { !it.trashed && !it.pending && it.stamp.id in expected }.associateBy { it.stamp.id }
    return expected.keys == actual.keys && expected.all { (id, item) ->
        actual[id]?.stamp?.let { it.added == item.dateAddedSec && it.bytes == item.sizeBytes } == true
    }
}

internal enum class EmptyAlbumRemoval { Deleted, WrongFolder, NotEmpty, TrashHeld, AccessLimited, CannotVerify, Denied }

/**
 * SAF is used to verify the exact local directory, explicit access, delete
 * capability and the complete child listing. SAF deleteDocument may recurse
 * and cannot atomically assert emptiness. Use a directory-only unlink, which will fail
 * if a file or subfolder appears; never ask the provider to delete a tree.
 */
internal suspend fun removeVerifiedEmptyAlbum(context: Context, target: AlbumRemovalTarget, tree: Uri): EmptyAlbumRemoval =
    withContext(Dispatchers.IO) {
        if (!albumFullMediaAccess(context)) return@withContext EmptyAlbumRemoval.AccessLimited
        val identity = target.identity
        if (!removableAlbumFolder(identity) || tree.scheme != ContentResolver.SCHEME_CONTENT ||
            tree.authority != DEVICE_ALBUM_AUTHORITY || !DocumentsContract.isTreeUri(tree)) return@withContext EmptyAlbumRemoval.WrongFolder
        try {
            val id = DocumentsContract.getTreeDocumentId(tree)
            if (!albumTreeMatches(identity, id)) return@withContext EmptyAlbumRemoval.WrongFolder
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            if (context.checkUriPermission(tree, Process.myPid(), Process.myUid(), flags) != PackageManager.PERMISSION_GRANTED)
                return@withContext EmptyAlbumRemoval.Denied
            val resolver = context.contentResolver
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            val canDelete = resolver.query(uri, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE,
                Document.COLUMN_FLAGS, Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
                cursor.moveToFirst() && cursor.getString(0) == id &&
                    cursor.getString(1) == Document.MIME_TYPE_DIR &&
                    cursor.getInt(2) and Document.FLAG_SUPPORTS_DELETE != 0 &&
                    cursor.getString(3) == identity.path.trimEnd('/').substringAfterLast('/')
            } ?: return@withContext EmptyAlbumRemoval.CannotVerify
            if (!canDelete) return@withContext EmptyAlbumRemoval.Denied
            val rows = readAlbumRows(context, identity) ?: return@withContext EmptyAlbumRemoval.CannotVerify
            if (rows.any { it.trashed }) return@withContext EmptyAlbumRemoval.TrashHeld
            if (rows.isNotEmpty()) return@withContext EmptyAlbumRemoval.NotEmpty
            val childCount = resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, id),
                arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { cursor ->
                if (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING, false) ||
                    !cursor.extras.getString(DocumentsContract.EXTRA_ERROR).isNullOrBlank()) null
                else cursor.count
            } ?: return@withContext EmptyAlbumRemoval.CannotVerify
            if (childCount != 0) return@withContext EmptyAlbumRemoval.NotEmpty
            val storage = context.getSystemService(StorageManager::class.java) ?: return@withContext EmptyAlbumRemoval.CannotVerify
            val volume = storage.storageVolumes.singleOrNull { it.mediaStoreVolumeName == identity.volume }
                ?: return@withContext EmptyAlbumRemoval.CannotVerify
            val root = volume.directory?.canonicalFile ?: return@withContext EmptyAlbumRemoval.CannotVerify
            var folder = root
            for (part in identity.path.trimEnd('/').split('/')) {
                folder = File(folder, part)
                if (Files.isSymbolicLink(folder.toPath())) return@withContext EmptyAlbumRemoval.CannotVerify
            }
            if (folder.canonicalFile != folder || !folder.isDirectory ||
                storage.getStorageVolume(folder)?.mediaStoreVolumeName != identity.volume) return@withContext EmptyAlbumRemoval.CannotVerify
            val children = folder.list() ?: return@withContext EmptyAlbumRemoval.CannotVerify
            if (children.isNotEmpty()) return@withContext EmptyAlbumRemoval.NotEmpty
            if (!albumFullMediaAccess(context)) return@withContext EmptyAlbumRemoval.AccessLimited
            // Atomic empty-only operation. If scoped storage denies direct directory
            // removal, keep it. Never use DocumentsContract.deleteDocument here.
            if (!deleteOnlyEmptyAlbumDirectory(root, identity.path)) return@withContext EmptyAlbumRemoval.Denied
            if (folder.exists()) return@withContext EmptyAlbumRemoval.CannotVerify
            EmptyAlbumRemoval.Deleted
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: DirectoryNotEmptyException) { EmptyAlbumRemoval.NotEmpty }
        catch (_: Exception) { EmptyAlbumRemoval.Denied }
    }
