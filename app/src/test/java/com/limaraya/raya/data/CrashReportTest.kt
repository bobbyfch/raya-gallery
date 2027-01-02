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

    @Test fun redactionCoversFileUrisMountsQueriesAndSecrets() {
        val raw = "file:///storage/emulated/0/DCIM/a.jpg " +
            "/mnt/media_rw/1234-ABCD/b.jpg " +
            "https://example.com/update?token=abc123&v=2 " +
            "Authorization: Bearer xyz789 password=hunter2 api_key: k-123"
        val redacted = redactCrashText(raw)
        assertFalse(redacted.contains("a.jpg"))
        assertFalse(redacted.contains("b.jpg"))
        assertFalse(redacted.contains("abc123"))
        assertFalse(redacted.contains("xyz789"))
        assertFalse(redacted.contains("hunter2"))
        assertFalse(redacted.contains("k-123"))
        assertTrue(redacted.contains("https://example.com/update?<redacted>"))
    }
}
