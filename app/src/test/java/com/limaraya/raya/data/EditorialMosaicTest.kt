package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class EditorialMosaicTest {
    @Test fun allDensityAndOrientationPlansPreserveOrderAndFillTheirCompleteBlocks() {
        for (columns in 2..10) for (count in 1..90) {
            val shapes = MosaicShape.entries
            val blocks = planEditorialMosaic(5, 5 + count, columns, { i -> shapes[i % shapes.size] })
            assertEquals((5 until 5 + count).toList(),
                blocks.flatMap { block -> block.tiles.map { block.start + it.offset } })
            assertEquals(blocks, planEditorialMosaic(5, 5 + count, columns, { i -> shapes[i % shapes.size] }))
            for (block in blocks) {
                val cells = HashSet<Pair<Int,Int>>()
                for (tile in block.tiles) for (y in tile.row until tile.row + tile.rows)
                    for (x in tile.column until tile.column + tile.columns) {
                        assertTrue(x in 0 until block.tracks && y in 0 until block.rows)
                        assertTrue("overlap", cells.add(x to y))
                    }
                if (block.rows == 2) assertEquals(block.tracks * block.rows, cells.size)
                for (width in listOf(320, 360, 390, 720, 1080, 1200)) {
                    val geometry = mosaicGeometry(block, width, 3)
                    val rtl = mosaicGeometry(block, width, 3, true)
                    geometry.rects.forEachIndexed { i, rect ->
                        assertTrue(rect.x >= 0 && rect.x + rect.width <= width)
                        assertTrue(rect.y >= 0 && rect.y + rect.height <= geometry.height)
                        assertTrue(rect.contains(rect.x + rect.width / 2f, rect.y + rect.height / 2f))
                        assertEquals(width - rect.x - rect.width, rtl.rects[i].x)
                        geometry.rects.take(i).forEach { old ->
                            assertTrue(old.x + old.width <= rect.x || rect.x + rect.width <= old.x ||
                                old.y + old.height <= rect.y || rect.y + rect.height <= old.y)
                        }
                    }
                }
            }
        }
    }

    @Test fun heroHasInterlockingSmallTilesAndScreenshotsNeverBecomeHero() {
        val block = planEditorialMosaic(0, 3, 2, { MosaicShape.Standard }).single()
        assertEquals(2, block.rows)
        assertEquals(listOf(4,1,1), block.tiles.map { it.columns * it.rows })
        val shots = planEditorialMosaic(0, 7, 2, { MosaicShape.Ordinary })
        assertTrue(shots.all { b -> b.tiles.all { it.columns == 1 && it.rows == 1 } })
    }

    @Test fun originalAspectRowsPreserveOrderAndBoundExtremeImages() {
        val ratios = listOf(0.1f, 0.6f, 1f, 1.5f, 4f, Float.NaN, 0.9f, 2f)
        for (cols in 2..6) {
            val rows = planOriginalAspectRows(0, ratios.size, cols, { ratios[it] })
            assertEquals(ratios.indices.toList(), rows.flatMap { b -> b.tiles.map { b.start + it.offset } })
            for (row in rows) {
                val geo = mosaicGeometry(row, 360, 3)
                assertTrue(geo.height <= 360f / cols * 1.7f + 1)
                assertEquals(row.count, geo.rects.size)
                assertTrue(geo.rects.all { it.x >= 0 && it.x + it.width <= 360 && it.height > 0 })
                geo.rects.zipWithNext().forEach { (left, right) -> assertTrue(left.x + left.width <= right.x) }
            }
        }
    }
}
