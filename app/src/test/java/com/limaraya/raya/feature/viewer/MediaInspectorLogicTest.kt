package com.limaraya.raya.feature.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaInspectorLogicTest {
    @Test fun pendingLabelSurvivesDirectSaveWithoutPressingAdd() {
        assertEquals("film, garden, evening", inspectorLabelText("film, garden", " evening "))
    }

    @Test fun existingLabelOrderIsPreservedAndDuplicatesAreNotAdded() {
        assertEquals(listOf("A", "b"), inspectorLabels("A, b, A"))
        assertEquals("Sarah, Keira", inspectorLabelText("Sarah", "sarah, Keira", ignoreCase = true))
        assertEquals("A, a", inspectorLabelText("A", "a"))
    }

    @Test fun limitsPreserveExistingLabelsAndDiscardEmptyInput() {
        val full = (1..32).joinToString(", ") { "tag$it" }
        assertEquals(full, inspectorLabelText(full, "new"))
        assertEquals("a", inspectorLabelText("a", " , "))
        assertEquals(64, inspectorLabels("x".repeat(80)).single().length)
    }
}
