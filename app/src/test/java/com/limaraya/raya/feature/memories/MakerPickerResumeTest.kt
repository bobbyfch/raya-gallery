package com.limaraya.raya.feature.memories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MakerPickerResumeTest {
    private data class Row(val key: String, val revision: Long)
    @Test fun exactSourceAndUserOrderRequired() {
        val old = listOf(Row("a", 1), Row("b", 2))
        assertEquals(old, exactMakerSources(old, sequenceOf(Row("c", 3), old[1], old[0]), Row::key))
        assertNull(exactMakerSources(old, sequenceOf(old[0]), Row::key))
        assertNull(exactMakerSources(old, sequenceOf(old[0], Row("b", 3)), Row::key))
        assertNull(exactMakerSources(listOf(old[0], old[0]), old.asSequence(), Row::key))
        assertNull(exactMakerSources(old, sequenceOf(old[0], old[1], old[1]), Row::key))
    }

    @Test fun rejectsExpiredCancelledReplacedAndUnreadyRequests() {
        assertTrue(makerPickerCanRestore(7, 7, sameOrigin = true, scopeReady = true))
        assertFalse(makerPickerCanRestore(7, null, sameOrigin = true, scopeReady = true))
        assertFalse(makerPickerCanRestore(7, 8, sameOrigin = true, scopeReady = true))
        assertFalse(makerPickerCanRestore(7, 7, sameOrigin = false, scopeReady = true))
        assertFalse(makerPickerCanRestore(7, 7, sameOrigin = true, scopeReady = false))
    }
}
