package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PrivacyReportTest {
    @Test fun attemptedHeadersAreNotAllReadable() {
        val report = PrivacyReport(10, 1, 2, emptyList(), scanned = 10, unreadable = 4)
        assertEquals(6, report.readable)
    }

    @Test fun inaccessibleLibraryDoesNotReportVerifiedCoverage() {
        val report = PrivacyReport(4, 0, 0, emptyList(), scanned = 4, unreadable = 4)
        assertEquals(0, report.readable)
    }
}
