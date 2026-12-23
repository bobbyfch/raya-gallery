package com.limaraya.raya.feature.video

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.limaraya.raya.data.PhotoCompression
import com.limaraya.raya.data.canVerifySmallerCopy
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

internal data class VideoCompressionSource(
    val uri: Uri,
    val name: String,
    val size: Long?,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
)

internal sealed interface VideoCompressionResult {
    data class Saved(val uri: Uri, val bytes: Long, val codec: VideoCompressionCodec) : VideoCompressionResult
    data class NotSmaller(val outputBytes: Long) : VideoCompressionResult
    data object OriginalSizeUnknown : VideoCompressionResult
    data object Unavailable : VideoCompressionResult
    data object Unsupported : VideoCompressionResult
    data object SaveFailed : VideoCompressionResult
}

/** Encoder discovery isn't a guarantee for a particular format/resolution. */
internal suspend fun availableVideoCompressionCodecs(): List<VideoCompressionCodec> = withContext(Dispatchers.IO) {
    val advertised = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { it.isEncoder }.flatMap { it.supportedTypes.asList() }
    }.getOrDefault(emptyList())
    VideoCompressionCodec.entries.filter { codec -> advertised.any { it.equals(codec.mimeType, ignoreCase = true) } }
}

internal suspend fun describeVideoCompression(context: Context, uri: Uri): VideoCompressionSource? =
    withContext(Dispatchers.IO) {
        if (uri.scheme != "content") return@withContext null
        val media = MediaMetadataRetriever()
        try {
            media.setDataSource(context, uri)
            if (media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes") return@withContext null
            val width = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                ?.takeIf { it >= 2 } ?: return@withContext null
            val height = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                ?.takeIf { it >= 2 } ?: return@withContext null
            val duration = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?.takeIf { it > 0 } ?: return@withContext null
            val audio = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val file = PhotoCompression.describe(context, uri)
            ensureActive()
            VideoCompressionSource(uri, file.displayName.takeUnless { it == "Photo" } ?: "Video",
                file.size, duration, width, height, audio)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { media.release() }
        }
    }

@OptIn(UnstableApi::class)
internal suspend fun saveVideoCompression(
    context: Context,
    source: VideoCompressionSource,
    plan: VideoCompressionPlan,
    codec: VideoCompressionCodec,
    requireSmaller: Boolean,
): VideoCompressionResult {
    if (source.uri.scheme != "content" || plan.shortSide !in 2..1080 ||
        plan.videoBitrate < MIN_VIDEO_BITRATE || plan.shortSide > minOf(source.width, source.height))
        return VideoCompressionResult.Unsupported
    if (!canVerifySmallerCopy(source.size, requireSmaller)) return VideoCompressionResult.OriginalSizeUnknown
    val staged = File(context.cacheDir, "raya-media-" + UUID.randomUUID() + ".mp4")
    try {
        val outcome = transformCompressedVideo(context, source, plan, codec, staged)
        val exported = when (outcome) {
            is CompressionExport.Completed -> outcome.result
            CompressionExport.Unavailable -> return VideoCompressionResult.Unavailable
            CompressionExport.Unsupported -> return VideoCompressionResult.Unsupported
            CompressionExport.Failed -> return VideoCompressionResult.SaveFailed
        }
        val actualCodec = VideoCompressionCodec.entries.firstOrNull { it.mimeType == exported.videoMimeType }
            ?: return VideoCompressionResult.Unsupported
        if (source.hasAudio && exported.audioMimeType == null) return VideoCompressionResult.Unsupported
        val bytes = withContext(Dispatchers.IO) { staged.length() }
        if (bytes <= 0) return VideoCompressionResult.SaveFailed
        if (requireSmaller && source.size != null && bytes >= source.size)
            return VideoCompressionResult.NotSmaller(bytes)
        return when (val saved = publishVideo(context, staged, if (requireSmaller) "raya-compressed" else "raya-converted")) {
            is VideoEditResult.Saved -> VideoCompressionResult.Saved(saved.uri, bytes, actualCodec)
            else -> VideoCompressionResult.SaveFailed
        }
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { staged.delete() }
    }
}

@OptIn(UnstableApi::class)
private sealed interface CompressionExport {
    data class Completed(val result: ExportResult) : CompressionExport
    data object Unavailable : CompressionExport
    data object Unsupported : CompressionExport
    data object Failed : CompressionExport
}

@OptIn(UnstableApi::class)
private suspend fun transformCompressedVideo(
    context: Context,
    source: VideoCompressionSource,
    plan: VideoCompressionPlan,
    codec: VideoCompressionCodec,
    destination: File,
): CompressionExport = withContext(Dispatchers.Main.immediate) {
    var transformer: Transformer? = null
    var finished = false
    try {
        // The short side works for both portrait and landscape. No upscaling.
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(source.uri))
            .setEffects(Effects(emptyList(), listOf(Presentation.createForShortSide(plan.shortSide))))
            .build()
        val encoder = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(plan.videoBitrate).build())
            .setRequestedAudioEncoderSettings(AudioEncoderSettings.Builder().setBitrate(VIDEO_AUDIO_BITRATE).build())
            .setEnableFallback(true)
            .build()
        suspendCancellableCoroutine { continuation ->
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    finished = true
                    if (continuation.isActive) continuation.resume(CompressionExport.Completed(exportResult))
                }

                override fun onError(composition: Composition, exportResult: ExportResult, error: ExportException) {
                    finished = true
                    if (!continuation.isActive) return
                    val failure = when (error.errorCode) {
                        ExportException.ERROR_CODE_IO_NO_PERMISSION,
                        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND -> CompressionExport.Unavailable
                        ExportException.ERROR_CODE_IO_UNSPECIFIED,
                        ExportException.ERROR_CODE_MUXING_FAILED -> CompressionExport.Failed
                        else -> CompressionExport.Unsupported
                    }
                    continuation.resume(failure)
                }
            }
            if (continuation.isActive) {
                val active = Transformer.Builder(context)
                    .setEncoderFactory(encoder)
                    .setVideoMimeType(codec.mimeType)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener).build()
                transformer = active
                active.start(edited, destination.absolutePath)
            }
        }
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: SecurityException) {
        CompressionExport.Unavailable
    } catch (_: IllegalArgumentException) {
        CompressionExport.Unsupported
    } catch (_: IllegalStateException) {
        CompressionExport.Unsupported
    } catch (_: IOException) {
        CompressionExport.Failed
    } finally {
        // Transformer is Looper-confined; cancel on the same dispatcher on disposal.
        if (!finished) runCatching { transformer?.cancel() }
    }
}
