package com.limaraya.raya.data

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val RESUME_LIMIT = 100
private const val RESUME_MIN_POSITION_MS = 10_000L

/** In-memory source only. Disk keeps a SHA of this revision + MediaStore volume version. */
internal data class VideoResumeSource(
    val uriKey: String,
    val volume: String,
    val id: Long,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val providerDurationMs: Long,
    val dateModifiedSec: Long,
    val generationModified: Long,
) {
    fun revision(volumeVersion: String): String = galleryToolRevision(listOf(
        volumeVersion, volume, uriKey, id, dateAddedSec, sizeBytes,
        providerDurationMs, dateModifiedSec, generationModified,
    ))
}

internal fun MediaItem.videoResumeSource(): VideoResumeSource? {
    if (!isVideo || trashed || uri.scheme != "content" || uri.authority != "media" ||
        id <= 0L || dateAddedSec <= 0L || sizeBytes <= 0L ||
        (dateModifiedSec <= 0L && generationModified <= 0L)
    ) return null
    val volume = volumeName.ifBlank { uri.pathSegments.firstOrNull().orEmpty() }
    if (volume.isBlank() || volume.length > 80) return null
    return VideoResumeSource(key, volume, id, dateAddedSec, sizeBytes,
        durationMs, dateModifiedSec, generationModified)
}

internal enum class ResumeDecision { Ignore, Clear, Save }

internal fun videoResumeDecision(positionMs: Long, durationMs: Long, completed: Boolean = false): ResumeDecision {
    if (completed) return ResumeDecision.Clear
    if (durationMs <= 0L || positionMs < 0L) return ResumeDecision.Ignore
    // Up to 15 seconds or 5% near the end, at least 5 seconds for short clips.
    val nearEnd = (durationMs / 20L).coerceIn(5_000L, 15_000L)
    if (positionMs < RESUME_MIN_POSITION_MS || durationMs - positionMs <= nearEnd) return ResumeDecision.Clear
    return ResumeDecision.Save
}

internal data class VideoResumeRecord(val revision: String, val positionMs: Long, val durationMs: Long)
internal data class VideoResumeSession(val revision: String, val epoch: Long, val positionMs: Long?)

internal fun updateVideoResumeRecords(
    current: List<VideoResumeRecord>, revision: String, positionMs: Long,
    durationMs: Long, completed: Boolean = false,
): List<VideoResumeRecord> = when (videoResumeDecision(positionMs, durationMs, completed)) {
    ResumeDecision.Ignore -> current
    ResumeDecision.Clear -> current.filterNot { it.revision == revision }
    ResumeDecision.Save -> (current.filterNot { it.revision == revision } +
        VideoResumeRecord(revision, positionMs, durationMs)).takeLast(RESUME_LIMIT)
}

internal object VideoResumeCodec {
    private const val schema = 1
    private val validHash = Regex("[0-9a-f]{64}")

    fun read(input: DataInputStream): List<VideoResumeRecord> {
        require(input.readInt() == schema)
        val count = input.readInt()
        require(count in 0..RESUME_LIMIT)
        return List(count) {
            val revision = input.readUTF()
            val position = input.readLong()
            val duration = input.readLong()
            require(validHash.matches(revision))
            VideoResumeRecord(revision, position, duration)
        }.filter { videoResumeDecision(it.positionMs, it.durationMs) == ResumeDecision.Save }
            .asReversed().distinctBy { it.revision }.asReversed()
    }

    fun write(output: DataOutputStream, records: List<VideoResumeRecord>) {
        val bounded = records.filter { validHash.matches(it.revision) &&
            videoResumeDecision(it.positionMs, it.durationMs) == ResumeDecision.Save }.takeLast(RESUME_LIMIT)
        output.writeInt(schema)
        output.writeInt(bounded.size)
        bounded.forEach {
            output.writeUTF(it.revision)
            output.writeLong(it.positionMs)
            output.writeLong(it.durationMs)
        }
    }
}

/** Optional playback history. Never in backups, no names, paths or raw URIs.
 * Serialized disk access; fire-and-forget checkpoints survive viewer disposal.
 * An opt-out bumps the epoch so already-enqueued playback callbacks cannot
 * re-create history after clear.
 */
internal object VideoResumeStore {
    private const val fileName = "video-resume-v1.bin"
    private val worker = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)
    private val epoch = AtomicLong(0)
    private val clearedThrough = AtomicLong(0)

    suspend fun lookup(context: Context, source: VideoResumeSource): VideoResumeSession? {
        val requestedEpoch = epoch.get()
        return withContext(worker) {
            val app = context.applicationContext
            if (requestedEpoch != epoch.get() || clearedThrough.get() != requestedEpoch) return@withContext null
            val volumeVersion = mediaVolumeVersions(app, listOf(source.volume))[source.volume]
                ?: return@withContext null
            val revision = source.revision(volumeVersion)
            val records = app.galleryToolFile(fileName).readToolState(VideoResumeCodec::read).orEmpty()
            if (requestedEpoch != epoch.get()) return@withContext null
            VideoResumeSession(revision, requestedEpoch, records.lastOrNull { it.revision == revision }?.positionMs)
        }
    }

    fun checkpoint(context: Context, session: VideoResumeSession, positionMs: Long, durationMs: Long,
        completed: Boolean = false) {
        if (session.epoch != epoch.get() || clearedThrough.get() != session.epoch ||
            videoResumeDecision(positionMs, durationMs, completed) == ResumeDecision.Ignore) return
        val app = context.applicationContext
        scope.launch {
            if (session.epoch != epoch.get() || clearedThrough.get() != session.epoch) return@launch
            try {
                val file = app.galleryToolFile(fileName)
                val before = file.readToolState(VideoResumeCodec::read).orEmpty()
                val after = updateVideoResumeRecords(before, session.revision, positionMs, durationMs, completed)
                if (before == after || session.epoch != epoch.get()) return@launch
                if (after.isEmpty()) file.delete() else file.writeToolState { VideoResumeCodec.write(it, after) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Resume is best-effort; never interfere with video playback.
            }
        }
    }

    suspend fun clear(context: Context) {
        val target = epoch.incrementAndGet()
        // Settings can be toggled again while this effect is pending. The
        // opt-out delete must finish even if the caller's composition is cancelled.
        withContext(worker + NonCancellable) {
            val file = context.applicationContext.galleryToolFile(fileName)
            try {
                file.delete()
                val base = file.baseFile
                if (!base.exists() && !File(base.path + ".bak").exists() &&
                    !File(base.path + ".new").exists() && epoch.get() == target
                ) clearedThrough.set(target)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep lookup/checkpoint disabled if the private store could not be removed.
            }
        }
    }
}
