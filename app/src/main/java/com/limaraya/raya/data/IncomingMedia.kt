package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

internal data class IncomingMedia(
    val isShare: Boolean,
    val uris: List<Uri>,
    val declaredType: String?,
)

internal fun incomingMedia(intent: Intent): IncomingMedia? {
    val action = intent.action
    if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND &&
        action != Intent.ACTION_SEND_MULTIPLE) return null
    val direct = action == Intent.ACTION_VIEW
    val streams = if (direct) emptyList() else runCatching {
        if (action == Intent.ACTION_SEND) listOfNotNull(
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java),
        ) else IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
    }.getOrDefault(emptyList())
    val clips = intent.clipData
    val uris = incomingTargets(
        directView = direct,
        data = intent.data,
        streams = streams.asSequence(),
        clips = (0 until (clips?.itemCount ?: 0)).asSequence().mapNotNull { clips?.getItemAt(it)?.uri },
        local = { it.scheme == "content" && !it.authority.isNullOrBlank() },
    )
    return IncomingMedia(!direct, uris, intent.type)
}

/** Require an explicit read grant; general gallery access must not widen external requests. */
internal fun hasIncomingReadGrant(context: Context, uri: Uri): Boolean =
    uri.scheme == "content" && !uri.authority.isNullOrBlank() && runCatching {
        context.checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(),
            Intent.FLAG_GRANT_READ_URI_PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

private data class IncomingFileInfo(val name: String = "", val bytes: Long = 0L)

/** Query only two display fields on IO; a superseding intent cancels supported providers. */
private suspend fun incomingFileInfo(context: Context, uri: Uri): IncomingFileInfo =
    suspendCancellableCoroutine { outcome ->
        val signal = CancellationSignal()
        outcome.invokeOnCancellation { signal.cancel() }
        try {
            val info = context.contentResolver.query(uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null, signal)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use IncomingFileInfo()
                    val title = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val size = cursor.getColumnIndex(OpenableColumns.SIZE)
                    IncomingFileInfo(
                        if (title >= 0) cursor.getString(title).orEmpty().filterNot(Char::isISOControl).take(200) else "",
                        if (size >= 0 && !cursor.isNull(size)) cursor.getLong(size).coerceAtLeast(0L) else 0L,
                    )
                } ?: IncomingFileInfo()
            if (outcome.isActive) outcome.resume(info)
        } catch (_: OperationCanceledException) {
            if (outcome.isActive) outcome.resume(IncomingFileInfo())
        } catch (cancelled: CancellationException) {
            outcome.cancel(cancelled)
        } catch (_: Exception) {
            if (outcome.isActive) outcome.resume(IncomingFileInfo())
        }
    }

internal suspend fun IncomingMedia.resolve(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
    if (uris.size > MAX_INCOMING_MEDIA) return@withContext emptyList()
    val resolver = context.contentResolver
    uris.mapIndexedNotNull { index, uri ->
        ensureActive()
        if (!hasIncomingReadGrant(context, uri)) return@mapIndexedNotNull null
        val info = incomingFileInfo(context, uri)
        ensureActive()
        val name = info.name.ifBlank { uri.lastPathSegment.orEmpty().substringAfterLast('/').filterNot(Char::isISOControl).take(200) }
        val detectedType = runCatching { resolver.getType(uri) }.getOrNull()
        val byExt = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
            name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT),
        )
        val mime = incomingMediaMime(name, detectedType, byExt, declaredType) ?: return@mapIndexedNotNull null
        ensureActive()
        MediaItem(
            id = -(index + 1).toLong(), uri = uri, name = name.ifBlank { "Media ${index + 1}" },
            dateAddedSec = 0L, dateTakenMs = 0L, sizeBytes = info.bytes, width = 0, height = 0,
            durationMs = 0L, bucketId = 0L, bucketName = "", mimeType = mime,
            isVideo = mime.startsWith("video/"),
        )
    }
}

internal suspend fun saveIncomingCopies(context: Context, items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
    var saved = 0
    val resolver = context.contentResolver
    for (item in items) {
        ensureActive()
        if (!hasIncomingReadGrant(context, item.uri)) continue
        // Only place explicitly reviewed copies in the shared gallery, never overwrite sources.
        if ('*' in item.mimeType) continue
        val collection = if (item.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val folder = if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val name = item.name.map { if (it == '/' || it.code == 92 || it.isISOControl()) '_' else it }.joinToString("").trim().trimStart('.')
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name.ifBlank { "Raya media" })
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/Raya/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        var destination: Uri? = null
        var committed = false
        try {
            val target = resolver.insert(collection, values) ?: continue
            destination = target
            val written = resolver.openInputStream(item.uri)?.use { input ->
                resolver.openOutputStream(target)?.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        if (!incomingCopyFits(item.sizeBytes, total, count)) throw java.io.IOException("Source size changed during copy")
                        output.write(buffer, 0, count)
                        total += count
                    }
                    total
                }
            } ?: 0L
            ensureActive()
            if (written > 0 && (item.sizeBytes == 0L || written == item.sizeBytes)) {
                val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                committed = resolver.update(target, ready, null, null) == 1
                if (committed) saved++
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep the source untouched and remove only the pending incomplete copy below.
        } finally {
            if (!committed) destination?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }
    saved
}
