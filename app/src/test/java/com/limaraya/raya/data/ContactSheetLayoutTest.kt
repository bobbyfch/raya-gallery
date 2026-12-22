package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactSheetLayoutTest {
    @Test fun allSupportedSheetsFitAndDoNotOverlap() {
        for (paper in ContactSheetPaper.entries)
            for (columns in 2..4)
                for (caption in ContactSheetCaption.entries)
                    for (count in 1..CONTACT_SHEET_LIMIT)
                        for (preview in listOf(false, true)) {
                            val sheet = contactSheetLayout(count, ContactSheetOptions(paper, columns, caption), preview)
                            assertEquals(count, sheet.cells.size)
                            val all = sheet.cells.flatMap { listOfNotNull(it.image, it.caption) }
                            for ((i, a) in all.withIndex()) {
                                assertTrue(a.left >= 0 && a.right <= sheet.width && a.top >= 0 && a.bottom <= sheet.height)
                                assertTrue(a.width > 0 && a.height > 0)
                                for (b in all.drop(i + 1)) {
                                    assertTrue(minOf(a.right, b.right) <= maxOf(a.left, b.left) ||
                                        minOf(a.bottom, b.bottom) <= maxOf(a.top, b.top))
                                }
                            }
                            if (caption == ContactSheetCaption.None) assertTrue(sheet.cells.all { it.caption == null })
                        }
    }

    @Test fun a4AndMemoryBoundsAreStable() {
        val portrait = contactSheetLayout(24, ContactSheetOptions())
        assertEquals(2100, portrait.width)
        assertEquals(2970, portrait.height)
        assertTrue(portrait.width.toLong() * portrait.height <= 6_300_000L)
        val noCaption = contactSheetLayout(1, ContactSheetOptions(caption = ContactSheetCaption.None))
        assertNull(noCaption.cells.single().caption)
        val preview = contactSheetLayout(1, ContactSheetOptions(), true)
        assertTrue(preview.width * preview.height <= 400_000)
    }

    @Test fun fitDoesNotCropAndCanAvoidUpscaling() {
        assertEquals(800 to 400, contactSheetFit(4000, 2000, 800, 800))
        assertEquals(400 to 800, contactSheetFit(2000, 4000, 800, 800))
        assertEquals(10 to 20, contactSheetFit(10, 20, 800, 800, upscale = false))
        assertEquals(800 to 1, contactSheetFit(Int.MAX_VALUE, 1, 800, 800))
    }

    @Test fun captionsAreOptionalAndNeverInventFilenames() {
        assertEquals("01", contactSheetLabel(0, null, ContactSheetCaption.Filename))
        assertEquals("02  ·  Name.jpg", contactSheetLabel(1, "Name.jpg", ContactSheetCaption.Both))
        assertEquals("A B.jpg", contactSheetLabel(0, "A\nB.jpg", ContactSheetCaption.Filename))
        assertEquals("", contactSheetLabel(0, "private.jpg", ContactSheetCaption.None))
    }

    @Test(expected = IllegalArgumentException::class)
    fun moreThanLimitIsRejected() {
        contactSheetLayout(CONTACT_SHEET_LIMIT + 1, ContactSheetOptions())
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptySelectionIsRejected() {
        contactSheetLayout(0, ContactSheetOptions())
    }
}
