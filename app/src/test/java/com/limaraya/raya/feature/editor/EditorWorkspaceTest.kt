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
        // Fixed supporting pane (M3 large: 412dp), not a window fraction.
        assertEquals(412f, workspace.inspectorWidth, .01f)
    }

    @Test fun landscapePhonePanelLeavesMajorityForPhoto() {
        // 844×390dp landscape: content is ~334dp tall under the top bar.
        val workspace = editorWorkspace(844f, 334f, 1f)
        assertTrue(workspace.sideBySide)
        assertTrue(workspace.shortLandscape)
        assertEquals(337.6f, workspace.inspectorWidth, .01f)
        assertTrue(844f - workspace.inspectorWidth > workspace.inspectorWidth)
    }

    @Test fun tabletPortraitSplitsInsteadOfStretchingBottomPanel() {
        val workspace = editorWorkspace(800f, 1224f, 1f)
        assertTrue(workspace.sideBySide)
        assertFalse(workspace.shortLandscape)
        assertEquals(320f, workspace.inspectorWidth, .01f)
        assertTrue(800f - workspace.inspectorWidth >= 440f)
    }

    @Test fun tallPortraitAlwaysLeavesMajorityForPhoto() {
        val workspace = editorWorkspace(393f, 820f, 1f)
        val cap = workspace.controlsHeight(Float.POSITIVE_INFINITY)
        assertFalse(workspace.sideBySide)
        assertTrue(820f - 56f - cap > cap)
        assertTrue(cap >= 310f)
        // A short tool can request only its content height; no user-selected
        // tools-first anchor can override this.
        assertEquals(176f, workspace.controlsHeight(176f), .01f)
    }

    @Test fun enlargedTextGetsMoreInspectorRoomWithoutLosingPhoto() {
        val normal = editorWorkspace(393f, 820f, 1f).controlsHeight(Float.POSITIVE_INFINITY)
        val large = editorWorkspace(393f, 820f, 2f).controlsHeight(Float.POSITIVE_INFINITY)
        assertTrue(large > normal)
        assertTrue(820f - 56f - large >= 200f)
    }

    @Test fun veryShortWindowNeverClaimsMoreSpaceThanIsAvailable() {
        val workspace = editorWorkspace(320f, 156f, 1f)
        val controls = workspace.controlsHeight(324f)
        assertTrue(controls in 0f..100f)
    }
}
