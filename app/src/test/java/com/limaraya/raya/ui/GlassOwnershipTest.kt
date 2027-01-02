package com.limaraya.raya.ui

import com.limaraya.raya.ui.components.drawerOccludesGlass
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassOwnershipTest {
    @Test fun drawerOcclusionTracksActualGeometryAndTransition() {
        assertFalse(drawerOccludesGlass(640, -640f, true, true))
        assertFalse(drawerOccludesGlass(640, -639.8f, true, true))
        assertFalse(drawerOccludesGlass(0, Float.NaN, true, true))
        assertTrue(drawerOccludesGlass(640, -510f, true, true)) // partial drag
        assertTrue(drawerOccludesGlass(640, -640f, true, false)) // opening
        assertTrue(drawerOccludesGlass(640, -320f, false, true)) // closing
        assertTrue(drawerOccludesGlass(640, 0f, false, false))
    }
}
