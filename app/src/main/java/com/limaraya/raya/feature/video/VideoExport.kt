package com.limaraya.raya.feature.video

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal data class VideoTrim(val startMs: Long, val endMs: Long) {
    val durationMs get() = endMs - startMs
}

internal fun boundedVideoTrim(durationMs: Long, startMs: Long, endMs: Long, startMoved: Boolean): VideoTrim? {
    if (durationMs <= 0) return null
    val minimum = minOf(durationMs, 250L)
    return if (startMoved) {
        val end = endMs.coerceIn(minimum, durationMs)
        VideoTrim(startMs.coerceIn(0, end - minimum), end)
    } else {
        val start = startMs.coerceIn(0, durationMs - minimum)
        VideoTrim(start, endMs.coerceIn(start + minimum, durationMs))
    }
}

/** Validate the staged container, not an encoder callback that can omit unknown MIME fields. */
internal fun validVideoEditTracks(mimeTypes: List<String>, removeAudio: Boolean): Boolean =
    mimeTypes.any { it.startsWith("video/") } && (!removeAudio || mimeTypes.none { it.startsWith("audio/") })

private suspend fun verifyVideoEditTracks(staged: File, removeAudio: Boolean): Boolean = withContext(Dispatchers.IO) {
    ensureActive()
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(staged.absolutePath)
        val tracks = (0 until extractor.trackCount).map { index ->
            extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
        }
        ensureActive()
        validVideoEditTracks(tracks, removeAudio)
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: IOException) {
        false
    } catch (_: RuntimeException) {
        false
    } finally {
        runCatching { extractor.release() }
    }
}

internal sealed interface VideoEditResult {
    data class Saved(val uri: Uri) : VideoEditResult
    data object Unavailable : VideoEditResult
    data object InvalidRange : VideoEditResult
    data object Unsupported : VideoEditResult
    data object SaveFailed : VideoEditResult
}

@OptIn(UnstableApi::class)
internal suspend fun saveVideoEdit(
    context: Context,
    source: Uri,
    inputDurationMs: Long,
    trim: VideoTrim,
    removeAudio: Boolean,
): VideoEditResult {
    if (source.scheme != "content") return VideoEditResult.Unavailable
    if (boundedVideoTrim(inputDurationMs, trim.startMs, trim.endMs, true) != trim) return VideoEditResult.InvalidRange
    val staged = File(context.cacheDir, "raya-video-${UUID.randomUUID()}.mp4")
    return try {
        transformVideo(context, source, inputDurationMs, trim, removeAudio, staged)
            ?: if (verifyVideoEditTracks(staged, removeAudio)) publishVideo(context, staged)
            else VideoEditResult.Unsupported
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { staged.delete() }
    }
}

@OptIn(UnstableApi::class)
private suspend fun transformVideo(
    context: Context,
    source: Uri,
    inputDurationMs: Long,
    trim: VideoTrim,
    removeAudio: Boolean,
    destination: File,
): VideoEditResult? = withContext(Dispatchers.Main.immediate) {
    val media = MediaItem.Builder().setUri(source)
    if (trim.startMs != 0L || trim.endMs != inputDurationMs) {
        val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(trim.startMs)
        if (trim.endMs < inputDurationMs) clipping.setEndPositionMs(trim.endMs)
        media.setClippingConfiguration(clipping.build())
    }
    val edited = EditedMediaItem.Builder(media.build()).setRemoveAudio(removeAudio).build()
    var transformer: Transformer? = null
    var completed = false
    try {
        suspendCancellableCoroutine<VideoEditResult?> { outcome ->
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    completed = true
                    if (outcome.isActive) outcome.resume(null)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, error: ExportException) {
                    completed = true
                    val issue = when (error.errorCode) {
                        ExportException.ERROR_CODE_IO_NO_PERMISSION,
                        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND -> VideoEditResult.Unavailable
                        ExportException.ERROR_CODE_IO_UNSPECIFIED,
                        ExportException.ERROR_CODE_MUXING_FAILED -> VideoEditResult.SaveFailed
                        else -> VideoEditResult.Unsupported
                    }
                    if (outcome.isActive) outcome.resume(issue)
                }
            }
            if (outcome.isActive) {
                val active = Transformer.Builder(context).addListener(listener).build()
                transformer = active
                active.start(edited, destination.absolutePath)
            }
        }
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: SecurityException) {
        VideoEditResult.Unavailable
    } catch (_: IllegalArgumentException) {
        VideoEditResult.Unsupported
    } catch (_: IllegalStateException) {
        VideoEditResult.Unsupported
    } catch (_: IOException) {
        VideoEditResult.SaveFailed
    } finally {
        // Use Transformer's application Looper even during cancellation.
        if (!completed) runCatching { transformer?.cancel() }
    }
}

internal suspend fun publishVideo(context: Context, staged: File, namePrefix: String = "raya-video",
    authorize: suspend () -> Boolean = { true }): VideoEditResult =
    withContext(Dispatchers.IO) {
        if (staged.length() <= 0 || !authorize()) return@withContext VideoEditResult.SaveFailed
        val resolver = context.contentResolver
        var pending: Uri? = null
        var published = false
        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "${namePrefix}-${UUID.randomUUID().toString().take(8)}.mp4")
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Raya")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val target = resolver.insert(
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values,
            ) ?: return@withContext VideoEditResult.SaveFailed
            pending = target
            val written = resolver.openOutputStream(target, "w")?.use { output ->
                staged.inputStream().buffered().use { input ->
                    val bytes = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        ensureActive()
                        val count = input.read(bytes)
                        if (count < 0) break
                        output.write(bytes, 0, count)
                        written += count
                    }
                    written
                }
            }
            ensureActive()
            if (written != staged.length() || !authorize()) return@withContext VideoEditResult.SaveFailed
            ensureActive()
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            published = resolver.update(target, values, null, null) == 1
            if (published) VideoEditResult.Saved(target) else VideoEditResult.SaveFailed
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: IllegalStateException) {
            VideoEditResult.SaveFailed
        } catch (_: IOException) {
            VideoEditResult.SaveFailed
        } catch (_: SecurityException) {
            VideoEditResult.SaveFailed
        } catch (_: IllegalArgumentException) {
            VideoEditResult.SaveFailed
        } finally {
            if (!published) pending?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }
