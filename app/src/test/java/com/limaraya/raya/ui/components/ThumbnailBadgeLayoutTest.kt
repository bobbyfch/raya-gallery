package com.limaraya.raya.ui.components

import com.limaraya.raya.data.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailBadgeLayoutTest {
    @Test fun durationUsesFullWidthAndSecondaryBadgeYields() {
        assertEquals(ThumbnailBadgePlacement.Inline, thumbnailBadgePlacement(94, 94, 28, 14, 55, 14, 3))
        assertEquals(ThumbnailBadgePlacement.Stack, thumbnailBadgePlacement(83, 83, 28, 14, 55, 14, 3))
        assertEquals(ThumbnailBadgePlacement.EndOnly, thumbnailBadgePlacement(56, 25, 28, 14, 55, 14, 3))
    }
    @Test fun hoursAreNeverConvertedToEllipsisOrCappedAtAnHour() {
        assertEquals("0:05", formatDuration(5_000))
        assertEquals("59:59", formatDuration(3_599_000))
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("23:59:59", formatDuration(86_399_000))
        assertEquals("24:00:00", formatDuration(86_400_000))
        assertEquals("25:00:00", formatDuration(90_000_000))
    }
}
