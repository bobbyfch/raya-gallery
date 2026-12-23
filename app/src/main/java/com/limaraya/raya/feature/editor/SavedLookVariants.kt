package com.limaraya.raya.feature.editor

import android.content.Context
import android.util.AtomicFile
import com.limaraya.raya.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.UUID

internal const val SAVED_LOOK_VARIANT_LIMIT = 8
private const val SAVED_LOOK_SOURCE_LIMIT = 96
private const val SAVED_LOOK_MAX_BYTES = 192_000
private const val SAVED_LOOK_SUFFIX = ".variants.json"

/** Full local edit snapshot for one verified original. Keep the encoded
 * snapshot so removal of an imported LUT never silently changes a saved look. */
internal data class SavedLookVariant(val id: String, val name: String, val stateJson: String) {
    fun snapshot(): EditorState? = runCatching {
        val json = JSONObject(stateJson)
        val look = json.getJSONObject("look")
        val filter = if (look.isNull("filter")) null else look.getString("filter")
        // The draft decoder deliberately falls back if a preset disappeared;
        // a named variant must instead remain unavailable, not misrepresent it.
        json.toEditorState().takeIf { it.adj.filterId == filter }
    }.getOrNull()
}

internal fun addSavedLookVariant(
    current: List<SavedLookVariant>,
    rawName: String,
    state: EditorState,
    id: String = UUID.randomUUID().toString(),
): List<SavedLookVariant>? {
    val name = recipeName(rawName) ?: return null
    if (current.size >= SAVED_LOOK_VARIANT_LIMIT || current.any { it.id == id || it.name.equals(name, true) } ||
        id.length !in 1..80) return null
    val row = runCatching { SavedLookVariant(id, name, state.toDraftJson().toString()) }.getOrNull()
        ?: return null
    // This uses the same tested codec as draft recovery, not a new renderer.
    // Refuse an unrepresentable state rather than silently clamping a variant.
    return (current + row).takeIf { row.snapshot() == state }
}

internal fun encodeSavedLookVariants(source: EditorDraftSource, values: List<SavedLookVariant>): String {
    require(values.size <= SAVED_LOOK_VARIANT_LIMIT)
    require(values.map { it.id }.distinct().size == values.size)
    require(values.indices.all { index -> values.drop(index + 1).none { it.name.equals(values[index].name, true) } })
    return JSONObject().put("version", 1).put("source", source.toJson())
        .put("variants", JSONArray().apply {
            values.forEach { row ->
                require(row.id.length in 1..80 && recipeName(row.name) == row.name)
                put(JSONObject().put("id", row.id).put("name", row.name).put("state", JSONObject(row.stateJson)))
            }
        }).toString().also { require(it.toByteArray(Charsets.UTF_8).size <= SAVED_LOOK_MAX_BYTES) }
}

internal fun decodeSavedLookVariants(raw: String, source: EditorDraftSource): List<SavedLookVariant>? = runCatching {
    require(raw.toByteArray(Charsets.UTF_8).size <= SAVED_LOOK_MAX_BYTES)
    val root = JSONObject(raw)
    require(root.getInt("version") == 1 && source.matches(root.getJSONObject("source")))
    val rows = root.getJSONArray("variants")
    require(rows.length() <= SAVED_LOOK_VARIANT_LIMIT)
    val result = List(rows.length()) { index ->
        val row = rows.getJSONObject(index)
        val id = row.getString("id")
        val name = row.getString("name")
        require(id.length in 1..80 && recipeName(name) == name)
        val state = row.getJSONObject("state")
        // Validate geometry/stamp/look shape even if its optional LUT is absent.
        state.toEditorState()
        SavedLookVariant(id, name, state.toString())
    }
    require(result.map { it.id }.distinct().size == result.size)
    require(result.indices.all { index -> result.drop(index + 1).none { it.name.equals(result[index].name, true) } })
    result
}.getOrNull()

/** A separate, bounded non-backed-up store. No writes ever touch drafts,
 * original photos, or exported media. Full source identity hash prevents a
 * recycled MediaStore row from reading an earlier original's variants. */
