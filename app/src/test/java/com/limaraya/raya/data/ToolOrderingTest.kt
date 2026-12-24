package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolOrderingTest {
    @Test fun startsFromVisualOrderAndPreservesHiddenTool() {
        val visible = listOf(ToolEntry.PrivacyScan, ToolEntry.Cleanup, ToolEntry.Collage, ToolEntry.Compress, ToolEntry.OrganizeFolders)
        val moved = moveVisibleTool(visible, ToolEntry.entries, setOf(ToolEntry.PrivacyScan.name), ToolEntry.Collage, -1)
        assertEquals(listOf(ToolEntry.PrivacyScan, ToolEntry.Collage, ToolEntry.Cleanup, ToolEntry.Compress, ToolEntry.OrganizeFolders, ToolEntry.PasteTone, ToolEntry.BatchRename, ToolEntry.LongScreenshot, ToolEntry.ExtractAudio, ToolEntry.Redact, ToolEntry.Wallpaper), moved)
    }

    @Test fun cannotMoveAcrossPinBoundary() {
        val visible = listOf(ToolEntry.Cleanup, ToolEntry.Compress, ToolEntry.Collage)
        assertEquals(ToolEntry.entries, moveVisibleTool(visible, ToolEntry.entries, setOf(ToolEntry.Cleanup.name), ToolEntry.Compress, -1))
        assertEquals(ToolEntry.entries, moveVisibleTool(visible, ToolEntry.entries, emptySet(), ToolEntry.PasteTone, 1))
    }
}
