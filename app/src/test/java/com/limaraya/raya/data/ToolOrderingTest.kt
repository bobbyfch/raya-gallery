package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolOrderingTest {
    @Test fun startsFromVisualOrderAndPreservesHiddenTool() {
        val visible = listOf(ToolEntry.PrivacyScan, ToolEntry.Cleanup, ToolEntry.Collage, ToolEntry.Compress, ToolEntry.OrganizeFolders)
        val moved = moveVisibleTool(visible, ToolEntry.entries, setOf(ToolEntry.PrivacyScan.name), ToolEntry.Collage, -1)
        assertEquals(listOf(ToolEntry.PrivacyScan, ToolEntry.Collage, ToolEntry.Cleanup, ToolEntry.Compress, ToolEntry.OrganizeFolders, ToolEntry.PasteTone, ToolEntry.BatchRename, ToolEntry.LongScreenshot, ToolEntry.ExtractAudio, ToolEntry.Redact, ToolEntry.Wallpaper, ToolEntry.Story, ToolEntry.Memories, ToolEntry.Vault), moved)
    }

    @Test fun cannotMoveAcrossPinBoundary() {
        val visible = listOf(ToolEntry.Cleanup, ToolEntry.Compress, ToolEntry.Collage)
        assertEquals(ToolEntry.entries, moveVisibleTool(visible, ToolEntry.entries, setOf(ToolEntry.Cleanup.name), ToolEntry.Compress, -1))
        assertEquals(ToolEntry.entries, moveVisibleTool(visible, ToolEntry.entries, emptySet(), ToolEntry.PasteTone, 1))
    }

    @Test fun legacyOrderRetainsKnownIdsAndAddsNewToolsExactlyOnce() {
        val order = decodeToolOrder("Cleanup,Collage,Collage,OldTool,PasteTone")
        assertEquals(listOf(ToolEntry.Cleanup, ToolEntry.Collage, ToolEntry.PasteTone), order.take(3))
        assertEquals(ToolEntry.entries.toSet(), order.toSet())
        assertEquals(ToolEntry.entries.size, order.size)
        assertEquals(ToolEntry.Vault, order.last())
    }

    @Test fun categorySortPinsFirstAndKeepsHiddenTonePreference() {
        val pins = setOf(ToolEntry.Compress.name, ToolEntry.PasteTone.name)
        val hidden = visibleTools(false, pins, ToolEntry.entries, ToolSort.Category, emptyMap())
        assertEquals(ToolEntry.Compress, hidden.first())
        assertEquals(false, ToolEntry.PasteTone in hidden)
        assertEquals(ToolEntry.entries.size - 1, hidden.size)
        val shown = visibleTools(true, pins, ToolEntry.entries, ToolSort.Category, emptyMap())
        assertEquals(setOf(ToolEntry.Compress, ToolEntry.PasteTone), shown.take(2).toSet())
        assertEquals(ToolEntry.entries.size, shown.size)
        assertEquals(ToolGroup.Optimize, shown[2].group)
    }

    @Test fun frequentAndManualRemainStableAndDoNotDuplicateTools() {
        val frequent = visibleTools(true, emptySet(), ToolEntry.entries, ToolSort.Frequent,
            mapOf(ToolEntry.Story to 12, ToolEntry.Cleanup to 8))
        assertEquals(listOf(ToolEntry.Story, ToolEntry.Cleanup), frequent.take(2))
        val manual = visibleTools(true, emptySet(), listOf(ToolEntry.Wallpaper, ToolEntry.Story),
            ToolSort.Manual, emptyMap())
        assertEquals(listOf(ToolEntry.Wallpaper, ToolEntry.Story), manual.take(2))
        assertEquals(ToolEntry.entries.size, manual.size)
    }
}
