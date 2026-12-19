package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val captureMutex = Mutex()

/** Saves a new local JPEG of the frame closest to positionMs, leaving the source intact. */
internal suspend fun captureVideoFrame(context: Context, item: MediaItem, positionMs: Long): Uri? {
    if (!item.isVideo || item.uri.scheme !in setOf("content", "file")) return null
    val app = context.applicationContext
    return captureMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeVideoFrame(app, item, positionMs) ?: return@withContext null
                try {
                    coroutineContext.ensureActive()
                    saveVideoFrame(app, bitmap)
                } finally {
                    bitmap.recycle()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Unsupported codec, revoked media access or failed storage.
                null
            }
        }
    }
}

private fun decodeVideoFrame(context: Context, item: MediaItem, positionMs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, item.uri)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: return null
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: return null
        val edge = videoFrameMaxEdge(width, height) ?: return null
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.takeIf { it > 0L } ?: item.durationMs
        // Android applies the container rotation and display aspect to the
        // returned bitmap. Equal limits fit either orientation; don't rotate again.
        val params = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        return retriever.getScaledFrameAtTime(
            videoFrameTimeUs(positionMs, duration),
            MediaMetadataRetriever.OPTION_CLOSEST,
            edge,
            edge,
            params,
        )
    } finally {
        runCatching { retriever.release() }
    }
}

private suspend fun saveVideoFrame(context: Context, bitmap: Bitmap): Uri? {
    val resolver = context.contentResolver
    val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(Date())
    val pending = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "Raya-Frame-$timestamp.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Raya")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val target = resolver.insert(collection, pending) ?: return null
    var published = false
    try {
        val output = resolver.openOutputStream(target, "w") ?: return null
        output.use { if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)) return null }
        coroutineContext.ensureActive()
        val finished = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        published = resolver.update(target, finished, null, null) > 0
        return target.takeIf { published }
    } finally {
        // Cancel or failure can only remove this new, still-pending row.
        if (!published) runCatching { resolver.delete(target, null, null) }
    }
}