internal object SavedLookVariants {
    private val lock = Any()

    internal class Session(
        private val context: Context,
        private val item: MediaItem,
        private val source: EditorDraftSource,
    ) {
        private val dir = File(context.noBackupFilesDir, "editor-variants")
        private val hash = MessageDigest.getInstance("SHA-256")
            .digest(source.toJson().toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        private val file = File(dir, hash + SAVED_LOOK_SUFFIX)
        private val atomic = AtomicFile(file)

        private fun verified(): Boolean =
            item.id >= 0 && EditorDraftStore.open(context, item)?.verifiedSource == source

        suspend fun read(): List<SavedLookVariant>? = withContext(Dispatchers.IO) {
            synchronized(lock) { if (verified()) readLocked() else null }
        }

        /** Compare-and-set the exact visible recipes. No overwrite on failed
         * reads, stale revisions, source replacement, duplicate name or cap. */
        suspend fun replace(expected: List<SavedLookVariant>, next: List<SavedLookVariant>): Boolean =
            withContext(Dispatchers.IO) {
                synchronized(lock) {
                    if (!verified() || readLocked() != expected) return@synchronized false
                    runCatching {
                        if (next.isEmpty()) {
                            atomic.delete()
                            return@runCatching readLocked() == emptyList<SavedLookVariant>()
                        }
                        if (!dir.isDirectory && !dir.mkdirs()) return@runCatching false
                        val existing = dir.listFiles()?.mapNotNull { entry ->
                            entry.name.takeIf { it.endsWith(SAVED_LOOK_SUFFIX) ||
                                it.endsWith("${SAVED_LOOK_SUFFIX}.bak") || it.endsWith("${SAVED_LOOK_SUFFIX}.new") }
                                ?.removeSuffix(".bak")?.removeSuffix(".new")
                        }?.distinct()?.size ?: return@runCatching false
                        if (!file.exists() && existing >= SAVED_LOOK_SOURCE_LIMIT) return@runCatching false
                        val bytes = encodeSavedLookVariants(source, next).toByteArray(Charsets.UTF_8)
                        val out = atomic.startWrite()
                        try {
                            out.write(bytes)
                            atomic.finishWrite(out)
                        } catch (failure: Exception) {
                            atomic.failWrite(out)
                            throw failure
                        }
                        file.length() == bytes.size.toLong() && file.readBytes().contentEquals(bytes)
                    }.getOrDefault(false)
                }
            }

        suspend fun apply(id: String): EditorState? = withContext(Dispatchers.IO) {
            synchronized(lock) {
                if (!verified()) return@synchronized null
                readLocked()?.firstOrNull { it.id == id }?.snapshot()
            }
        }

        private fun readLocked(): List<SavedLookVariant>? {
            val payload = try {
                atomic.openRead().use { stream ->
                    val length = stream.channel.size()
                    if (length !in 1L..SAVED_LOOK_MAX_BYTES.toLong()) return null
                    readEditorDraftPayload(stream, length)
                }
            } catch (_: FileNotFoundException) {
                val names = runCatching {
                    if (dir.isDirectory) dir.list()?.toList()
                    else if (dir.parentFile?.list()?.contains(dir.name) == false) emptyList()
                    else null
                }.getOrNull()
                return if (names != null && names.none {
                        it in setOf(file.name, file.name + ".bak", file.name + ".new")
                    }) emptyList() else null
            } catch (_: Exception) { return null }
            return (payload as? EditorDraftPayload.Complete)?.let {
                decodeSavedLookVariants(it.bytes.toString(Charsets.UTF_8), source)
            }
        }
    }

    suspend fun open(context: Context, item: MediaItem, expected: EditorDraftSource): Session? =
        withContext(Dispatchers.IO) {
            if (item.id < 0 || item.trashed || item.isVideo ||
                EditorDraftStore.open(context, item)?.verifiedSource != expected) null
            else Session(context.applicationContext, item, expected)
        }
}
