package com.limaraya.raya.data

import java.util.Random
import org.junit.Assert.*
import org.junit.Test

class LongScreenshotLogicTest {
    @Test fun detectsDistinctOverlapAtCorrectPosition() {
        val w=24;val random=Random(7)
        val pixels=IntArray(w*136){random.nextInt(0x1000000)}
        val a=LongShotFrame(w,80,pixels.copyOfRange(0,w*80))
        val b=LongShotFrame(w,80,pixels.copyOfRange(w*56,w*136))
        assertEquals(LongShotMatch(300,true),findLongShotOverlap(a,b))
    }
    @Test fun blankAndUnrelatedScreenshotsKeepAllPixels() {
        val flat=LongShotFrame(24,80,IntArray(24*80){0xffffff})
        assertEquals(LongShotMatch(0,false),findLongShotOverlap(flat,flat))
        val random=Random(8)
        val a=LongShotFrame(24,80,IntArray(24*80){random.nextInt(0x1000000)})
        val b=LongShotFrame(24,80,IntArray(24*80){random.nextInt(0x1000000)})
        assertEquals(LongShotMatch(0,false),findLongShotOverlap(a,b))
    }
    @Test fun repeatingRowsAreAmbiguous() {
        val random=Random(9);val row=IntArray(24){random.nextInt(0x1000000)}
        val a=LongShotFrame(24,80,IntArray(24*80){row[it%24]})
        assertEquals(LongShotMatch(0,false),findLongShotOverlap(a,a))
    }
    @Test fun staleOverlapWorkCanStopBeforeScanningEveryCandidate() {
        val frame = LongShotFrame(96, 1000, IntArray(96 * 1000))
        var checks = 0
        var cancelled = false
        try {
            findLongShotOverlap(frame, frame) {
                if (++checks == 3) throw java.util.concurrent.CancellationException()
            }
        } catch (_: java.util.concurrent.CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertEquals(3, checks)
    }

    @Test fun outputUsesTrimAndOverlapWithContiguousSegments() {
        val sizes=List(2){LongShotSize(1000,2000)}
        val result=planLongShot(sizes,LongShotTrim(50,50),listOf(250))
        assertEquals(1000,result.width);assertEquals(3150,result.height)
        assertEquals(LongShotSegment(2000,100,1800,0),result.segments[0])
        assertEquals(LongShotSegment(2000,550,1350,1800),result.segments[1])
    }
    @Test fun largeInputsScaleDownWithoutDroppingSegments() {
        val sizes=List(12){LongShotSize(1440,11520)}
        for(preview in listOf(true,false)) {
            val result=planLongShot(sizes,LongShotTrim(),List(11){0},preview)
            assertEquals(12,result.segments.size);assertTrue(result.width<1440)
            assertTrue(result.height<=if(preview)4096 else LONG_SHOT_MAX_HEIGHT)
            assertTrue(result.width.toLong()*result.height<=if(preview)2_000_000L else LONG_SHOT_MAX_PIXELS)
            var y=0
            result.segments.forEach{assertEquals(y,it.destY);assertTrue(it.height>0 && it.sourceY+it.height<=it.fullHeight);y+=it.height}
            assertEquals(result.height,y)
        }
    }
}
