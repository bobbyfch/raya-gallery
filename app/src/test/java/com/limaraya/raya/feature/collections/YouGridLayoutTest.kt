package com.limaraya.raya.feature.collections

import org.junit.Assert.assertEquals
import org.junit.Test

class YouGridLayoutTest {
    @Test fun normalPhonesAndTabletsKeepTwoColumns() {
        for (width in listOf(288f, 328f, 360f, 748f)) {
            assertEquals(2, youGridColumns(width, 1f))
            assertEquals(2, youGridColumns(width, 1.25f))
        }
    }

    @Test fun narrowWindowsAndLargeFontsHaveReadableFallback() {
        assertEquals(1, youGridColumns(269f, 1f))
        assertEquals(2, youGridColumns(270f, 1f))
        assertEquals(1, youGridColumns(328f, 1.45f))
        assertEquals(1, youGridColumns(479f, 2f))
        assertEquals(2, youGridColumns(480f, 2f))
        assertEquals(2, youGridColumns(748f, 2f))
    }
}
