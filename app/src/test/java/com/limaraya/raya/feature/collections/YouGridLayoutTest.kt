package com.limaraya.raya.feature.collections

import org.junit.Assert.assertEquals
import org.junit.Test

class YouGridLayoutTest {
    @Test fun phonesKeepTwoColumnsWideWindowsGainColumns() {
        for (width in listOf(288f, 328f, 360f, 516f)) {
            assertEquals(2, youGridColumns(width, 1f))
            assertEquals(2, youGridColumns(width, 1.25f))
        }
        // 844dp landscape (728dp usable) and tablet portrait: three
        // covers at ~220-240dp instead of two stretched to 360dp.
        assertEquals(3, youGridColumns(684f, 1f))
        assertEquals(3, youGridColumns(728f, 1f))
        assertEquals(3, youGridColumns(939f, 1f))
        // Tablet landscape under the 1080dp cap: four columns.
        assertEquals(4, youGridColumns(940f, 1f))
        assertEquals(4, youGridColumns(1048f, 1f))
    }

    @Test fun narrowWindowsAndLargeFontsHaveReadableFallback() {
        assertEquals(1, youGridColumns(269f, 1f))
        assertEquals(2, youGridColumns(270f, 1f))
        assertEquals(1, youGridColumns(328f, 1.45f))
        assertEquals(1, youGridColumns(479f, 2f))
        assertEquals(2, youGridColumns(480f, 2f))
        // Large text caps one step below the width allowance.
        assertEquals(3, youGridColumns(728f, 2f))
        assertEquals(3, youGridColumns(1048f, 2f))
    }
}
