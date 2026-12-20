package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_INCOMING_MEDIA = 250

internal data class IncomingMedia(
    val isShare: Boolean,
    val uris: List<Uri>,
    val declaredType: String?,
)

internal fun incomingMedia(intent: Intent): IncomingMedia? {
    val action = intent.action
    if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND &&
        action != Intent.ACTION_SEND_MULTIPLE) return null
    val streams = when (action) {
        Intent.ACTION_VIEW -> listOfNotNull(intent.data)
        Intent.ACTION_SEND -> listOfNotNull(
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java),
        )
        else -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
    }
    val clips = intent.clipData
    val uris = (streams.asSequence() + (0 until (clips?.itemCount ?: 0)).asSequence()
        .mapNotNull { clips?.getItemAt(it)?.uri })
        .filter { it.scheme == "content" && !it.authority.isNullOrBlank() }
        .distinct()
        .take(MAX_INCOMING_MEDIA + 1)
        .toList()
    return IncomingMedia(action != Intent.ACTION_VIEW, uris, intent.type)
}

internal suspend fun IncomingMedia.resolve(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
    if (uris.size > MAX_INCOMING_MEDIA) return@withContext emptyList()
    val resolver = context.contentResolver
    uris.mapIndexedNotNull { index, uri ->
        if (context.checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return@mapIndexedNotNull null
        runCatching {
            var name = ""
            var bytes = 0L
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val title = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val size = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (title >= 0) name = cursor.getString(title).orEmpty().take(200)
                            if (size >= 0 && !cursor.isNull(size)) bytes = cursor.getLong(size).coerceAtLeast(0L)
                        }
                    }
            }
            val detectedType = runCatching { resolver.getType(uri) }.getOrNull()?.substringBefore(';')
            val byExt = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT),
            )
            val rawMime = rawImageExtension(name, detectedType)?.let(rawImageMimeByExtension::get)
            val mime = listOfNotNull(rawMime, detectedType, byExt, declaredType)
                .firstOrNull { it.startsWith("image/") || it.startsWith("video/") }
                ?: return@runCatching null
            MediaItem(
                id = -(index + 1).toLong(), uri = uri, name = name.ifBlank { "Media ${index + 1}" },
                dateAddedSec = 0L, dateTakenMs = 0L, sizeBytes = bytes, width = 0, height = 0,
                durationMs = 0L, bucketId = 0L, bucketName = "", mimeType = mime,
                isVideo = mime.startsWith("video/"),
            )
        }.getOrNull()
    }
}

internal suspend fun saveIncomingCopies(context: Context, items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
    var saved = 0
    val resolver = context.contentResolver
    for (item in items) {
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
                resolver.openOutputStream(target)?.use { output -> input.copyTo(output) }
            } ?: 0L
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
