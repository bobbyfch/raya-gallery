package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.NormalizedCrop
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SavedLookVariantsTest {
    private val source = EditorDraftSource("external_primary", 123, "index", 20, 30, 100, 500)
    private val state = EditorState(
        adj = EditAdjustments(warmth = .3f, grain = .4f, timestamp = true, timestampText = "2026-12-23"),
        crop = NormalizedCrop(.1f, .2f, .8f, .9f),
        aspect = EditorCropAspect.Portrait,
        rotationQuarters = 1,
        flipped = true,
        straightenDeg = 3f,
        horizontalPerspective = .2f,
    )

    @Test fun storesCompleteSnapshotWithoutHistoryOrImageCopy() {
        val rows = addSavedLookVariant(emptyList(), "Warm", state, "a")!!
        val encoded = encodeSavedLookVariants(source, rows)
        assertEquals(state, decodeSavedLookVariants(encoded, source)?.single()?.snapshot())
        assertFalse(JSONObject(encoded).has("history"))
        assertFalse(JSONObject(encoded).has("redo"))
    }

    @Test fun differentOriginalNeverMatchesEvenWhenRowIdIsReused() {
        val raw = encodeSavedLookVariants(source, addSavedLookVariant(emptyList(), "Warm", state, "a")!!)
        assertNull(decodeSavedLookVariants(raw, source.copy(volume = "external_card")))
        assertNull(decodeSavedLookVariants(raw, source.copy(generationAdded = 21)))
        assertNull(decodeSavedLookVariants(raw, source.copy(generationModified = 31)))
        assertNull(decodeSavedLookVariants(raw, source.copy(storeVersion = "new-index")))
        assertNull(decodeSavedLookVariants(raw, source.copy(size = 501)))
    }

    @Test fun noDuplicateNameOrUnboundedVariants() {
        val row = addSavedLookVariant(emptyList(), "Warm", state, "a")!!
        assertNull(addSavedLookVariant(row, "warm", state, "b"))
        assertNull(addSavedLookVariant(row, "Other", state, "a"))
        assertNull(addSavedLookVariant(row, " ", state, "b"))
        var values = row
        repeat(SAVED_LOOK_VARIANT_LIMIT - 1) { i ->
            values = addSavedLookVariant(values, "look-$i", state, "id-$i")!!
        }
        assertNull(addSavedLookVariant(values, "Overflow", state, "x"))
        assertEquals(SAVED_LOOK_VARIANT_LIMIT, values.size)
    }

    @Test fun removedLutIsUnavailableRatherThanSilentlyApplyingDifferentLook() {
        val row = addSavedLookVariant(emptyList(), "With LUT", state, "a")!!.single()
        val json = JSONObject(row.stateJson)
        json.getJSONObject("look").put("filter", "removed-lut")
        val stored = encodeSavedLookVariants(source, listOf(row.copy(stateJson = json.toString())))
        val recovered = decodeSavedLookVariants(stored, source)!!.single()
        assertEquals("With LUT", recovered.name)
        assertNull(recovered.snapshot())
        assertEquals("removed-lut", JSONObject(recovered.stateJson).getJSONObject("look").getString("filter"))
    }

    @Test fun malformedStoreDoesNotBecomeEmptyWritableState() {
        val raw = encodeSavedLookVariants(source, addSavedLookVariant(emptyList(), "Warm", state, "a")!!)
        assertNull(decodeSavedLookVariants(raw.take(30), source))
        assertNull(decodeSavedLookVariants(JSONObject(raw).put("version", 99).toString(), source))
        assertNull(decodeSavedLookVariants(" ".repeat(192001), source))
    }
}
