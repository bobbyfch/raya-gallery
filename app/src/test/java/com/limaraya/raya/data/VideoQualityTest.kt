package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class VideoQualityTest {
    @Test fun orientationAndBothDimensionsDetermineQuality() {
        for ((w,h,q) in listOf(Triple(7680,4320,VideoQuality.EightK), Triple(3840,2160,VideoQuality.FourK),
            Triple(1920,1080,VideoQuality.FHD), Triple(1280,720,VideoQuality.HD))) {
            assertEquals(q, videoQuality(true,w,h))
            assertEquals(q, videoQuality(true,h,w))
        }
        assertEquals(VideoQuality.FHD, videoQuality(true,3840,1080))
        assertEquals(VideoQuality.HD, videoQuality(true,1919,1079))
        assertNull(videoQuality(true,4000,719))
        assertNull(videoQuality(true,0,4320))
        assertNull(videoQuality(false,7680,4320))
    }
    @Test fun fourKSearchUsesLowerBoundAndCompactBadgeNeverInventsQuality() {
        assertTrue(videoQuality(true,2160,3840)!!.is4kOrGreater)
        assertTrue(videoQuality(true,7680,4320)!!.is4kOrGreater)
        assertFalse(videoQuality(true,3839,2160)!!.is4kOrGreater)
        assertFalse(videoQuality(true,3840,2159)!!.is4kOrGreater)
        assertEquals("4K", videoQualityBadge(true,2160,3840,true,false))
        assertNull(videoQualityBadge(true,2160,3840,false,false))
        assertNull(videoQualityBadge(true,2160,3840,true,true))
        assertNull(videoQualityBadge(false,2160,3840,true,false))
        assertNull(videoQualityBadge(true,0,0,true,false))
    }
}
