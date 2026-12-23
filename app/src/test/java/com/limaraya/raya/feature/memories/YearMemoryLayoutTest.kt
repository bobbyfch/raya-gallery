package com.limaraya.raya.feature.memories

import org.junit.Assert.assertEquals
import org.junit.Test

class YearMemoryLayoutTest {
    @Test fun phonesRetainFourMonthsAndExpandedScreenUsesSix() {
        assertEquals(4, yearRecapColumns(288f, 1f))
        assertEquals(4, yearRecapColumns(358f, 1.2f))
        assertEquals(6, yearRecapColumns(720f, 1f))
    }

    @Test fun enlargedTextReflowsWithoutHidingAnyMonth() {
        assertEquals(3, yearRecapColumns(288f, 2f))
        assertEquals(4, yearRecapColumns(720f, 2f))
    }
}
