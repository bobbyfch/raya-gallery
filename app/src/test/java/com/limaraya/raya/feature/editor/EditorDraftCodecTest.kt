package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.NormalizedCrop
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertNull
import org.junit.Test

class EditorDraftCodecTest {
    private val source = EditorDraftSource("external_primary", 123L, "index-2", 21L, 30L, 100L, 4096L)
    private val now = 2_000_000_000_000L
    private val adjusted = EditorState(
        adj = EditAdjustments(
            grainOverride = 0.35f,
            timestamp = true,
            timestampText = "2026-12-19",
            warmth = -0.25f,
        ),
        crop = NormalizedCrop(0.125f, 0.25f, 0.75f, 0.875f),
        aspect = EditorCropAspect.Portrait,
        rotationQuarters = 1,
        flipped = true,
        straightenDeg = -4.25f,
        fitWholePhoto = true,
        verticalPerspective = 0.5f,
        horizontalPerspective = -0.25f,
    )

    @Test fun roundTripsGeometryLookStampAndHistoryWithoutChangingRecipeBehavior() {
        val draft = EditorDraft(adjusted, listOf(EditorState()), listOf(adjusted.copy(flipped = false)))
        assertEquals(draft, decodeEditorDraft(encodeEditorDraft(source, draft, now), source, now + 1))
        val recipe = EditorRecipe("Look", adjusted.adj)
        val decodedRecipe = decodeEditorRecipes(encodeEditorRecipes(listOf(recipe)))!!.single()
        assertEquals(adjusted.adj.copy(timestamp = false, timestampText = null), decodedRecipe.adjustments)
    }

    @Test fun rejectsReplacementOrReindexedSourceEvenWhenRowIdSurvives() {
        val saved = encodeEditorDraft(source, EditorDraft(adjusted, emptyList(), emptyList()), now)
        listOf(
            source.copy(volume = "external_card"),
            source.copy(id = 124L),
            source.copy(storeVersion = "index-3"),
            source.copy(generationAdded = 25),
            source.copy(generationModified = 31),
            source.copy(dateModified = 101),
            source.copy(size = 8192),
        ).forEach { assertNull(decodeEditorDraft(saved, it, now)) }
    }

    @Test fun preservesNewestUndoAndRedoEntriesWithoutGrowingDraftUnbounded() {
        val stack = (1..20).map { adjusted.copy(straightenDeg = it / 2f) }
        val draft = EditorDraft(adjusted, stack, stack.reversed())
        val loaded = decodeEditorDraft(encodeEditorDraft(source, draft, now), source, now)
        assertEquals(stack.takeLast(EDITOR_DRAFT_HISTORY_LIMIT), loaded?.history)
        assertEquals(stack.reversed().takeLast(EDITOR_DRAFT_HISTORY_LIMIT), loaded?.redo)
    }

    @Test fun draftPayloadSeparatesInvalidSizeFromIoFailure() {
        val bytes = byteArrayOf(1, 2, 3)
        val complete = readEditorDraftPayload(ByteArrayInputStream(bytes), 3)
        assertTrue(complete is EditorDraftPayload.Complete)
        assertTrue((complete as EditorDraftPayload.Complete).bytes.contentEquals(bytes))
        assertEquals(EditorDraftPayload.InvalidSize, readEditorDraftPayload(ByteArrayInputStream(bytes), 0))
        assertEquals(EditorDraftPayload.Unavailable, readEditorDraftPayload(ByteArrayInputStream(bytes), 4))
        assertEquals(EditorDraftPayload.Unavailable, readEditorDraftPayload(ByteArrayInputStream(bytes), 2))
        val failed = object : InputStream() {
            override fun read(): Int = throw IOException("temporary read failure")
        }
        assertEquals(EditorDraftPayload.Unavailable, readEditorDraftPayload(failed, 3))
    }

    @Test fun rejectsCorruptedOrExpiredPayload() {
        val saved = encodeEditorDraft(source, EditorDraft(adjusted, emptyList(), emptyList()), now)
        val impossibleCrop = JSONObject(saved).also {
            it.getJSONObject("state").getJSONArray("crop").put(0, 0.9)
        }.toString()
        assertNull(decodeEditorDraft(impossibleCrop, source, now))
        assertNull(decodeEditorDraft(JSONObject(saved).put("version", 99).toString(), source, now))
        assertNull(decodeEditorDraft(saved, source, now + EDITOR_DRAFT_MAX_AGE_MS + 1))
        assertNull(decodeEditorDraft(saved.take(30), source, now))
        assertNull(decodeEditorDraft(" ".repeat(EDITOR_DRAFT_MAX_BYTES + 1), source, now))
    }
}
