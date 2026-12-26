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

    @Test fun rhythmVariesHeroPositionSizeAndRowHeight() {
        val aspects = listOf(1.8f, 0.75f, 1f, 1.3f, 0.6f, 1.1f, 0.9f, 1.6f)
        val blocks = planEditorialMosaic(0, 80, 4,
            { i -> mosaicShape((aspects[i % aspects.size] * 1000).toInt(), 1000, false) },
            aspectAt = { i -> aspects[i % aspects.size] })
        val heroes = blocks.flatMap { it.tiles }.filter { it.columns * it.rows > 1 }
        assertTrue("heroes exist", heroes.isNotEmpty())
        assertTrue("hero x varies: ${heroes.map { it.column }.toSet()}",
            heroes.map { it.column }.toSet().size >= 3)
        assertTrue("hero spans vary: ${heroes.map { it.columns to it.rows }.toSet()}",
            heroes.map { it.columns to it.rows }.toSet().size >= 3)
        assertTrue("quiet and grand rows exist: ${blocks.map { it.rows }.toSet()}",
            blocks.map { it.rows }.toSet().containsAll(listOf(1, 2, 3)))
        // No hero stacks directly under the previous block's hero.
        for ((prev, next) in blocks.zipWithNext()) {
            val prevHero = prev.tiles.firstOrNull { it.columns * it.rows > 1 }
            val nextHero = next.tiles.firstOrNull { it.columns * it.rows > 1 }
            if (prevHero != null && nextHero != null &&
                prevHero.row + prevHero.rows == prev.rows && nextHero.row == 0
            ) {
                assertTrue(
                    "hero stacked at x=${nextHero.column}",
                    nextHero.column > prevHero.column + prevHero.columns - 1 ||
                        prevHero.column > nextHero.column + nextHero.columns - 1,
                )
            }
        }
    }

    @Test fun differentGroupsOpenOnDifferentPhrases() {
        val signatures = (0..60 step 3).map { start ->
            val blocks = planEditorialMosaic(start, start + 30, 4, { MosaicShape.Standard })
            blocks.take(3).map { block ->
                val hero = block.tiles.firstOrNull { it.columns * it.rows > 1 }
                Triple(block.rows, hero?.column, hero?.let { it.columns to it.rows })
            }
        }.toSet()
        assertTrue("group phrases vary: $signatures", signatures.size >= 3)
    }

    @Test fun heroSpanFollowsPhotoAspect() {
        val wideFirst = planEditorialMosaic(0, 20, 4,
            { i -> if (i == 0) MosaicShape.Wide else MosaicShape.Standard },
            aspectAt = { i -> if (i == 0) 1.8f else 1f })
        val wideHero = wideFirst.first().tiles.first { it.columns * it.rows > 1 }
        assertEquals(0, wideHero.offset)
        assertTrue("wide hero is wider than tall", wideHero.columns > wideHero.rows)

        val tallFirst = planEditorialMosaic(0, 20, 4,
            { i -> if (i == 0) MosaicShape.Tall else MosaicShape.Standard },
            aspectAt = { i -> if (i == 0) 0.6f else 1f })
        val tallHero = tallFirst.first().tiles.first { it.columns * it.rows > 1 }
        assertEquals(0, tallHero.offset)
        assertTrue("tall hero is taller than wide", tallHero.rows > tallHero.columns)
    }

    @Test fun smallGroupsAreNotForcedIntoHeroes() {
        for (count in 1..4) {
            val blocks = planEditorialMosaic(0, count, 4, { MosaicShape.Standard })
            assertTrue(blocks.all { b -> b.tiles.all { it.columns == 1 && it.rows == 1 } })
            assertEquals(count, blocks.sumOf { it.count })
        }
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
