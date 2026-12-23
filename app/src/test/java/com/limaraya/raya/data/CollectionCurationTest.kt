package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionCurationTest {
    @Test fun keepSkipAndUndoPreserveOriginalIndexOrder() {
        val initial = CurationState(4)
        val state = initial.decide(CurationChoice.Keep).decide(CurationChoice.Skip).decide(CurationChoice.Keep)
        assertEquals(3, state.nextIndex)
        assertEquals(2, state.kept)
        assertEquals(listOf("a", "c"), curationKeepers(listOf("a", "b", "c", "d"), state))
        val undone = state.undo()
        assertEquals(2, undone.nextIndex)
        assertEquals(listOf("a"), curationKeepers(listOf("a", "b", "c", "d"), undone))
        assertEquals(0, initial.reviewed)
        assertFalse(state.finished)
        assertTrue(curationKeepers(listOf("a", "b"), state).isEmpty())
    }

    @Test fun completedReviewsCannotAdvancePastLastPhoto() {
        val completed = CurationState(2).decide(CurationChoice.Skip).decide(CurationChoice.Keep)
        assertTrue(completed.finished)
        assertEquals(2, completed.reviewed)
        assertEquals(completed, completed.decide(CurationChoice.Keep))
        assertEquals(0, CurationState(0).undo().reviewed)
        assertTrue(runCatching { CurationState(MAX_CURATION_ITEMS + 1) }.isFailure)
    }

    @Test fun gesturesRequireFiniteThresholdAndDeliberateRelease() {
        assertNull(curationSwipeChoice(45f, 72f))
        assertNull(curationSwipeChoice(-45f, 72f))
        assertNull(curationSwipeChoice(Float.NaN, 72f))
        assertNull(curationSwipeChoice(500f, 0f))
        assertEquals(CurationChoice.Keep, curationSwipeChoice(75f, 72f))
        assertEquals(CurationChoice.Skip, curationSwipeChoice(-75f, 72f))
    }
}
