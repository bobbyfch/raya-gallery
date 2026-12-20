package com.limaraya.raya.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EditorLogicTest {

    private fun assertCropEquals(expected: NormalizedCrop, actual: NormalizedCrop) {
        assertEquals(expected.left, actual.left, 0.0001f)
        assertEquals(expected.top, actual.top, 0.0001f)
        assertEquals(expected.right, actual.right, 0.0001f)
        assertEquals(expected.bottom, actual.bottom, 0.0001f)
    }


    private val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    /** Ukuran kejenuhan sederhana: selisih kanal terbesar dan terkecil. */
    private fun saturationSpread(rgb: FloatArray): Float =
        maxOf(rgb[0], rgb[1], rgb[2]) - minOf(rgb[0], rgb[1], rgb[2])

    // --- Identitas & intensitas ---

    @Test
    fun noAdjustmentsNoFilterIsExactIdentity() {
        assertArrayEquals(identity, colorMatrixFor(EditAdjustments()), 0f)
    }

    @Test
    fun zeroIntensityIsExactIdentityForEveryFilter() {
        for (filter in FilmFilters.all) {
            val matrix = colorMatrixFor(
                EditAdjustments(filterId = filter.id, filterIntensity = 0f),
            )
            assertArrayEquals("intensitas 0 untuk ${filter.id}", identity, matrix, 0f)
        }
    }

    @Test
    fun unknownFilterIdBehavesLikeNoFilter() {
        assertNull(FilmFilters.byId(null))
        assertNull(FilmFilters.byId("tidak-ada"))
        assertArrayEquals(
            identity,
            colorMatrixFor(EditAdjustments(filterId = "tidak-ada")),
            0f,
        )
    }

    @Test
    fun halfIntensityIsBetweenIdentityAndFullFilter() {
        val color = floatArrayOf(170f, 110f, 70f)
        val full = applyColorMatrix(
            colorMatrixFor(EditAdjustments(filterId = "fujiyama-vivid", filterIntensity = 1f)),
            color[0], color[1], color[2],
        )
        val half = applyColorMatrix(
            colorMatrixFor(EditAdjustments(filterId = "fujiyama-vivid", filterIntensity = 0.5f)),
            color[0], color[1], color[2],
        )
        // Setengah intensitas: kejenuhan di antara warna asal dan filter penuh.
        assertTrue(saturationSpread(half) > saturationSpread(color))
        assertTrue(saturationSpread(half) < saturationSpread(full))
    }

    // --- Filter mono & vivid ---

    @Test
    fun monoFiltersProduceEqualRgb() {
        val colors = listOf(
            floatArrayOf(255f, 0f, 0f),
            floatArrayOf(10f, 200f, 90f),
            floatArrayOf(30f, 60f, 220f),
            floatArrayOf(128f, 128f, 128f),
            floatArrayOf(0f, 0f, 0f),
            floatArrayOf(255f, 255f, 255f),
            floatArrayOf(201f, 154f, 121f),
        )
        for (id in listOf("fujiyama-mono", "leika-mono")) {
            val matrix = colorMatrixFor(EditAdjustments(filterId = id))
            // Baris RGB matriks mono harus identik.
            for (col in 0 until 5) {
                assertEquals("$id kolom $col R=G", matrix[col], matrix[5 + col], 0.00001f)
                assertEquals("$id kolom $col G=B", matrix[5 + col], matrix[10 + col], 0.00001f)
            }
            for (color in colors) {
                val out = applyColorMatrix(matrix, color[0], color[1], color[2])
                assertEquals("$id R=G untuk ${color.contentToString()}", out[0], out[1], 0.001f)
                assertEquals("$id G=B untuk ${color.contentToString()}", out[1], out[2], 0.001f)
            }
        }
    }

    @Test
    fun vividFiltersRaiseSaturation() {
        val color = floatArrayOf(170f, 110f, 70f)
        val baseSpread = saturationSpread(color)
        for (id in listOf("fujiyama-vivid", "kodok-vivid")) {
            val out = applyColorMatrix(
                colorMatrixFor(EditAdjustments(filterId = id)),
                color[0], color[1], color[2],
            )
            assertTrue(
                "$id harus menaikkan saturasi: $baseSpread -> ${saturationSpread(out)}",
                saturationSpread(out) > baseSpread + 5f,
            )
        }
        // Penyesuaian saturasi manual juga.
        val manual = applyColorMatrix(
            colorMatrixFor(EditAdjustments(saturation = 0.6f)),
            color[0], color[1], color[2],
        )
        assertTrue(saturationSpread(manual) > baseSpread)
        // Saturasi -1 = monokrom.
        val mono = applyColorMatrix(
            colorMatrixFor(EditAdjustments(saturation = -1f)),
            color[0], color[1], color[2],
        )
        assertEquals(mono[0], mono[1], 0.001f)
        assertEquals(mono[1], mono[2], 0.001f)
    }

    // --- Penyesuaian manual ---

    @Test
    fun brightnessIsMonotonic() {
        val steps = listOf(-1f, -0.5f, 0f, 0.5f, 1f)
        val values = steps.map { b ->
            applyColorMatrix(colorMatrixFor(EditAdjustments(brightness = b)), 128f, 128f, 128f)[0]
        }
        for (i in 1 until values.size) {
            assertTrue(
                "brightness ${steps[i - 1]} -> ${steps[i]} harus naik: $values",
                values[i] > values[i - 1],
            )
        }
        // Titik tengah netral tetap di tempatnya.
        assertEquals(128f, values[2], 0.001f)
    }

    @Test
    fun warmthRaisesRedAndLowersBlue() {
        val warm = applyColorMatrix(
            colorMatrixFor(EditAdjustments(warmth = 1f)), 128f, 128f, 128f,
        )
        val cold = applyColorMatrix(
            colorMatrixFor(EditAdjustments(warmth = -1f)), 128f, 128f, 128f,
        )
        assertTrue(warm[0] > 128f && warm[2] < 128f)
        assertTrue(cold[0] < 128f && cold[2] > 128f)
    }

    @Test
    fun shadowsLiftDarkMoreThanBright() {
        val matrix = colorMatrixFor(EditAdjustments(shadows = 1f))
        val dark = applyColorMatrix(matrix, 20f, 20f, 20f)[0]
        val bright = applyColorMatrix(matrix, 230f, 230f, 230f)[0]
        assertTrue("bayangan gelap terangkat banyak", dark - 20f > 20f)
        assertTrue("highlight hampir diam", abs(bright - 230f) < 10f)
        // Shadows negatif memperdalam hitam.
        val deepened = applyColorMatrix(
            colorMatrixFor(EditAdjustments(shadows = -1f)), 40f, 40f, 40f,
        )[0]
        assertTrue(deepened < 40f)
    }

    @Test
    fun highlightsMoveBrightMoreThanDark() {
        val matrix = colorMatrixFor(EditAdjustments(highlights = 1f))
        val dark = applyColorMatrix(matrix, 20f, 20f, 20f)[0]
        val bright = applyColorMatrix(matrix, 200f, 200f, 200f)[0]
        assertTrue(bright - 200f > dark - 20f)
        assertTrue("hitam berjangkar", abs(dark - 20f) < 10f)
        // Highlights negatif meredam highlight.
        val recovered = applyColorMatrix(
            colorMatrixFor(EditAdjustments(highlights = -1f)), 240f, 240f, 240f,
        )[0]
        assertTrue(recovered < 240f)
    }

    @Test
    fun fadeLiftsBlackAndLowersWhite() {
        val matrix = colorMatrixFor(EditAdjustments(fade = 1f))
        val black = applyColorMatrix(matrix, 0f, 0f, 0f)[0]
        val white = applyColorMatrix(matrix, 255f, 255f, 255f)[0]
        assertTrue("hitam terangkat oleh fade: $black", black > 20f)
        assertTrue("putih turun oleh fade: $white", white < 240f)
    }

    @Test
    fun spatialAdjustmentsDoNotTouchMatrix() {
        // Sharpness/vignette/grain urusan renderer, bukan matriks warna.
        assertArrayEquals(
            identity,
            colorMatrixFor(EditAdjustments(sharpness = 1f, vignette = 1f, grain = 1f)),
            0f,
        )
    }

    // --- Ketahanan input ekstrem ---

    @Test
    fun extremeInputsNeverExplodeOrProduceNaN() {
        val extremes = listOf(-10f, -1f, 0f, 1f, 10f, Float.NaN, Float.POSITIVE_INFINITY)
        val corners = listOf(
            floatArrayOf(0f, 0f, 0f),
            floatArrayOf(255f, 255f, 255f),
            floatArrayOf(255f, 0f, 128f),
            floatArrayOf(0f, 255f, 0f),
        )
        for (filter in FilmFilters.all) {
            for (v in extremes) {
                val matrix = colorMatrixFor(
                    EditAdjustments(
                        brightness = v, contrast = v, saturation = v,
                        warmth = v, tint = v, highlights = v, shadows = v,
                        sharpness = v, vignette = v, grain = v, fade = v,
                        filterId = filter.id, filterIntensity = v,
                    ),
                )
                assertEquals(20, matrix.size)
                for (i in matrix.indices) {
                    assertTrue(
                        "${filter.id} v=$v elemen $i tidak finite: ${matrix[i]}",
                        matrix[i].isFinite(),
                    )
                }
                // Koefisien dan offset ter-clamp sesuai janji API.
                for (row in 0 until 3) {
                    for (col in 0 until 3) {
                        assertTrue(abs(matrix[row * 5 + col]) <= 3f)
                    }
                    assertTrue(abs(matrix[row * 5 + 4]) <= 255f)
                }
                // Alpha selalu identitas.
                assertArrayEquals(
                    floatArrayOf(0f, 0f, 0f, 1f, 0f),
                    matrix.copyOfRange(15, 20),
                    0f,
                )
                for (corner in corners) {
                    val out = applyColorMatrix(matrix, corner[0], corner[1], corner[2])
                    for (channel in out) {
                        assertTrue(channel.isFinite())
                        assertTrue(channel in 0f..255f)
                    }
                }
            }
        }
    }

    @Test
    fun applyColorMatrixClampsAndSanitizes() {
        val boosted = colorMatrixFor(EditAdjustments(brightness = 1f, contrast = 1f))
        val out = applyColorMatrix(boosted, 250f, 250f, 250f)
        assertTrue(out.all { it in 0f..255f })
        val nanOut = applyColorMatrix(identity, Float.NaN, 100f, Float.POSITIVE_INFINITY)
        assertTrue(nanOut.all { it.isFinite() && it in 0f..255f })
        assertEquals(100f, nanOut[1], 0.001f)
    }

    // --- Katalog filter ---

    @Test
    fun filterCatalogIsWellFormed() {
        val expectedFamilies = setOf(
            "Fujiyama", "Leika", "Kodok", "Limaraya",
            "Agpa", "Ilpord", "Sinestill", "Polaris",
        )
        assertTrue(
            "keluarga filter yang hilang: ${expectedFamilies - FilmFilters.families.toSet()}",
            FilmFilters.families.containsAll(expectedFamilies),
        )
        val ids = FilmFilters.all.map { it.id }
        assertEquals("id harus unik", ids.size, ids.toSet().size)
        for (filter in FilmFilters.all) {
            assertEquals("${filter.id} matriks 20 elemen", 20, filter.matrix.size)
            assertTrue(filter.matrix.all { it.isFinite() })
            assertTrue("${filter.id} grain 0..1", filter.grain in 0f..1f)
            assertTrue("${filter.id} vignette 0..1", filter.vignette in 0f..1f)
            assertTrue("${filter.id} fade 0..1", filter.fade in 0f..1f)
            assertTrue(filter.name.isNotBlank())
            assertTrue(filter.family.isNotBlank())
            if (RayaCameraCatalog.byId(filter.id) == null) {
                assertTrue(filter.descriptionEn.isNotBlank())
                assertTrue(filter.descriptionId.isNotBlank())
            }
            // Alpha identitas dan kolom alpha nol di matriks filter mentah.
            assertArrayEquals(
                floatArrayOf(0f, 0f, 0f, 1f, 0f),
                filter.matrix.copyOfRange(15, 20),
                0f,
            )
            assertEquals(0f, filter.matrix[3], 0f)
            assertEquals(0f, filter.matrix[8], 0f)
            assertEquals(0f, filter.matrix[13], 0f)
            assertNotNull(FilmFilters.byId(filter.id))
        }
        // Keluarga dan filter yang dijanjikan ada.
        for (id in listOf(
            "fujiyama-vivid", "fujiyama-soft", "fujiyama-chrome", "fujiyama-mono",
            "leika-cinema", "leika-mono",
            "kodok-portrait", "kodok-gold", "kodok-vivid",
            "senja", "hujan", "arsip",
            "fj-5", "lk-3", "kd-4", "ag-1", "il-1", "ss-1", "po-1", "lm-1",
        )) {
            assertNotNull("filter $id harus ada", FilmFilters.byId(id))
        }
    }

    @Test
    fun filmFilterEqualsUsesMatrixContent() {
        val original = FilmFilters.byId("senja")!!
        val copy = original.copy(matrix = original.matrix.copyOf())
        assertEquals(original, copy)
        assertEquals(original.hashCode(), copy.hashCode())
        val tweaked = original.copy(
            matrix = original.matrix.copyOf().also { it[0] += 0.1f },
        )
        assertTrue(original != tweaked)
    }

    // --- Crop ---

    @Test
    fun centeredCropNullTargetIsFullFrame() {
        assertEquals(NormalizedCrop(0f, 0f, 1f, 1f), centeredCropForAspect(4f / 3f, null))
        assertEquals(NormalizedCrop(0f, 0f, 1f, 1f), centeredCropForAspect(0f, 1f))
        assertEquals(NormalizedCrop(0f, 0f, 1f, 1f), centeredCropForAspect(1f, Float.NaN))
        // Aspek target sama dengan gambar = penuh.
        val same = centeredCropForAspect(16f / 9f, 16f / 9f)
        assertEquals(1f, same.width, 0.001f)
        assertEquals(1f, same.height, 0.001f)
    }

    @Test
    fun centeredCropHasCorrectAspectAndStaysInBounds() {
        // Gambar 4:3 dipotong kotak: lebar ternormalisasi 0,75, tinggi penuh.
        val square = centeredCropForAspect(4f / 3f, 1f)
        assertEquals(0.75f, square.width, 0.001f)
        assertEquals(1f, square.height, 0.001f)
        assertEquals(0.125f, square.left, 0.001f)
        assertEquals(0.875f, square.right, 0.001f)

        // Gambar potret 3:4 dipotong 16:9: lebar penuh, tinggi menyusut.
        val wide = centeredCropForAspect(3f / 4f, 16f / 9f)
        assertEquals(1f, wide.width, 0.001f)
        assertEquals((3f / 4f) / (16f / 9f), wide.height, 0.001f)
        assertEquals(0.5f, (wide.top + wide.bottom) / 2f, 0.001f)

        // Aspek piksel hasil crop harus sama dengan target untuk banyak kasus.
        val cases = listOf(
            4f / 3f to 1f,
            3f / 4f to 16f / 9f,
            16f / 9f to 4f / 5f,
            1f to 3f / 2f,
            3f / 2f to 9f / 16f,
        )
        for ((imageAspect, targetAspect) in cases) {
            val crop = centeredCropForAspect(imageAspect, targetAspect)
            val pixelAspect = crop.width / crop.height * imageAspect
            assertEquals(
                "aspek $imageAspect -> $targetAspect",
                targetAspect, pixelAspect, 0.001f,
            )
            assertTrue(crop.left >= 0f && crop.top >= 0f)
            assertTrue(crop.right <= 1f && crop.bottom <= 1f)
            assertTrue(crop.width > 0f && crop.height > 0f)
            // Selalu menyentuh minimal satu pasang tepi (crop terbesar).
            assertTrue(crop.width == 1f || crop.height == 1f)
        }
    }

    @Test
    fun clampCropKeepsInsideBoundsWithMinSize() {
        // Sudah valid: tidak berubah.
        val valid = NormalizedCrop(0.2f, 0.2f, 0.8f, 0.9f)
        assertCropEquals(valid, clampCrop(valid))

        // Keluar batas: digeser masuk, ukuran dipertahankan.
        val shifted = clampCrop(NormalizedCrop(-0.3f, 0.7f, 0.2f, 1.4f))
        assertEquals(0f, shifted.left, 0.001f)
        assertEquals(0.5f, shifted.width, 0.001f)
        assertEquals(1f, shifted.bottom, 0.001f)
        assertEquals(0.7f, shifted.height, 0.001f)

        // Terlalu kecil: diperbesar ke minSize di sekitar pusatnya.
        val tiny = clampCrop(NormalizedCrop(0.49f, 0.49f, 0.51f, 0.51f), minSize = 0.2f)
        assertEquals(0.2f, tiny.width, 0.001f)
        assertEquals(0.2f, tiny.height, 0.001f)
        assertEquals(0.5f, (tiny.left + tiny.right) / 2f, 0.001f)

        // Terbalik dan NaN: tetap hasil yang masuk akal di dalam batas.
        val messy = clampCrop(NormalizedCrop(0.9f, Float.NaN, 0.1f, 0.3f))
        assertTrue(messy.left >= 0f && messy.top >= 0f)
        assertTrue(messy.right <= 1f && messy.bottom <= 1f)
        assertTrue(messy.width >= 0.1f && messy.height >= 0.1f)

        // Lebih besar dari gambar: menjadi penuh.
        val huge = clampCrop(NormalizedCrop(-1f, -1f, 2f, 2f))
        assertEquals(NormalizedCrop(0f, 0f, 1f, 1f), huge)
    }

    @Test
    fun legacyFilterIdsRemainDiscoverable() {
        val legacyFamilies = listOf("Fujiyama", "Leika", "Kodok", "Limaraya", "Agpa", "Ilpord", "Sinestill", "Polaris")
        assertEquals(legacyFamilies, FilmFilters.families.filter(FilmFilters::isLegacyFamily))
        val legacyIds = listOf(
            "fujiyama-vivid", "fujiyama-soft", "fujiyama-chrome", "fujiyama-mono",
            "leika-cinema", "leika-mono", "kodok-portrait", "kodok-gold", "kodok-vivid",
            "senja", "hujan", "arsip",
        ) + (5..10).map { "fj-$it" } + (3..8).map { "lk-$it" } + (4..9).map { "kd-$it" } +
            listOf("ag", "il", "ss", "po", "lm").flatMap { prefix -> (1..6).map { "$prefix-$it" } }
        assertEquals(60, legacyIds.size)
        assertEquals(legacyIds.toSet(), legacyFamilies.flatMap(FilmFilters::byFamily).map { it.id }.toSet())
    }

    @Test
    fun `intensitas nol semua filter identitas`() {
        for (filter in FilmFilters.all) {
            val m = colorMatrixFor(
                EditAdjustments(filterId = filter.id, filterIntensity = 0f),
            )
            val out = applyColorMatrix(m, 120f, 80f, 200f)
            assertEquals(filter.id, 120f, out[0], 0.01f)
            assertEquals(filter.id, 80f, out[1], 0.01f)
            assertEquals(filter.id, 200f, out[2], 0.01f)
        }
    }

    @Test
    fun `filter mono menghasilkan abu`() {
        val m = colorMatrixFor(EditAdjustments(filterId = "il-1", filterIntensity = 1f))
        val out = applyColorMatrix(m, 200f, 40f, 90f)
        assertEquals(out[0], out[1], 0.01f)
        assertEquals(out[1], out[2], 0.01f)
    }
}
