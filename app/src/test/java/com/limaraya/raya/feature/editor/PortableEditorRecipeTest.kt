package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.BandGrade
import com.limaraya.raya.data.ColorGrade
import com.limaraya.raya.data.CurvePoint
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.GradeBand
import com.limaraya.raya.data.GradeCurve
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class PortableEditorRecipeTest {
    private fun sample() = EditorRecipe(
        "Été + [rain]",
        EditAdjustments(filterId = "fujiyama-vivid", brightness = -.2f, grainOverride = 0f,
            lightLeak = .24f, lightLeakSide = -.5f, timestamp = true, timestampText = "PRIVATE DATE",
            colorGrade = ColorGrade(bands = mapOf(GradeBand.Blue to BandGrade(18f, .2f, -.1f)),
                master = GradeCurve(listOf(CurvePoint(30, 24), CurvePoint(100, 144))))),
    )

    private fun bytes() = requireNotNull(encodePortableEditorRecipe(sample()))
    private fun payload() = JSONObject(bytes().toString(Charsets.UTF_8))
    private fun check(data: JSONObject) = decodePortableEditorRecipe(data.toString().toByteArray(Charsets.UTF_8))
    private fun reject(data: JSONObject, reason: RecipeImportFailure = RecipeImportFailure.Invalid) =
        assertEquals(RecipeImportResult.Rejected(reason), check(data))

    @Test fun colorOnlyRoundTripIncludesNameAndBuiltInFilter() {
        val encoded = bytes()
        val result = readPortableEditorRecipe(ByteArrayInputStream(encoded)) as RecipeImportResult.Accepted
        val expected = sample().let { it.copy(adjustments = it.adjustments.copy(timestamp = false, timestampText = null)) }
        assertEquals(expected, result.recipe)
        assertFalse(encoded.toString(Charsets.UTF_8).contains("PRIVATE DATE"))
        assertFalse(encoded.toString(Charsets.UTF_8).contains("timestamp"))
        assertTrue(encoded.size < PORTABLE_RECIPE_MAX_BYTES)
    }

    @Test fun rejectUnrecognizedVersionAndForeignKind() {
        reject(payload().put("version", 2))
        reject(payload().put("version", "1"))
        reject(payload().put("format", "raya-other"))
        assertEquals(RecipeImportResult.Rejected(RecipeImportFailure.Invalid),
            decodePortableEditorRecipe(encodeEditorRecipes(listOf(sample())).toByteArray()))
        reject(payload().put("name", "bad\nname"))
        reject(payload().put("imageUri", "content://private"))
    }

    @Test fun strictValidationRejectsMissingAndOutOfRangeFields() {
        val bad = payload()
        bad.getJSONObject("look").getJSONArray("v").put(9, -1)
        reject(bad)
        val missing = payload()
        missing.getJSONObject("look").remove("filter")
        reject(missing)
        val malformed = payload()
        malformed.getJSONObject("look").getJSONObject("grade").getJSONArray("master").put(0, "bad")
        reject(malformed)
        val stringNumber = payload()
        stringNumber.getJSONObject("look").getJSONArray("v").put(0, "0.2")
        reject(stringNumber)
    }

    @Test fun neverSilentlyDropDeviceLocalOrMissingLook() {
        val unknown = payload()
        unknown.getJSONObject("look").put("filter", "unknown-future-look")
        reject(unknown, RecipeImportFailure.UnavailableLook)
        unknown.getJSONObject("look").put("filter", "import-lu-01-abcdef")
        reject(unknown, RecipeImportFailure.UnavailableLook)
        assertNull(encodePortableEditorRecipe(EditorRecipe("Private LUT", EditAdjustments(filterId = "import-lu-01-abcdef"))))
    }

    @Test fun cappedStreamAndMalformedDocumentsNeverBecomeRecipes() {
        val tooBig = ByteArray(PORTABLE_RECIPE_MAX_BYTES + 1)
        assertEquals(RecipeImportResult.Rejected(RecipeImportFailure.TooLarge),
            readPortableEditorRecipe(ByteArrayInputStream(tooBig)))
        val invalid = RecipeImportResult.Rejected(RecipeImportFailure.Invalid)
        assertEquals(invalid, decodePortableEditorRecipe(ByteArray(0)))
        assertEquals(invalid, decodePortableEditorRecipe(bytes() + byteArrayOf(0, 65)))
        assertEquals(invalid, decodePortableEditorRecipe(bytes() + "{}".toByteArray()))
        assertEquals(invalid, decodePortableEditorRecipe(byteArrayOf(0xc3.toByte(), 0x28)))
        assertEquals(invalid, decodePortableEditorRecipe(("[".repeat(500) + "]".repeat(500)).toByteArray()))
    }

    @Test fun exportFilenameDoesNotUseUntrustedPaths() {
        assertEquals("Raya-City-light.json", portableRecipeFileName("../City light"))
        assertEquals("Raya-Recipe.json", portableRecipeFileName("✨"))
    }
}
