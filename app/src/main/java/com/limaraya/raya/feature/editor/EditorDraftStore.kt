package com.limaraya.raya.feature.editor

import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import android.util.AtomicFile
import com.limaraya.raya.data.MediaItem
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Local recovery only; neither photo bytes nor draft metadata enter Android backups. All calls run on IO. */
internal object EditorDraftStore {
    private val lock = Any()
    private val externalVolume = Regex("[a-zA-Z0-9_-]{1,80}")
    private const val limit = 12
    private const val suffix = ".draft.json"

    internal class Session(private val dir: File, private val source: EditorDraftSource) {
        // Read-only identity for separate virtual edit variants; no draft
        // recovery, discard or autosave is invoked by that feature.
        internal val verifiedSource: EditorDraftSource get() = source
        private val file = File(dir, source.key + suffix)
        private val atomic = AtomicFile(file)
        private var closed = false

        fun load(): EditorDraftLoad = synchronized(lock) {
            val payload = try {
                atomic.openRead().use { stream ->
                    readEditorDraftPayload(stream, stream.channel.size())
                }
            } catch (_: FileNotFoundException) {
                // AtomicFile may have a recoverable backup or pending write.
                // Only a positively absent file is a clean, writable session.
                val names = runCatching {
                    if (dir.isDirectory) dir.list()?.toList()
                    else if (dir.parentFile?.list()?.contains(dir.name) == false) emptyList()
                    else null
                }.getOrNull()
                if (names != null && names.none { it in setOf(file.name, file.name + ".bak", file.name + ".new") }) {
                    return@synchronized EditorDraftLoad.Loaded(null)
                }
                return@synchronized EditorDraftLoad.Unavailable
            } catch (_: IOException) {
                return@synchronized EditorDraftLoad.Unavailable
            } catch (_: SecurityException) {
                return@synchronized EditorDraftLoad.Unavailable
            }
            when (payload) {
                EditorDraftPayload.Unavailable -> EditorDraftLoad.Unavailable
                EditorDraftPayload.InvalidSize -> {
                    atomic.delete()
                    EditorDraftLoad.Loaded(null)
                }
                is EditorDraftPayload.Complete -> {
                    val draft = decodeEditorDraft(payload.bytes.toString(Charsets.UTF_8), source, System.currentTimeMillis())
                    if (draft == null) atomic.delete()
                    EditorDraftLoad.Loaded(draft)
                }
            }
        }

        fun isSameSourceAs(other: Session?): Boolean = source == other?.source

        fun save(
            draft: EditorDraft?,
            closeAfterSave: Boolean = false,
            checkCurrent: () -> Unit,
        ): Boolean = synchronized(lock) {
            checkCurrent()
            if (closed) return@synchronized false
            if (draft == null) {
                atomic.delete()
                return@synchronized true
            }
            runCatching {
                val now = System.currentTimeMillis()
                val payload = encodeEditorDraft(source, draft, now).toByteArray(Charsets.UTF_8)
                if (payload.size > EDITOR_DRAFT_MAX_BYTES || (!dir.isDirectory && !dir.mkdirs())) return@runCatching false
                val out = atomic.startWrite()
                try {
                    out.write(payload)
                    atomic.finishWrite(out)
                } catch (e: Exception) {
                    atomic.failWrite(out)
                    throw e
                }
                if (closeAfterSave) {
                    // AtomicFile internally logs some sync/rename failures instead of throwing.
                    if (file.length() != payload.size.toLong() || !file.readBytes().contentEquals(payload)) {
                        return@runCatching false
                    }
                    closed = true
                }
                prune(now)
                true
            }.getOrDefault(false)
        }

        private fun prune(now: Long) {
            runCatching {
                val others = dir.listFiles().orEmpty()
                    .filter { it.name.endsWith(suffix) && it != file }
                    .sortedByDescending(File::lastModified)
                others.forEachIndexed { i, other ->
                    if (i >= limit - 1 || other.lastModified() < now - EDITOR_DRAFT_MAX_AGE_MS) {
                        AtomicFile(other).delete()
                    }
                }
            }
        }

        fun discard(close: Boolean = false) {
            synchronized(lock) {
                atomic.delete()
                if (close) closed = true
            }
        }
    }

    /** A URI alone is not an identity: row IDs can be reused after replacement or an index reset. */
    fun open(context: Context, item: MediaItem): Session? {
        val uri = item.uri
        val path = uri.pathSegments
        if (
            item.isVideo || item.trashed || uri.scheme != ContentResolver.SCHEME_CONTENT ||
            uri.authority != MediaStore.AUTHORITY ||
            path.firstOrNull()?.let { it == MediaStore.VOLUME_EXTERNAL || it == MediaStore.VOLUME_EXTERNAL_PRIMARY } != true ||
            (path.drop(1).dropLast(1) != listOf("images", "media") && path.drop(1).dropLast(1) != listOf("file")) ||
            uri.lastPathSegment?.toLongOrNull() != item.id
        ) return null // Never create recovery data for Vault or another private provider.
        val source = runCatching {
            val columns = arrayOf(
                MediaStore.MediaColumns.VOLUME_NAME,
                MediaStore.MediaColumns.GENERATION_ADDED,
                MediaStore.MediaColumns.GENERATION_MODIFIED,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.MIME_TYPE,
            )
            val args = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE)
            }
            context.contentResolver.query(uri, columns, args, null)?.use { cursor ->
                if (!cursor.moveToFirst() || (0..5).any(cursor::isNull)) return null
                val volume = cursor.getString(0)
                if (volume == MediaStore.VOLUME_INTERNAL || volume == MediaStore.VOLUME_EXTERNAL ||
                    !externalVolume.matches(volume) || !cursor.getString(5).startsWith("image/")
                ) return null
                val version = MediaStore.getVersion(context, volume).takeIf(String::isNotBlank) ?: return null
                val added = cursor.getLong(1).takeIf { it > 0 } ?: return null
                val changed = cursor.getLong(2).takeIf { it >= added } ?: return null
                val modified = cursor.getLong(3)
                val size = cursor.getLong(4).takeIf { it > 0 } ?: return null
                EditorDraftSource(volume, item.id, version, added, changed, modified, size)
            }
        }.getOrNull() ?: return null
        return Session(File(context.noBackupFilesDir, "editor-drafts"), source)
    }
}
