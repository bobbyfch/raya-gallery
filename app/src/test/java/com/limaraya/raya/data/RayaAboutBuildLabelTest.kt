package com.limaraya.raya.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RayaAboutBuildLabelTest {
    @Test fun nightlyOmitsBaseVersionAndShortensRevision() {
        assertEquals("Nightly · 20 Dec 2026 · 8f33678",
            rayaAboutBuildLabel("0.5.0-nightly.20261220+8f3367867e95c", Locale.US))
    }

    @Test fun stableAndMalformedNightlyHaveDistinctLabels() {
        assertEquals("Stable · v0.5.0", rayaAboutBuildLabel("0.5.0", Locale.US))
        assertEquals("Nightly", rayaAboutBuildLabel("0.5.0-nightly.20260231+8f33678", Locale.US))
        assertNull(rayaAboutBuildLabel("", Locale.US))
    }
}
