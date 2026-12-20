package com.limaraya.raya.data

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorGradeTest {
    @Test
    fun draggingClampsBetweenNeighborsAndKeepsEndpointInputFixed() {
        val base = GradeCurve().withPoint(40, 44).withPoint(80, 93).withPoint(120, 145)
        val moved = base.movePoint(80, 255, 170)
        assertEquals(listOf(0, 40, 119, 120, 255), moved.canonicalPoints().map { it.input })
        assertEquals(170, colorGradeCurveLut(moved)[119])
        assertEquals(20, colorGradeCurveLut(moved.movePoint(0, 90, 20))[0])
        assertEquals(255, colorGradeCurveLut(moved.movePoint(255, 90, 20).removePoint(255))[255])
    }

    @Test
    fun removingPointAndResettingOneChannelPreservesOtherChannels() {
        val red = GradeCurve().withPoint(72, 120)
        val blue = GradeCurve().withPoint(180, 140)
        val grade = ColorGrade(red = red, blue = blue)
        assertEquals(GradeCurve(), red.removePoint(72))
        assertEquals(blue, grade.copy(red = GradeCurve()).blue)
        assertEquals(72, colorGradeCurveLut(red.removePoint(72))[72])
    }

    @Test
    fun neutralDefaultsAndIrrelevantHueAreFastPaths() {
        assertTrue(ColorGrade().isIdentity)
        assertNull(compileColorGrade(ColorGrade()))
        assertNull(compileColorGrade(ColorGrade(
            shadows = GradeWheel(120f, 0f),
            red = GradeCurve(listOf(CurvePoint(20, 20))),
            bands = mapOf(GradeBand.Blue to BandGrade(Float.NaN, -0f, Float.POSITIVE_INFINITY)),
        )))
        assertEquals(emptyMap<GradeBand, BandGrade>(), ColorGrade(
            bands = mapOf(GradeBand.Red to BandGrade(30f)),
        ).withBand(GradeBand.Red, BandGrade()).bands)
    }

    @Test
    fun curveClampsInputsIsOrderedAndDoesNotOvershoot() {
        val curve = GradeCurve(listOf(
            CurvePoint(255, 219), CurvePoint(100, 180), CurvePoint(15, 15),
            CurvePoint(0, -5), CurvePoint(500, 240), CurvePoint(210, 201),
        ))
        val lut = colorGradeCurveLut(curve)
        assertEquals(256, lut.size)
        assertEquals(0, lut[0])
        assertEquals(15, lut[15])
        assertEquals(180, lut[100])
        assertEquals(201, lut[210])
        assertEquals(240, lut[255])
        assertTrue((1..255).all { lut[it] >= lut[it - 1] })
        val reversal = colorGradeCurveLut(GradeCurve(listOf(CurvePoint(64, 200), CurvePoint(192, 40))))
        assertTrue((64..192).all { reversal[it] in 40..200 })
        assertTrue((65..192).all { reversal[it] <= reversal[it - 1] })
        val adjusted = curve.withPoint(100, 130).withPoint(100, 140)
        assertEquals(1, adjusted.points.count { it.input == 100 })
        assertEquals(140, colorGradeCurveLut(adjusted)[100])
    }

    @Test
    fun masterThenChannelCurvesPreserveAlphaAndLimitRowLength() {
        val pipeline = requireNotNull(compileColorGrade(ColorGrade(
            master = GradeCurve(listOf(CurvePoint(0, 32), CurvePoint(255, 224))),
            red = GradeCurve(listOf(CurvePoint(0, 255), CurvePoint(255, 0))),
        )))
        val above = argb(117, 0, 0, 0)
        val transparent = argb(0, 100, 50, 30)
        val trailing = argb(255, 20, 20, 20)
        val row = intArrayOf(above, transparent, trailing)
        pipeline.applyRow(row, count = 2)
        assertEquals(argb(117, 223, 32, 32), row[0])
        assertEquals(transparent, row[1])
        assertEquals(trailing, row[2])
    }

    @Test
    fun wheelsOperateOnTheirTonalRangeWithWrappedHueAndLimitedClipping() {
        val cool = requireNotNull(compileColorGrade(ColorGrade(shadows = GradeWheel(-140f, 2f))))
        val sameHue = requireNotNull(compileColorGrade(ColorGrade(shadows = GradeWheel(220f, 1f))))
        val dark = argb(92, 51, 51, 51)
        val bright = argb(255, 221, 221, 221)
        val result = cool.applyArgb(dark)
        assertEquals(92, result ushr 24)
        assertEquals(sameHue.applyArgb(dark), result)
        assertTrue((result and 255) > (result ushr 16 and 255))
        assertTrue(abs(luma(result) - luma(dark)) < 1.1)
        assertEquals(bright, cool.applyArgb(bright))
        assertEquals(-0x1000000, cool.applyArgb(-0x1000000))
        val mids = requireNotNull(compileColorGrade(ColorGrade(midtones = GradeWheel(270f, 1f))))
        val lights = requireNotNull(compileColorGrade(ColorGrade(highlights = GradeWheel(45f, 1f))))
        assertTrue(mids.applyArgb(argb(255, 127, 127, 127)) != argb(255, 127, 127, 127))
        assertTrue(lights.applyArgb(bright) != bright)
        assertEquals(dark, lights.applyArgb(dark))
        assertEquals(-1, lights.applyArgb(-1))
    }

    @Test
    fun bandHueSaturationAndLightnessAreLocalToIntendedColors() {
        val red = argb(255, 255, 0, 0)
        val green = argb(255, 0, 255, 0)
        val neutral = argb(84, 104, 104, 104)
        val rotate = requireNotNull(compileColorGrade(
            ColorGrade().withBand(GradeBand.Red, BandGrade(hueShift = 120f)),
        ))
        assertEquals(green, rotate.applyArgb(red))
        assertEquals(green, rotate.applyArgb(green))
        assertEquals(neutral, rotate.applyArgb(neutral))
        val desaturate = requireNotNull(compileColorGrade(
            ColorGrade().withBand(GradeBand.Red, BandGrade(saturation = -1f)),
        ))
        assertEquals(argb(255, 128, 128, 128), desaturate.applyArgb(red))
        val light = requireNotNull(compileColorGrade(
            ColorGrade().withBand(GradeBand.Red, BandGrade(lightness = 1f)),
        ))
        assertEquals(-1, light.applyArgb(red))
        val a = rotate.applyArgb(argb(255, 255, 3, 0))
        val b = rotate.applyArgb(argb(255, 255, 0, 3))
        assertTrue(abs((a and 255) - (b and 255)) <= 8)
    }

    private fun argb(alpha: Int, r: Int, g: Int, b: Int): Int =
        (alpha shl 24) or (r shl 16) or (g shl 8) or b

    private fun luma(pixel: Int): Double =
        0.2126 * (pixel ushr 16 and 255) + 0.7152 * (pixel ushr 8 and 255) + 0.0722 * (pixel and 255)
}
