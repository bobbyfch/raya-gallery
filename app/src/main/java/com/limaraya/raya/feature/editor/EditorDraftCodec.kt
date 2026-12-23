package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.NormalizedCrop
import com.limaraya.raya.data.hasEditorPerspective
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.IOException

internal data class EditorState(
    val adj: EditAdjustments = EditAdjustments(),
    val crop: NormalizedCrop = NormalizedCrop(0f, 0f, 1f, 1f),
    val aspect: EditorCropAspect = EditorCropAspect.Free,
    val rotationQuarters: Int = 0,
    val flipped: Boolean = false,
    val straightenDeg: Float = 0f,
    val fitWholePhoto: Boolean = false,
    val horizontalPerspective: Float = 0f,
    val verticalPerspective: Float = 0f,
) {
    val perspective: Boolean get() = hasEditorPerspective(horizontalPerspective, verticalPerspective)
    val fitRatio: Float? get() = if (fitWholePhoto && aspect.width > 0 && aspect.height > 0)
        aspect.width.toFloat() / aspect.height else null
    val pixelAspect: EditorCropAspect get() = if (fitRatio != null) EditorCropAspect.Free else aspect
}

internal data class EditorDraftSource(
    val volume: String,
    val id: Long,
    val storeVersion: String,
    val generationAdded: Long,
    val generationModified: Long,
    val dateModified: Long,
    val size: Long,
) {
    val key: String get() = "$volume-$id"

    fun matches(value: JSONObject): Boolean =
        value.optString("volume") == volume &&
            value.optLong("id", -1) == id &&
            value.optString("storeVersion") == storeVersion &&
            value.optLong("added", -1) == generationAdded &&
            value.optLong("changed", -1) == generationModified &&
            value.optLong("modified", -1) == dateModified &&
            value.optLong("size", -1) == size

    fun toJson() = JSONObject().put("volume", volume).put("id", id)
        .put("storeVersion", storeVersion).put("added", generationAdded)
        .put("changed", generationModified).put("modified", dateModified).put("size", size)
}

internal data class EditorDraft(
    val state: EditorState,
    val history: List<EditorState>,
    val redo: List<EditorState>,
)

internal const val EDITOR_DRAFT_MAX_BYTES = 320_000
internal const val EDITOR_DRAFT_HISTORY_LIMIT = 12
internal const val EDITOR_DRAFT_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000

/** A failed read is not an invalid draft. Never let a transient short read
 * or I/O error authorize autosave/discard over unseen recovery data. */
internal sealed interface EditorDraftPayload {
    data class Complete(val bytes: ByteArray) : EditorDraftPayload
    data object InvalidSize : EditorDraftPayload
    data object Unavailable : EditorDraftPayload
}

internal fun readEditorDraftPayload(input: InputStream, length: Long): EditorDraftPayload {
    if (length !in 1L..EDITOR_DRAFT_MAX_BYTES.toLong()) return EditorDraftPayload.InvalidSize
    return try {
        val bytes = ByteArray(length.toInt())
        var offset = 0
        while (offset < bytes.size) {
            val count = input.read(bytes, offset, bytes.size - offset)
            if (count <= 0) return EditorDraftPayload.Unavailable
            offset += count
        }
        if (input.read() != -1) EditorDraftPayload.Unavailable
        else EditorDraftPayload.Complete(bytes)
    } catch (_: IOException) {
        EditorDraftPayload.Unavailable
    }
}

internal sealed interface EditorDraftLoad {
    data class Loaded(val draft: EditorDraft?) : EditorDraftLoad
    data object Unavailable : EditorDraftLoad
}


internal fun encodeEditorDraft(source: EditorDraftSource, draft: EditorDraft, nowMs: Long): String {
    fun List<EditorState>.toJson(): JSONArray =
        JSONArray().also { a -> takeLast(EDITOR_DRAFT_HISTORY_LIMIT).forEach { a.put(it.toDraftJson()) } }
    return JSONObject().put("version", 1).put("source", source.toJson()).put("time", nowMs)
        .put("state", draft.state.toDraftJson()).put("history", draft.history.toJson())
        .put("redo", draft.redo.toJson()).toString()
}

internal fun decodeEditorDraft(raw: String, source: EditorDraftSource, nowMs: Long): EditorDraft? {
    if (raw.length > EDITOR_DRAFT_MAX_BYTES) return null
    return runCatching {
        val root = JSONObject(raw)
        if (root.optInt("version") != 1 || !source.matches(root.getJSONObject("source"))) return null
        val time = root.getLong("time")
        if (time !in (nowMs - EDITOR_DRAFT_MAX_AGE_MS)..nowMs) return null
        val state = root.getJSONObject("state").toEditorState()
        fun JSONArray?.readStack(): List<EditorState> = buildList {
            val array = this@readStack ?: return@buildList
            for (i in (array.length() - EDITOR_DRAFT_HISTORY_LIMIT).coerceAtLeast(0) until array.length()) {
                add(array.getJSONObject(i).toEditorState())
            }
        }
        EditorDraft(state, root.optJSONArray("history").readStack(), root.optJSONArray("redo").readStack())
    }.getOrNull()
}

internal fun EditorState.toDraftJson() = JSONObject().apply {
    put("look", encodeEditorLook(adj))
    put("timestamp", adj.timestamp)
    put("stampDate", adj.timestampText?.let(::editorFilmDate) ?: JSONObject.NULL)
    put("crop", JSONArray().put(crop.left.toDouble()).put(crop.top.toDouble())
        .put(crop.right.toDouble()).put(crop.bottom.toDouble()))
    put("aspect", aspect.name)
    put("rotation", rotationQuarters)
    put("flipped", flipped)
    put("straighten", straightenDeg.toDouble())
    put("fit", fitWholePhoto)
    put("h", horizontalPerspective.toDouble())
    put("v", verticalPerspective.toDouble())
}

internal fun JSONObject.toEditorState(): EditorState {
    val a = getJSONArray("crop")
    fun JSONArray.unit(index: Int): Float = getDouble(index).toFloat().apply { require(this in 0f..1f) }
    val crop = NormalizedCrop(a.unit(0), a.unit(1), a.unit(2), a.unit(3))
    require(crop.width > 0f && crop.height > 0f)
    fun scalar(key: String, max: Float) = getDouble(key).toFloat().apply { require(this in -max..max) }
    return EditorState(
        adj = decodeEditorLook(getJSONObject("look")).copy(
            timestamp = getBoolean("timestamp"),
            timestampText = editorFilmDate(optString("stampDate", "")),
        ),
        crop = crop,
        aspect = EditorCropAspect.valueOf(getString("aspect")),
        rotationQuarters = getInt("rotation").apply { require(this in 0..3) },
        flipped = getBoolean("flipped"),
        straightenDeg = scalar("straighten", 15f),
        fitWholePhoto = getBoolean("fit"),
        horizontalPerspective = scalar("h", 1f),
        verticalPerspective = scalar("v", 1f),
    )
}
