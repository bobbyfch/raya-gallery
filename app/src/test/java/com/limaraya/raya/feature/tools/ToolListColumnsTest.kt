package com.limaraya.raya.feature.tools

import com.limaraya.raya.data.ToolEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ToolListColumnsTest {
    @Test fun rowsKeepExactOrderAndDoNotStretchLastRow() {
        val entries = listOf(ToolEntry.Collage, ToolEntry.LongScreenshot, ToolEntry.ExtractAudio)
        assertEquals(listOf(entries.take(2), entries.takeLast(1)), toolListRows(entries, 2))
        assertEquals(entries.map { listOf(it) }, toolListRows(entries, 1))
        assertEquals(emptyList<List<ToolEntry>>(), toolListRows(emptyList(), 2))
    }

    @Test fun phonesKeepOneUtilityRowColumn() {
        assertEquals(1, toolListColumns(320f, 1f))
        assertEquals(1, toolListColumns(390f, 1f))
        assertEquals(1, toolListColumns(390f, 1.2f))
        assertEquals(1, toolListColumns(679f, 1f))
    }

    @Test fun landscapeAndExpandedWindowsUseTwoRowColumns() {
        // 844x390 landscape: 84dp navigation rail leaves 760dp of content.
        assertEquals(2, toolListColumns(844f - 84f, 1f))
        assertEquals(2, toolListColumns(680f, 1f))
        assertEquals(2, toolListColumns(960f, 1f))
    }

    @Test fun largeTextReturnsToOneColumn() {
        assertEquals(1, toolListColumns(844f - 84f, 1.3f))
        assertEquals(1, toolListColumns(960f, 1.5f))
        assertEquals(2, toolListColumns(960f, 1.3f))
    }
}
