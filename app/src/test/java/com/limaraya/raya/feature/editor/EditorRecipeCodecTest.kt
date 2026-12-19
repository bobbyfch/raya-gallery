package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.BandGrade
import com.limaraya.raya.data.ColorGrade
import com.limaraya.raya.data.CurvePoint
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.GradeBand
import com.limaraya.raya.data.GradeCurve
import com.limaraya.raya.data.GradeWheel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class EditorRecipeCodecTest {
    @Test fun roundsTripColorFilmAndIntentionalZeroGrain() {
        val adj = EditAdjustments(grainOverride = 0f, grainSize = 0.7f, lightLeak = 0.21f,
            lightLeakSide = -0.5f, exposure = 0.4f, timestamp = true, timestampText = "26.12.19",
            colorGrade = ColorGrade(GradeWheel(120f, 0.3f), bands = mapOf(GradeBand.Blue to BandGrade(12f, .24f, -.1f)),
                master = GradeCurve(listOf(CurvePoint(128, 144)))))
        val restored = decodeEditorRecipes(encodeEditorRecipes(listOf(EditorRecipe("Test look", adj))))!!.single()
        assertEquals(adj.copy(timestamp = false, timestampText = null), restored.adjustments)
        assertFalse(restored.adjustments.timestamp)
    }

    @Test fun limitAndInvalidFilesAreExplicit() {
        val rows = (1..32).map { EditorRecipe("Look $it", EditAdjustments()) }
        assertEquals(24, decodeEditorRecipes(encodeEditorRecipes(rows))?.size)
        assertNull(decodeEditorRecipes("""{"version":2,"recipes":[]}"""))
        assertNull(recipeName("one\ntwo"))
        assertEquals("Neat", recipeName(" Neat "))
    }
}
