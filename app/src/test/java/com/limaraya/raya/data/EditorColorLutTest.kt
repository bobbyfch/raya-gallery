package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class EditorColorLutTest {
    @Test fun exportRoundTripsTheEditorColorMapping() {
        val adj = EditAdjustments(exposure = .17f, warmth = -.08f, contrast = .12f, saturation = -.10f,
            colorGrade = ColorGrade(master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(110, 117), CurvePoint(255, 249)))))
        val first = EditorColorLuts.colored(adj)
        val bytes = ByteArrayOutputStream().also { first.writeTo(it) }.toByteArray()
        val opened = CubeLut.read(ByteArrayInputStream(bytes))
        val source = listOf(0xff20384f.toInt(), 0xffe4cba2.toInt(), 0xff627e54.toInt(), 0xfff2d84b.toInt())
        assertEquals(source.map { first.transformArgb(it) }, source.map { opened.transformArgb(it) })
        assertNotEquals(source, source.map { opened.transformArgb(it) })
        assertEquals(33, opened.size)
        // A mobile effect that depends on image position must not enter the file.
        assertSame(first, EditorColorLuts.colored(adj.copy(grain = .8f, halation = .6f, vignette = .5f, timestamp = true)))
    }

    @Test fun stockNoticeSurvivesCubeImportAndDoesNotClaimALicenseForManualEdits() {
        val assets = sequenceOf(java.io.File("src/main/assets"), java.io.File("app/src/main/assets"))
            .first { it.resolve("film-stock").isDirectory }
        FilmStockLuts.install { assets.resolve(it).readBytes() }
        val stock = EditAdjustments(filterId = "camera100-fl-01", filterIntensity = 1f)
        fun write(lut: CubeLut) = ByteArrayOutputStream().also { lut.writeTo(it) }.toByteArray()
        val exported = write(EditorColorLuts.colored(stock))
        val notice = exported.toString(Charsets.UTF_8)
        assertTrue(notice.contains("Pat David"))
        assertTrue(notice.contains("https://creativecommons.org/licenses/by-sa/4.0/"))
        val imported = CubeLut.read(exported.inputStream())
        assertEquals("FL-01", imported.sourceCode)
        assertTrue(write(imported).toString(Charsets.UTF_8).contains("RAYA-RAWTHERAPEE FL-01"))
        assertNull(CubeLut.read(write(EditorColorLuts.colored(EditAdjustments())).inputStream()).sourceCode)
        assertNull(CubeLut.read(write(EditorColorLuts.colored(stock.copy(filterIntensity = 0f))).inputStream()).sourceCode)
    }

    @Test fun installedLutSurvivesReloadAndItsIdIsNeverReused() {
        val directory = Files.createTempDirectory("raya-cube-test").toFile()
        try {
            ImportedLuts.install(directory)
            val lut = CubeLut.sample(size = 2) { source -> (source and 0xff00ffff.toInt()) or 0x00400000 }
            val data = ByteArrayOutputStream().also { lut.writeTo(it) }.toByteArray()
            val initial = ImportedLuts.add(data.inputStream())
            assertEquals("LU-01", FilmFilters.displayCode(initial.id))
            val pixel = 0xffa0a1a2.toInt()
            assertEquals(lut.transformArgb(pixel), ImportedLuts.cube(initial.id)?.transformArgb(pixel))
            ImportedLuts.install(directory)
            assertNotNull(FilmFilters.byId(initial.id))
            assertEquals(lut.transformArgb(pixel), ImportedLuts.cube(initial.id)?.transformArgb(pixel))
            assertEquals(pixel, EditorColorTransform(EditAdjustments(filterId = initial.id, filterIntensity = 0f)).transformArgb(pixel))
            assertNotEquals(pixel, EditorColorTransform(EditAdjustments(filterId = initial.id)).transformArgb(pixel))
            assertTrue(ImportedLuts.remove(initial.id))
            val replacement = ImportedLuts.add(data.inputStream())
            assertEquals("LU-01", FilmFilters.displayCode(replacement.id))
            assertNotEquals(initial.id, replacement.id)
            assertNull(FilmFilters.byId(initial.id))
        } finally {
            directory.deleteRecursively()
        }
    }
}
