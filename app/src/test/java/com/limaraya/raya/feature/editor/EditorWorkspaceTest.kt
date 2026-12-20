package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorWorkspaceTest {
    @Test fun portraitKeepsThePreviewLargerAndMovesHistoryIntoOverflow() {
        val workspace = editorWorkspace(320f, 480f, 1.45f)
        assertFalse(workspace.sideBySide)
        assertFalse(workspace.inlineHistory)
        val controls = workspace.controlsHeight(402f)
        assertTrue(controls < 280f)
        assertEquals(166f, workspace.controlsHeight(166f), .01f)
    }

    @Test fun phoneLandscapeUsesAScrollableInspectorWithSpaceForTheImage() {
        val workspace = editorWorkspace(568f, 320f, 1.4f)
        assertTrue(workspace.sideBySide)
        assertTrue(workspace.inspectorWidth >= 258f)
        assertTrue(568f - workspace.inspectorWidth > 280f)
    }

    @Test fun largeDisplayBoundsTheInspectorWithoutGivingTheImageUnusedSpace() {
        val workspace = editorWorkspace(1400f, 950f, 1f)
        assertTrue(workspace.sideBySide)
        assertTrue(workspace.inlineHistory)
        assertEquals(408f, workspace.inspectorWidth, .01f)
    }
}
