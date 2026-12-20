package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmLookRecipesTest {
    // Synthetic code values, not a calibrated colour chart or an image quality benchmark.
    private val samples = listOf(
        intArrayOf(22, 22, 22), intArrayOf(64, 64, 64), intArrayOf(128, 128, 128),
        intArrayOf(194, 194, 194), intArrayOf(234, 234, 234),
        intArrayOf(79, 53, 44), intArrayOf(120, 81, 62), intArrayOf(164, 112, 86),
        intArrayOf(201, 146, 114), intArrayOf(235, 190, 162),
        intArrayOf(182, 47, 63), intArrayOf(199, 102, 51), intArrayOf(215, 170, 43),
        intArrayOf(104, 126, 54), intArrayOf(52, 120, 88), intArrayOf(43, 127, 141),
        intArrayOf(51, 82, 163), intArrayOf(97, 68, 135), intArrayOf(163, 82, 129),
        intArrayOf(18, 39, 78), intArrayOf(240, 222, 184),
    )

    private fun render(matrix: FloatArray, sample: IntArray) =
        applyColorMatrix(matrix, sample[0].toFloat(), sample[1].toFloat(), sample[2].toFloat())

    private fun matrix(filter: FilmFilter) = colorMatrixFor(lookPreviewAdjustments(filter))

    /** Full effective render: simulation core + recipe tools + nonlinear grade. */
    private fun renderLook(filter: FilmFilter, sample: IntArray): FloatArray {
        val adj = lookPreviewAdjustments(filter)
        val rgb = render(colorMatrixFor(adj), sample)
        val packed = (0xff shl 24) or (rgb[0].toInt() shl 16) or
            (rgb[1].toInt() shl 8) or rgb[2].toInt()
        val graded = compileColorGrade(adj.colorGrade)?.applyArgb(packed) ?: packed
        return floatArrayOf(
            ((graded ushr 16) and 255).toFloat(),
            ((graded ushr 8) and 255).toFloat(),
            (graded and 255).toFloat(),
        )
    }

    private val originalLooks get() = FilmLookRecipes.families.keys.flatMap(FilmFilters::byFamily)
    private val cameraLooks get() = FilmFilters.cameraFamilies.flatMap(FilmFilters::byFamily)

    @Test
    fun catalogHasCuratedAndOriginalCollections() {
        assertEquals(10, FilmLookRecipes.families.size)
        assertTrue(FilmFilters.editorFamilies.none(FilmFilters::isLegacyFamily))
        assertTrue(FilmLookRecipes.families.keys.all { FilmFilters.byFamily(it).size >= 16 })
        assertEquals(261 + 15 + 6 + 60, FilmFilters.all.size)
        assertEquals(FilmFilters.all.size, FilmFilters.all.map { it.id }.toSet().size)
        val originals = (originalLooks + cameraLooks).map(FilmFilter::id).toSet()
        assertTrue(FilmFilters.curatedIds.size in 8..29)
        assertEquals(FilmFilters.curatedIds.size, FilmFilters.curatedIds.toSet().size)
        assertTrue(originals.containsAll(FilmFilters.curatedIds))
    }

    @Test
    fun originalRecipesAreNotIntensityVariants() {
        val looks = originalLooks
        val baseline = samples.flatMap { colour -> colour.map(Int::toFloat) }
        val signatures = looks.map { look ->
            val m = matrix(look)
            samples.flatMap { render(m, it).take(3) }.toFloatArray()
        }
        val shifts = signatures.map { signature ->
            FloatArray(signature.size) { signature[it] - baseline[it] }
        }
        val norms = shifts.map { sqrt(dot(it, it)) }
        for (i in looks.indices) {
            for (j in i + 1 until looks.size) {
                val distance = signatures[i].indices.sumOf {
                    val delta = (signatures[i][it] - signatures[j][it]).toDouble()
                    delta * delta
                } / signatures[i].size
                val cosine = dot(shifts[i], shifts[j]) / (norms[i] * norms[j])
                val label = "${looks[i].id} / ${looks[j].id}"
                assertTrue("$label is too close: RMS ${sqrt(distance)}", distance >= 4.1 * 4.1)
                assertTrue("$label may be the same look at another strength: $cosine", cosine < 0.995)
            }
        }
    }

    @Test
    fun cameraPacksKeepTheirOriginalCodesAndLocalizedCues() {
        assertEquals(
            listOf("iPhone-inspired", "Fuji-inspired", "Kodak-inspired", "Pocket CCD", "Instant & Flash",
                "Canon-inspired", "Nikon-inspired", "Sony-inspired", "Panasonic-inspired",
                "OM-inspired", "Pentax-inspired", "Sigma-inspired", "App Camera", ROLL35_FAMILY),
            FilmFilters.cameraFamilies,
        )
        assertEquals(41 + 15 + 60, cameraLooks.size)
        val phone = FilmFilters.byFamily("iPhone-inspired")
        assertEquals((1..18).map { "IP" + it.toString().padStart(2, '0') },
            phone.map { FilmFilters.displayCode(it.id) })
        assertEquals("FC01", FilmFilters.displayCode("fc-chrome"))
        assertEquals("KN01", FilmFilters.displayCode("kn-sunprint"))
        assertEquals("CC01", FilmFilters.displayCode("ccd-school"))
        assertEquals("IF01", FilmFilters.displayCode("if-direct"))
        assertEquals("FJ01", FilmFilters.displayCode("fujiyama-vivid"))
        assertTrue(cameraLooks.all {
            it.descriptionEn.isNotBlank() && it.descriptionId.isNotBlank() &&
                it.descriptionEn != it.descriptionId
        })
    }

    @Test
    fun cameraLooksAreNotClonesOfEachOtherOrExistingPresets() {
        val values = FilmFilters.all.associate { filter ->
            filter.id to samples.flatMap { renderLook(filter, it).take(3) }.toFloatArray()
        }
        val baseline = samples.flatMap { it.map(Int::toFloat) }
        for (newLook in cameraLooks) {
            val candidate = values.getValue(newLook.id)
            val candidateShift = FloatArray(candidate.size) { candidate[it] - baseline[it] }
            for (other in FilmFilters.all) {
                if (newLook.id == other.id || other.family in setOf("Leica reference", "Ricoh GR reference")) continue
                val ref = values.getValue(other.id)
                val distance = sqrt(candidate.indices.sumOf {
                    val delta = (candidate[it] - ref[it]).toDouble()
                    delta * delta
                } / candidate.size)
                assertTrue("${newLook.id} / ${other.id}: RMS $distance", distance >= 4.1)
                if (other.family in FilmFilters.cameraFamilies) {
                    val refShift = FloatArray(ref.size) { ref[it] - baseline[it] }
                    val cosine = dot(candidateShift, refShift) /
                        sqrt(dot(candidateShift, candidateShift) * dot(refShift, refShift))
                    assertTrue("${newLook.id} / ${other.id}: cosine $cosine", cosine < 0.985)
                }
            }
        }
    }

    private fun dot(a: FloatArray, b: FloatArray): Double =
        a.indices.sumOf { a[it].toDouble() * b[it] }

    @Test
    fun originalLooksRetainNeutralStepDetailAndAlpha() {
        for (look in originalLooks + cameraLooks) {
            val m = matrix(look)
            val ramp = (24..232 step 8).map { grey ->
                render(m, intArrayOf(grey, grey, grey))
            }
            ramp.zipWithNext().forEach { (low, high) ->
                (0..2).forEach { i ->
                    assertTrue("${look.id} channel $i reverses or clips the mid-ramp",
                        high[i] - low[i] > 0.1f)
                }
            }
            val alpha = m[15] * 110f + m[16] * 84f + m[17] * 72f + m[18] * 73f + m[19]
            assertEquals(look.id, 73f, alpha, 0.001f)
        }
    }

    @Test
    fun everydayAndPortraitDoNotReverseSkinTestSwatches() {
        val shades = samples.subList(5, 10)
        for (look in listOf("Everyday", "Portrait").flatMap(FilmFilters::byFamily)) {
            val m = matrix(look)
            for (input in shades) {
                val out = render(m, input)
                assertTrue(look.id, out[0] > out[1] && out[1] > out[2])
                assertTrue(look.id, (0..2).all { abs(out[it] - input[it]) <= 28f })
            }
        }
    }

    @Test
    fun monoChannelFiltersTreatRealColoursDifferently() {
        val red = intArrayOf(200, 30, 30)
        val blue = intArrayOf(30, 30, 200)
        val redFilter = matrix(checkNotNull(FilmFilters.byId("saring-merah")))
        val blueFilter = matrix(checkNotNull(FilmFilters.byId("saring-biru")))
        assertTrue(render(redFilter, red)[0] > render(redFilter, blue)[0] + 80f)
        assertTrue(render(blueFilter, blue)[0] > render(blueFilter, red)[0] + 40f)
        val neutral = render(matrix(checkNotNull(FilmFilters.byId("tinta-netral"))), red)
        assertEquals(neutral[0], neutral[1], 0.001f)
        assertEquals(neutral[1], neutral[2], 0.001f)
    }
    @Test fun displayCodesDoNotChangeStorageIdsOrCollide() {
        val codes = FilmFilters.all.map { FilmFilters.displayCode(it.id) }
        assertEquals(FilmFilters.all.size, codes.toSet().size)
        assertTrue(codes.all { it.matches(Regex("(?:[A-Z]{2}|R35)[0-9]{2}")) })
        assertEquals("R3501", FilmFilters.displayCode("r35-neg-paper"))
        assertEquals("R3515", FilmFilters.displayCode("r35-exp-broken"))
        assertEquals("LR01", FilmFilters.displayCode("utara-es"))
        assertEquals("EV01", FilmFilters.displayCode("siang-jujur"))
        assertEquals("BW01", FilmFilters.displayCode(FilmFilters.byFamily("Monochrome").first().id))
        assertEquals("00", FilmFilters.displayCode(null))
        assertEquals("utara-es", FilmFilters.byId("utara-es")?.id)
    }

}
