package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorPrecisionTest {
    @Test fun localizedSignedExactInputUsesDisplayUnits() {
        assertEquals(-.42f, editorPrecisionValue("-42", 100f, -1f..1f)!!, .0001f)
        assertEquals(.25f, editorPrecisionValue("0,25", 1f, -1f..1f)!!, .0001f)
        assertEquals(.5f, editorPrecisionValue("7.5", 15f, -1f..1f)!!, .0001f)
        assertEquals(180f, editorPrecisionValue("180", 1f, -180f..180f)!!, .0001f)
    }

    @Test fun exactInputRejectsInvalidAndOutOfRangeInsteadOfClamping() {
        assertNull(editorPrecisionValue("101", 100f, -1f..1f))
        assertNull(editorPrecisionValue("NaN", 1f, -1f..1f))
        assertNull(editorPrecisionValue("text", 1f, -1f..1f))
        assertNull(editorPrecisionValue("45", 0f, -1f..1f))
    }

    @Test fun sliderOnlySnapsInSmallNeutralNeighborhood() {
        assertEquals(0f, editorNeutralSnap(.01f, -1f..1f, 0f), .0001f)
        assertEquals(.02f, editorNeutralSnap(.02f, -1f..1f, 0f), .0001f)
        assertEquals(.5f, editorNeutralSnap(.497f, 0f..1f, .5f), .0001f)
        assertEquals(15f, editorNeutralSnap(15f, -180f..180f, 0f), .0001f)
    }
}
