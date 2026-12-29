package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RayaAboutBuildLabelTest {
    @Test fun stableLabels() {
        assertEquals("Stable · v1.0", rayaAboutBuildLabel("1.0"))
        assertEquals("Stable · v1.0.1", rayaAboutBuildLabel("1.0.1"))
        assertNull(rayaAboutBuildLabel("1.0-debug"))
    }
}
