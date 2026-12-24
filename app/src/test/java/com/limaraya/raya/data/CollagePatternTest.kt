package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollagePatternTest {
    @Test fun photoBoothUsesOneFullWidthSlotPerPhotoAndRoundTrips() {
        for (count in 2..4) {
            val layout = collagePhotoBoothLayout(count)!!
            assertEquals(count, layout.cells.size)
            assertTrue(layout.cells.all { it.left == 0f && it.right == 1f })
            val cells = collagePixelCells(layout, 682, 2046, 3f, 6f)
            assertEquals(41, cells.first().left)
            assertEquals(2005, cells.last().bottom)
            assertTrue(cells.zipWithNext().all { (a, b) -> a.bottom < b.top })
            val recipe = CollageRecipe(count, CollageRatio.Booth, layout.id, 3f, "white",
                CollagePattern.Washi, outerGap = 6f)
            assertEquals(recipe, decodeCollageRecipe(encodeCollageRecipe(recipe), count))
        }
        assertNull(collagePhotoBoothLayout(1))
        assertNull(collagePhotoBoothLayout(5))
    }

    @Test fun repeatUnitTracksTheShortSideInPreviewAndExport() {
        for (ratio in CollageRatio.entries) {
            val (w, h) = ratio.outputSize()
            for (scale in listOf(.5f, 1f, 2f)) {
                assertEquals(
                    collagePatternTileEdge(w / 4f, h / 4f, scale) * 4f,
                    collagePatternTileEdge(w.toFloat(), h.toFloat(), scale), .001f,
                )
            }
        }
        assertEquals(collagePatternTileEdge(100f, 200f, 1f), collagePatternTileEdge(100f, 200f, Float.NaN), .001f)
        assertEquals(collagePatternTileEdge(100f, 200f, 2f), collagePatternTileEdge(100f, 200f, 99f), .001f)
    }

    @Test fun independentMarginLeavesInsideGapAndLegacyDefaultIntact() {
        val pair = CollageLayout("pair", listOf(
            CollageCell(0f, 0f, .5f, 1f),
            CollageCell(.5f, 0f, 1f, 1f),
        ))
        val before = collagePixelCells(pair, 1000, 1000, 2f)
        val margin = collagePixelCells(pair, 1000, 1000, 2f, 6f)
        assertEquals(before, collagePixelCells(pair, 1000, 1000, 2f, 2f))
        assertEquals(20, margin[1].left - margin[0].right)
        assertEquals(60, margin[0].left)
        assertEquals(940, margin[1].right)
        assertTrue(margin.all { it.top == 60 && it.bottom == 940 })
        val insideOnly = collagePixelCells(pair, 1000, 1000, 2f, 0f)
        assertEquals(0, insideOnly.first().left)
        assertEquals(1000, insideOnly.last().right)
        assertEquals(20, insideOnly[1].left - insideOnly[0].right)
    }

    @Test fun builtInRecipeDoesNotStoreImageIdentityAndOldRecipeStaysCompatible() {
        val id = collageLayouts(2, CollageRatio.Square).first().id
        val old = "1|2|Square|$id|2.0|white"
        val oldRecipe = decodeCollageRecipe(old, 2)!!
        assertEquals(old, encodeCollageRecipe(oldRecipe))
        assertNull(oldRecipe.outerGap)
        assertNull(oldRecipe.pattern)
        val marginOnly = oldRecipe.copy(outerGap = 3f)
        assertEquals(marginOnly, decodeCollageRecipe(encodeCollageRecipe(marginOnly), 2))
        for (pattern in CollagePattern.entries) for (repeat in CollageRepeat.entries) {
            val recipe = oldRecipe.copy(pattern = pattern, patternScale = .75f, repeat = repeat, outerGap = 6f)
            val encoded = encodeCollageRecipe(recipe)
            assertEquals(recipe, decodeCollageRecipe(encoded, 2))
            assertFalse(encoded.contains("content://"))
            assertNull(decodeCollageRecipe(encoded.replace("|${pattern.id}|", "|content://provider/image/1|"), 2))
            assertNull(decodeCollageRecipe(encoded.replace("|0.75|", "|Infinity|"), 2))
        }
    }
}
