package com.limaraya.raya.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val VOICE_MAX_BYTES = 10L * 1024 * 1024
internal const val VOICE_MAX_LIBRARY_BYTES = 100L * 1024 * 1024

/** No original audio URI, filename or photo data is persisted in the attachment index. */
internal data class VoiceStorySource(val key: String, val volume: String, val dateAdded: Long) {
    fun revision(volumeVersion: String): String =
        galleryToolRevision(listOf(volumeVersion, volume, key, dateAdded))
}

internal fun MediaItem.voiceStorySource(): VoiceStorySource? {
    if (isVideo || trashed || id <= 0 || dateAddedSec <= 0 || uri.scheme != "content" ||
        uri.authority != "media") return null
    val volume = volumeName.ifBlank { uri.pathSegments.firstOrNull().orEmpty() }
    return volume.takeIf { it.isNotBlank() && it.length <= 80 }?.let {
        VoiceStorySource(key, it, dateAddedSec)
    }
}

internal class VoiceLimitExceeded : Exception()

internal suspend fun copyVoiceWithinLimit(input: InputStream, output: OutputStream, limit: Long): Long {
    val buffer = ByteArray(32 * 1024)
    var bytes = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val n = input.read(buffer)
        if (n < 0) break
        if (n == 0) continue
        if (n > limit - bytes) throw VoiceLimitExceeded()
        output.write(buffer, 0, n)
        bytes += n
    }
    return bytes
}

internal data class VoiceStoryUsage(val count: Int, val bytes: Long)

internal enum class VoiceImportResult { Saved, TooLarge, InvalidAudio, Unavailable, AlreadyAttached }

/** An explicit import, never a microphone recording. Audio only, local and excluded from backups. */
internal object VoiceStoryStore {
    private val worker = Dispatchers.IO.limitedParallelism(1)

    private fun folder(context: Context): File = File(context.noBackupFilesDir, "voice-stories-v1")
    private fun attachment(context: Context, source: VoiceStorySource): File? {
        val version = mediaVolumeVersions(context, listOf(source.volume))[source.volume] ?: return null
        return File(folder(context), source.revision(version) + ".audio")
    }

    suspend fun find(context: Context, source: VoiceStorySource): File? = withContext(worker) {
        // Runs from the Info sheet's LaunchedEffect: an unavailable
        // attachment store reads as "no attachment", never a crash.
        runCatching {
            attachment(context, source)?.takeIf { it.isFile && it.length() in 1..VOICE_MAX_BYTES }
        }.getOrNull()
    }

    suspend fun remove(context: Context, source: VoiceStorySource): Boolean = withContext(worker) {
        val file = attachment(context, source) ?: return@withContext false
        !file.exists() || file.delete()
    }

    suspend fun usage(context: Context): VoiceStoryUsage = withContext(worker) {
        val files = folder(context).listFiles()?.filter { it.isFile }.orEmpty()
        VoiceStoryUsage(files.count { it.name.endsWith(".audio") }, files.sumOf { it.length() })
    }

    suspend fun clear(context: Context): Boolean = withContext(worker) {
        val directory = folder(context)
        !directory.exists() || directory.deleteRecursively()
    }

    suspend fun attach(context: Context, source: VoiceStorySource, selected: Uri,
        authorized: () -> Boolean): VoiceImportResult = withContext(worker) {
        if (!authorized() || selected.scheme != "content") return@withContext VoiceImportResult.Unavailable
        val target = attachment(context, source) ?: return@withContext VoiceImportResult.Unavailable
        val directory = folder(context)
        if (!directory.isDirectory && !directory.mkdirs()) return@withContext VoiceImportResult.Unavailable
        if (target.exists()) return@withContext VoiceImportResult.AlreadyAttached
        // Only serialized imports can create .part files, safe to remove abandoned ones on startup.
        directory.listFiles()?.filter { it.isFile && it.name.endsWith(".part") }?.forEach { it.delete() }
        val used = directory.listFiles()?.filter { it.isFile }?.sumOf { it.length() }
            ?: return@withContext VoiceImportResult.Unavailable
        val limit = minOf(VOICE_MAX_BYTES, VOICE_MAX_LIBRARY_BYTES - used)
        if (limit <= 0) return@withContext VoiceImportResult.TooLarge
        var pending: File? = null
        try {
            val temp = File.createTempFile("voice-", ".part", directory)
            pending = temp
            val bytes = context.contentResolver.openInputStream(selected)?.use { input ->
                temp.outputStream().use { output -> copyVoiceWithinLimit(input, output, limit) }
            } ?: return@withContext VoiceImportResult.Unavailable
            if (bytes <= 0L || !isValidAudio(temp)) return@withContext VoiceImportResult.InvalidAudio
            currentCoroutineContext().ensureActive()
            if (!authorized() || attachment(context, source) != target) return@withContext VoiceImportResult.Unavailable
            if (!temp.renameTo(target)) return@withContext VoiceImportResult.Unavailable
            VoiceImportResult.Saved
        } catch (c: CancellationException) {
            throw c
        } catch (_: VoiceLimitExceeded) {
            VoiceImportResult.TooLarge
        } catch (_: Exception) {
            VoiceImportResult.Unavailable
        } finally {
            pending?.delete()
        }
    }

    private fun isValidAudio(file: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes" &&
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes" &&
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { it in 1..600_000 } == true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }
}
