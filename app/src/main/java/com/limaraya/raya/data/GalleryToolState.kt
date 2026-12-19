package com.limaraya.raya.data

import android.content.Context
import android.provider.MediaStore
import android.util.AtomicFile
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException

internal fun Context.galleryToolFile(name: String): AtomicFile =
    AtomicFile(File(noBackupFilesDir, name))

internal fun <T> AtomicFile.readToolState(block: (DataInputStream) -> T): T? = try {
    openRead().use { DataInputStream(it.buffered()).use(block) }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

internal fun AtomicFile.writeToolState(block: (DataOutputStream) -> Unit) {
    val stream = startWrite()
    try {
        val output = DataOutputStream(stream.buffered())
        block(output)
        output.flush()
        finishWrite(stream)
    } catch (error: Exception) {
        failWrite(stream)
        throw error
    }
}

internal fun mediaVolumeVersions(context: Context, volumes: Iterable<String>): Map<String, String> =
    volumes.toSet().filter { it.isNotBlank() }.mapNotNull { volume ->
        val version = try {
            MediaStore.getVersion(context, volume).takeIf(String::isNotBlank)
        } catch (_: IllegalStateException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
        version?.let { volume to it }
    }.toMap()

/** Store hashes of media identities, not filenames, URIs, photos or raw metadata. */
internal fun MediaItem.galleryToolRevision(volumeVersion: String?): String {
    return galleryToolRevision(listOf(
        volumeVersion.orEmpty(), volumeName, key, mimeType, name, relativePath,
        dateAddedSec, generationModified, dateModifiedSec, sizeBytes,
    ))
}

internal fun galleryToolRevision(fields: List<Any>): String {
    val input = fields.joinToString("") { value ->
        val text = value.toString()
        "${text.length}:$text"
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    val hex = "0123456789abcdef"
    return CharArray(digest.size * 2).apply {
        digest.forEachIndexed { index, byte ->
            val number = byte.toInt() and 255
            this[index * 2] = hex[number ushr 4]
            this[index * 2 + 1] = hex[number and 15]
        }
    }.concatToString()
}
