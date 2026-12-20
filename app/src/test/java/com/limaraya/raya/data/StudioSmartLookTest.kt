package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class StudioSmartLookTest {
    @Test fun keepsOriginalWhenTheOnlyChoicesAreInvisibleOrDamaging() {
        val photo = IntArray(24 * 24) { i -> gray(72 + i % 83) }
        val output = rerankStudioLooks(studioSample(photo, 24), listOf(
            StudioTransformCandidate("unchanged") { { it } },
            StudioTransformCandidate("clip") { { gray(255) } },
        ))
        assertTrue(output.isEmpty())
    }

    @Test fun selectsAUsefulIntensityAndAvoidsDuplicateLooks() {
        val photo = IntArray(24 * 24) { i -> gray(39 + i % 55) }
        val output = rerankStudioLooks(studioSample(photo, 24), listOf(
            lift("favorite"),
            lift("same-output"),
        ), limit = 7)
        assertEquals(listOf("favorite"), output.map { it.filterId })
        assertEquals(.55f, output.single().strength, .0001f)
        assertEquals(SmartLookReason.OpenShadows, output.single().reason)
    }

    @Test fun rejectsNewClippingConcentratedInOneZone() {
        val photo = IntArray(24 * 24) { i ->
            if (i / 24 < 8 && i % 24 < 8) gray(235) else gray(70 + i % 60)
        }
        val localized = StudioTransformCandidate("local-clip") { factor ->
            { value -> if ((value and 255) > 200) (gray(235) or 0x00ff0000)
                else gray((value and 255) + (factor * 17).roundToInt()) }
        }
        val output = rerankStudioLooks(studioSample(photo, 24), listOf(localized, lift("fine")))
        assertEquals(listOf("fine"), output.map { it.filterId })
    }

    @Test fun doesNotTreatTransparentBackgroundAsPictureAndPollsCancellation() {
        val photo = IntArray(24 * 24) { i -> if (i % 2 == 0) 0 else gray(80 + i % 71) }
        val sample = studioSample(photo, 24)
        assertEquals(288, sample.size)
        assertTrue(sample.all { it.rgb ushr 24 == 255 && it.zone in 0..8 })
        var checks = 0
        rerankStudioLooks(sample, listOf(lift("one"))) { checks++ }
        assertEquals(3, checks)
    }

    @Test fun colorPhotoDoesNotDefaultToMonochrome() {
        val photo = IntArray(24 * 24) { i ->
            val shade = 45 + i % 80
            0xff000000.toInt() or ((shade + 24) shl 16) or ((shade + 12) shl 8) or shade
        }
        val sample = studioSample(photo, 24)
        val mono = StudioTransformCandidate("mono", monochrome = true) { { gray((it and 255) + 15) } }
        assertTrue(rerankStudioLooks(sample, listOf(mono)).isEmpty())
        val color = StudioTransformCandidate("color") { strength ->
            { pixel ->
                val delta = (strength * 19).roundToInt()
                pixel + ((delta shl 16) or (delta shl 8) or delta)
            }
        }
        assertEquals("color", rerankStudioLooks(sample, listOf(mono, color)).first().filterId)
    }

    @Test fun ambiguousLowKeyPhotoDoesNotDefaultToAWash() {
        val photo = IntArray(24 * 24) { i -> gray(24 + i % 95) }
        val sample = studioSample(photo, 24)
        val washed = lift("wash").copy(liftsLowContrast = true)
        assertTrue(rerankStudioLooks(sample, listOf(washed)).isEmpty())
        assertEquals("restrained", rerankStudioLooks(sample, listOf(washed, lift("restrained"))).first().filterId)
    }

    private fun lift(id: String) = StudioTransformCandidate(id) { factor ->
        { value -> gray(((value and 255) + (factor * 17).roundToInt()).coerceAtMost(255)) }
    }

    private fun gray(level: Int) = (0xff shl 24) or (level shl 16) or (level shl 8) or level
}
