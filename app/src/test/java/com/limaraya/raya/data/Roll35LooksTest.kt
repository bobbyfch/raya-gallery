package com.limaraya.raya.data

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Roll35LooksTest {
    @Test fun hasFiveDistinctThreeLookChaptersAndStableIds() {
        val looks = roll35Looks()
        assertEquals(15, looks.size)
        assertEquals(15, looks.map { it.id }.toSet().size)
        assertEquals(15, looks.map { it.name }.toSet().size)
        assertEquals(Roll35Section.entries.flatMap { List(3) { _ -> it } }, looks.map { roll35Section(it.id) })
        assertEquals(Roll35Section.entries, roll35FeaturedIds.map { roll35Section(it) })
        assertTrue(looks.all { it.family == ROLL35_FAMILY && it.descriptionEn.isNotBlank() && it.descriptionId.isNotBlank() })
    }

    @Test fun matricesAreFiniteAndLeaveAlphaAlone() {
        for (look in roll35Looks()) {
            assertTrue(look.matrix.size == 20 && look.matrix.all(Float::isFinite))
            assertEquals(listOf(0f, 0f, 0f, 1f, 0f), look.matrix.takeLast(5))
            assertTrue(listOf(look.grain, look.vignette, look.fade).all { it in 0f..1f })
        }
    }

    @Test fun monoHasNoCastAndChannelFiltrationChangesTonalOrder() {
        val mono = roll35Looks().filter { roll35Section(it.id) == Roll35Section.Mono }
        for (look in mono) for (swatch in swatches) {
            val rgb = applyColorMatrix(look.matrix, swatch[0], swatch[1], swatch[2])
            assertTrue((rgb.maxOrNull()!! - rgb.minOrNull()!!) < 0.001f)
        }
        val redGlass = mono[1]
        val blueGlass = mono[2]
        fun red(look: FilmFilter) = applyColorMatrix(look.matrix, 205f, 55f, 50f)[0]
        fun blue(look: FilmFilter) = applyColorMatrix(look.matrix, 38f, 96f, 220f)[0]
        assertTrue(red(redGlass) > blue(redGlass) + 30f)
        assertTrue(blue(blueGlass) > red(blueGlass) + 30f)
    }

    @Test fun defaultPortraitRemainsNeutralAndSwatchesDistinguishAllLooks() {
        val looks = roll35Looks()
        val light = applyColorMatrix(looks.first().matrix, 220f, 220f, 220f)
        assertTrue((light.maxOrNull()!! - light.minOrNull()!!) <= 3f)
        for (skin in swatches.take(3)) {
            val shifted = applyColorMatrix(looks.first().matrix, skin[0], skin[1], skin[2])
            assertTrue(shifted[0] > shifted[1] && shifted[1] > shifted[2])
            assertTrue(shifted.zip(skin).all { (actual, original) -> abs(actual - original) <= 13f })
        }
        val palette = looks.map { look -> swatches.flatMap { applyColorMatrix(look.matrix, it[0], it[1], it[2]).toList() } }
        palette.forEachIndexed { index, left -> for (right in palette.drop(index + 1)) {
            assertTrue(left.zip(right).sumOf { (a, b) -> abs(a - b).toDouble() } / left.size > 3.0)
        } }
    }

    private val swatches = listOf(
        listOf(214f, 162f, 138f), listOf(164f, 111f, 81f), listOf(94f, 57f, 39f),
        listOf(36f, 103f, 208f), listOf(55f, 142f, 84f), listOf(199f, 40f, 86f),
        listOf(13f, 13f, 13f), listOf(127f, 127f, 127f), listOf(245f, 245f, 245f),
    )
}
