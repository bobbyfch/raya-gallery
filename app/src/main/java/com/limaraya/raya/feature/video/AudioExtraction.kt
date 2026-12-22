package com.limaraya.raya.feature.video

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.limaraya.raya.data.PhotoCompression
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

internal data class AudioExtractionSource(
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val audioTracks: Int,
)

internal sealed interface AudioInspection {
    data class Ready(val source: AudioExtractionSource) : AudioInspection
    data object NoAudio : AudioInspection
    data object Unavailable : AudioInspection
    data object Unsupported : AudioInspection
}

internal sealed interface AudioExtractionResult {
    data class Saved(val uri: Uri, val bytes: Long) : AudioExtractionResult
    data object NoAudio : AudioExtractionResult
    data object Unavailable : AudioExtractionResult
    data object Unsupported : AudioExtractionResult
    data object SaveFailed : AudioExtractionResult
}

private fun MediaExtractor.trackMimes(): List<String> =
    (0 until trackCount).map { index -> getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty() }

internal suspend fun inspectAudioExtraction(context: Context, uri: Uri): AudioInspection =
    withContext(Dispatchers.IO) {
        if (uri.scheme != "content") return@withContext AudioInspection.Unavailable
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val mimes = extractor.trackMimes()
            when (audioInputKind(mimes)) {
                AudioInputKind.Unsupported -> AudioInspection.Unsupported
                AudioInputKind.VideoWithoutAudio -> AudioInspection.NoAudio
                AudioInputKind.VideoWithAudio -> {
                    val audio = mimes.indices.filter { mimes[it].startsWith("audio/") }
                    val durationMs = audio.maxOfOrNull { index ->
                        val format = extractor.getTrackFormat(index)
                        if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) / 1000L else 0L
                    } ?: 0L
                    val metadata = PhotoCompression.describe(context, uri)
                    ensureActive()
                    AudioInspection.Ready(AudioExtractionSource(uri,
                        metadata.displayName.takeUnless { it == "Photo" } ?: "Video", durationMs, audio.size))
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: SecurityException) {
            AudioInspection.Unavailable
        } catch (_: IOException) {
            AudioInspection.Unavailable
        } catch (_: RuntimeException) {
            AudioInspection.Unsupported
        } finally {
            runCatching { extractor.release() }
        }
    }

@OptIn(UnstableApi::class)
internal suspend fun extractAudioCopy(context: Context, source: AudioExtractionSource): AudioExtractionResult {
    // Recheck permissions and the actual source immediately before processing.
    when (inspectAudioExtraction(context, source.uri)) {
        AudioInspection.NoAudio -> return AudioExtractionResult.NoAudio
        AudioInspection.Unavailable -> return AudioExtractionResult.Unavailable
        AudioInspection.Unsupported -> return AudioExtractionResult.Unsupported
        is AudioInspection.Ready -> Unit
    }
    val staged = File(context.cacheDir, "raya-audio-${UUID.randomUUID()}.m4a")
    return try {
        transformAudio(context, source.uri, staged)?.let { return it }
        val valid = withContext(Dispatchers.IO) {
            ensureActive()
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(staged.absolutePath)
                val mimes = extractor.trackMimes()
                if (mimes != listOf(EXTRACTED_AUDIO_CODEC)) false else {
                    extractor.selectTrack(0)
                    isValidExtractedAudio(mimes, extractor.sampleSize)
                }
            } catch (_: IOException) {
                false
            } catch (_: RuntimeException) {
                false
            } finally {
                runCatching { extractor.release() }
            }
        }
        if (!valid) AudioExtractionResult.Unsupported else publishAudio(context, staged, source.name)
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { staged.delete() }
    }
}

/** Existing Media3 handles compatible AAC sample copy or required transcode.
 * Never request video decoding/encoding, MP3, or an extension-only conversion. */
@OptIn(UnstableApi::class)
private suspend fun transformAudio(context: Context, source: Uri, destination: File): AudioExtractionResult? =
    withContext(Dispatchers.Main.immediate) {
        var transformer: Transformer? = null
        var completed = false
        try {
            val edited = EditedMediaItem.Builder(MediaItem.fromUri(source)).setRemoveVideo(true).build()
            suspendCancellableCoroutine<AudioExtractionResult?> { outcome ->
                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        completed = true
                        val failure = if (exportResult.videoMimeType != null ||
                            exportResult.audioMimeType != MimeTypes.AUDIO_AAC) AudioExtractionResult.Unsupported else null
                        if (outcome.isActive) outcome.resume(failure)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, error: ExportException) {
                        completed = true
                        val issue = when (error.errorCode) {
                            ExportException.ERROR_CODE_IO_NO_PERMISSION,
                            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND -> AudioExtractionResult.Unavailable
                            ExportException.ERROR_CODE_IO_UNSPECIFIED,
                            ExportException.ERROR_CODE_MUXING_FAILED -> AudioExtractionResult.SaveFailed
                            else -> AudioExtractionResult.Unsupported
                        }
                        if (outcome.isActive) outcome.resume(issue)
                    }
                }
                if (outcome.isActive) {
                    val active = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(listener).build()
                    transformer = active
                    active.start(edited, destination.absolutePath)
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: SecurityException) {
            AudioExtractionResult.Unavailable
        } catch (_: IOException) {
            AudioExtractionResult.SaveFailed
        } catch (_: RuntimeException) {
            AudioExtractionResult.Unsupported
        } finally {
            // Transformer is Looper-confined. Cancellation also runs on Main.
            if (!completed) runCatching { transformer?.cancel() }
        }
    }

private suspend fun publishAudio(context: Context, staged: File, sourceName: String): AudioExtractionResult =
    withContext(Dispatchers.IO) {
        val bytes = staged.length()
        if (bytes <= 0L) return@withContext AudioExtractionResult.SaveFailed
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, audioCopyName(sourceName, UUID.randomUUID().toString().take(8)))
            put(MediaStore.MediaColumns.MIME_TYPE, EXTRACTED_AUDIO_MIME)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Raya")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        var target: Uri? = null
        var published = false
        try {
            ensureActive()
            val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: return@withContext AudioExtractionResult.SaveFailed
            target = uri
            val written = resolver.openOutputStream(uri, "w")?.use { output ->
                staged.inputStream().buffered().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var countTotal = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        countTotal += n
                    }
                    countTotal
                }
            }
            ensureActive()
            if (written != bytes) return@withContext AudioExtractionResult.SaveFailed
            val completed = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            published = resolver.update(uri, completed, null, null) == 1
            if (published) AudioExtractionResult.Saved(uri, bytes) else AudioExtractionResult.SaveFailed
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: IOException) {
            AudioExtractionResult.SaveFailed
        } catch (_: RuntimeException) {
            AudioExtractionResult.SaveFailed
        } finally {
            if (!published) target?.let { runCatching { resolver.delete(it, null, null) } }
        }
    }
