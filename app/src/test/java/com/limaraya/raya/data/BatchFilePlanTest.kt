package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.Instant

class BatchFilePlanTest {
    @Test fun numberedCopiesRetainOriginalExtensionAndRejectUnsafeNames() {
        assertEquals("Trip-001.JPG", numberedCopyName("Trip", "IMG_007.JPG", 1))
        assertEquals("Trip-100.dng", numberedCopyName("Trip", "RAW.dng", 100))
        assertNull(numberedCopyName("../Trip", "IMG.JPG", 1))
        assertNull(numberedCopyName("Trip", "IMG", 1))
        assertNull(numberedCopyName("Trip", "IMG.JPG", 101))
        assertNull(numberedCopyName("Tr\nip", "IMG.JPG", 1))
    }

    @Test fun strictDateIsLocalNoon() {
        val jakarta = ZoneId.of("Asia/Jakarta")
        assertEquals(Instant.parse("2024-02-29T05:00:00Z").toEpochMilli(),
            batchDateValue("2024-02-29", jakarta))
        assertNull(batchDateValue("2025-02-29", jakarta))
        assertNull(batchDateValue("2024-2-29", jakarta))
        assertNull(batchDateValue("2100-01-01", jakarta))
    }

    @Test fun destinationKeysAreCaseInsensitiveAndVolumeScoped() {
        assertEquals(batchFileConflictKey("external_primary", "Pictures/Raya/", "Trip.JPG"),
            batchFileConflictKey("EXTERNAL_PRIMARY", "pictures/raya", "trip.jpg"))
        assertNotEquals(batchFileConflictKey("card", "Pictures/Raya", "trip.jpg"),
            batchFileConflictKey("external_primary", "Pictures/Raya", "trip.jpg"))
    }
}
