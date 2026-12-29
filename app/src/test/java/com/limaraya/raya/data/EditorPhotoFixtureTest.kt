package com.limaraya.raya.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test

/**
 * Optional offline color regression. Set RAYA_EDITOR_FIXTURES to a directory with
 * the eight public JPEGs below, saved as <id>.jpg at width 320 and quality 80.
 * Source https://images.unsplash.com/photo-<id>?w=320&q=80 (https://unsplash.com/license).
 * Run bash scripts/prepare-editor-fixtures.sh with the directory before the test.
 * No downloads during tests. This checks the color pass, not spatial effects or film fidelity.
 */
class EditorPhotoFixtureTest {
    @Test fun activeLooksProduceDistinctColorAcrossEightScenes() {
        val directory = System.getenv("RAYA_EDITOR_FIXTURES")
        assumeNotNull(directory)
        val scenes = listOf(
            "1517841905240-472988babdf9", // daylight portrait
            "1500648767791-00dcc994a43e", // studio portrait
            "1519608487953-e999c86e7455", // night
            "1534528741775-53994a69daeb", // mixed light
            "1470770841072-f978cf4d019e", // landscape
            "1487958449943-2429e8be8625", // architecture
            "1517248135467-4c7edcad34c4", // high contrast
            "1469474968028-56623f02e42e", // low contrast
        ).map { id ->
            val file = File(directory, "$id.rgb")
            check(file.length() == 64L * 64 * 3)
            file.inputStream().buffered().use { input ->
                val rgb = java.io.DataInputStream(input)
                IntArray(64 * 64) {
                    (0xff shl 24) or (rgb.readUnsignedByte() shl 16) or
                        (rgb.readUnsignedByte() shl 8) or rgb.readUnsignedByte()
                }
            }
        }
        val assets = sequenceOf(File("src/main/assets"), File("app/src/main/assets"))
            .first { it.resolve("film-stock").isDirectory }
        FilmStockLuts.install { assets.resolve(it).readBytes() }
        val fingerprints = mutableSetOf<List<Int>>()
        for (id in FilmFilters.activeAnalogIds) {
            val look = checkNotNull(FilmFilters.byId(id))
            val lut = EditorColorLuts.colored(lookPreviewAdjustments(look))
            val fingerprint = scenes.mapIndexed { index, input ->
                val output = IntArray(input.size) { lut.transformArgb(input[it]) }
                assertTrue("$id lost opacity in scene $index", output.all { it ushr 24 == 255 })
                assertTrue("$id collapsed in scene $index", output.toSet().size > 16)
                assertFalse("$id was a no-op in scene $index", input.contentEquals(output))
                output.contentHashCode()
            }
            assertTrue("$id duplicates a color transform across all scenes", fingerprints.add(fingerprint))
        }
        assertEquals(FilmFilters.activeAnalogIds.size, fingerprints.size)
    }
}
