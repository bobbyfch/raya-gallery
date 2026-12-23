package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorWorkspaceTest {
    @Test fun compactPortraitKeepsThePreviewAndActiveControlsReachable() {
        val workspace = editorWorkspace(320f, 480f, 2f)
        assertFalse(workspace.sideBySide)
        assertFalse(workspace.inlineHistory)
        assertTrue(workspace.iconOnlyExport)
        val controls = workspace.controlsHeight(402f)
        assertTrue(controls in 290f..320f)
        assertTrue(480f - 56f - controls >= 110f)
        assertEquals(166f, workspace.controlsHeight(166f), .01f)
    }

    @Test fun landscapeStillSplitsAfterAndroidSystemBarsReduceContentHeight() {
        val workspace = editorWorkspace(568f, 248f, 1f)
        assertTrue(workspace.sideBySide)
        assertTrue(workspace.shortLandscape)
        assertTrue(workspace.inspectorWidth >= 258f)
        assertTrue(568f - workspace.inspectorWidth >= 240f)
    }

    @Test fun landscapeAtLargeFontsDoesNotCollapseIntoPortraitStack() {
        val workspace = editorWorkspace(524f, 232f, 2f)
        assertTrue(workspace.sideBySide)
        assertTrue(workspace.shortLandscape)
        assertTrue(524f - workspace.inspectorWidth >= 188f)
    }

    @Test fun largeDisplayGivesInspectorEnoughSpaceWithoutConsumingCanvas() {
        val workspace = editorWorkspace(1400f, 950f, 1f)
        assertTrue(workspace.sideBySide)
        assertTrue(workspace.inlineHistory)
        assertTrue(workspace.spaciousInspector)
        assertEquals(520f, workspace.inspectorWidth, .01f)
    }

    @Test fun workspaceAnchorsKeepBothSurfacesAvailable() {
        val image = editorWorkspace(320f, 520f, 1f, EditorWorkspaceAnchor.Image).controlsHeight(324f)
        val balanced = editorWorkspace(320f, 520f, 1f).controlsHeight(324f)
        val tools = editorWorkspace(320f, 520f, 1f, EditorWorkspaceAnchor.Tools).controlsHeight(324f)
        assertTrue(image < balanced && balanced < tools)
        assertTrue(520f - 56f - tools >= 72f)
        val wideImage = editorWorkspace(900f, 620f, 1f, EditorWorkspaceAnchor.Image).inspectorWidth
        val wideTools = editorWorkspace(900f, 620f, 1f, EditorWorkspaceAnchor.Tools).inspectorWidth
        assertTrue(wideImage < wideTools)
    }

    @Test fun wideInspectorDividerSelectsTheClosestStableAnchor() {
        val width = 1280f
        val height = 720f
        val image = editorWorkspace(width, height, 1f, EditorWorkspaceAnchor.Image).inspectorWidth
        val tools = editorWorkspace(width, height, 1f, EditorWorkspaceAnchor.Tools).inspectorWidth
        assertTrue(image < tools)
        assertEquals(EditorWorkspaceAnchor.Image, editorInspectorAnchor(width, height, 1f, image + 2f))
        assertEquals(EditorWorkspaceAnchor.Tools, editorInspectorAnchor(width, height, 1f, tools - 2f))
    }

    @Test fun veryShortWindowNeverClaimsMoreSpaceThanIsAvailable() {
        val workspace = editorWorkspace(320f, 156f, 1f, EditorWorkspaceAnchor.Tools)
        val controls = workspace.controlsHeight(324f)
        assertTrue(controls in 0f..100f)
    }
}
