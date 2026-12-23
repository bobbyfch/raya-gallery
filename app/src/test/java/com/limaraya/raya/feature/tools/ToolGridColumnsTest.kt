package com.limaraya.raya.feature.tools

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolGridColumnsTest {
    @Test fun ordinaryPhonesKeepTwoColumns() {
        assertEquals(2, toolGridColumns(320f, 1f))
        assertEquals(2, toolGridColumns(390f, 1.2f))
        assertEquals(2, toolGridColumns(1000f, 2f))
    }
    @Test fun narrowAndLargeTextWindowsUseOneColumn() {
        assertEquals(1, toolGridColumns(320f, 2f))
        assertEquals(1, toolGridColumns(390f, 1.5f))
        assertEquals(1, toolGridColumns(280f, 1f))
    }
}
