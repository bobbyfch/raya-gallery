package com.limaraya.raya.feature.memories

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompactCapsuleDateTest {
    private val today = LocalDate.of(2026, 12, 23)

    @Test fun acceptsRealFutureDateOnly() {
        assertEquals(LocalDate.of(2026, 12, 24), compactCapsuleDate("24", "12", "2026", today))
        assertNull(compactCapsuleDate("23", "12", "2026", today))
        assertNull(compactCapsuleDate("29", "2", "2027", today))
        assertNull(compactCapsuleDate("01", "01", "2101", today))
        assertEquals(LocalDate.of(2028, 2, 29), compactCapsuleDate("29", "2", "2028", today))
    }
}
