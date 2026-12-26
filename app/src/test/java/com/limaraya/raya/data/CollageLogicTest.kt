package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CollageLogicTest {
    @Test
    fun templatesHaveOneNonOverlappingSlotPerPhotoAndCoverTheCanvas() {
        for (count in 2..9) {
            val layouts = collageLayouts(count, CollageRatio.Square)
            assertTrue(layouts.isNotEmpty())
            assertEquals(layouts.size, layouts.map { it.id }.toSet().size)
            layouts.forEach { layout ->
                assertEquals(count, layout.cells.size)
                val area = layout.cells.sumOf { ((it.right - it.left) * (it.bottom - it.top)).toDouble() }
                assertTrue(abs(area - 1.0) < 0.00001)
                layout.cells.forEachIndexed { index, a ->
                    assertTrue(a.left >= 0f && a.top >= 0f && a.right <= 1f && a.bottom <= 1f)
                    for (b in layout.cells.drop(index + 1)) {
                        val horizontal = minOf(a.right, b.right) - maxOf(a.left, b.left)
                        val vertical = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
                        assertTrue(horizontal <= 0.00001f || vertical <= 0.00001f)
                    }
                }
            }
        }
    }

    @Test
    fun portraitAndLandscapePreserveRequestedOutputAndSafeCellBounds() {
        assertEquals(1636 to 2045, CollageRatio.Portrait.outputSize())
        assertEquals(1152 to 2048, CollageRatio.Story.outputSize())
        assertEquals(2048 to 1152, CollageRatio.Wide.outputSize())
        for (ratio in CollageRatio.entries) {
            val (width, height) = ratio.outputSize()
            for (layout in collageLayouts(9, ratio)) {
                for (box in collagePixelCells(layout, width, height, 4f)) {
                    assertTrue(box.left >= 0 && box.top >= 0 && box.right <= width && box.bottom <= height)
                    assertTrue(box.left < box.right && box.top < box.bottom)
                }
            }
        }
    }

    @Test
    fun fitKeepsTheWholePhotoInsideCellAndFillUsesCenteredSourceCrop() {
        assertEquals(
            CollagePhotoFrame(CollagePixelCell(0, 0, 4000, 2000), CollagePixelCell(0, 250, 1000, 750)),
            collagePhotoFrame(4000, 2000, 1000, 1000, true),
        )
        assertEquals(
            CollagePhotoFrame(CollagePixelCell(1000, 0, 3000, 2000), CollagePixelCell(0, 0, 1000, 1000)),
            collagePhotoFrame(4000, 2000, 1000, 1000, false),
        )
    }

    @Test
    fun portraitFitAndFillRemainBoundedForTinyCells() {
        for (fit in listOf(false, true)) {
            val frames = listOf(collagePhotoFrame(1, 8000, 1, 1, fit),
                collagePhotoFrame(8000, 1, 17, 31, fit), collagePhotoFrame(10, 15, 7, 9, fit))
            frames.forEach { frame ->
                assertTrue(frame.source.right > frame.source.left && frame.source.bottom > frame.source.top)
                assertTrue(frame.destination.right > frame.destination.left && frame.destination.bottom > frame.destination.top)
            }
        }
    }

    @Test
    fun swapOnlyChangesTwoValidSlots() {
        val photos = listOf("a", "b", "c", "d")
        assertEquals(listOf("d", "b", "c", "a"), swapCollageSlots(photos, 0, 3))
        assertEquals(photos, swapCollageSlots(photos, -1, 3))
        assertEquals(photos, swapCollageSlots(photos, 1, 1))
    }

    @Test
    fun editedCopyReplacesItsSlotKeepingCountAndOrder() {
        val photos = listOf("a", "b", "c")
        assertEquals(listOf("a", "b-edit", "c"), replaceCollageSlot(photos, "b", "b-edit"))
        assertEquals(photos, replaceCollageSlot(photos, "b", "b"))
        // A copy already in another slot swaps; never a duplicate that
        // would shrink the selection and change the layout.
        assertEquals(listOf("c", "b", "a"), replaceCollageSlot(photos, "a", "c"))
        assertEquals(null, replaceCollageSlot(photos, "gone", "b-edit"))
    }
}
