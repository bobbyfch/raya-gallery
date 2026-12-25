package com.limaraya.raya.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReportTest {
    @Test fun reportCarriesVersionsAndRedactsMediaPaths() {
        val error = IllegalStateException(
            "gagal buka content://media/external/images/media/123 " +
                "di /storage/emulated/0/DCIM/rahasia.jpg",
        )
        val text = formatCrashReport(
            timeIso = "2026-12-25T11:41:00+0700",
            appVersion = "0.5.0-nightly (500199)",
            androidVersion = "16 (API 36)",
            device = "Xiaomi 2311DRK48G",
            threadName = "main",
            error = error,
        )
        assertTrue(text.contains("0.5.0-nightly"))
        assertTrue(text.contains("API 36"))
        assertTrue(text.contains("IllegalStateException"))
        assertFalse(text.contains("content://media"))
        assertFalse(text.contains("rahasia.jpg"))
        assertFalse(text.contains("/storage/"))
    }
}
