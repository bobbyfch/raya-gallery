package com.limaraya.raya.ui.components

import com.limaraya.raya.data.ConsentCheck
import com.limaraya.raya.data.ConsentCheckKind
import com.limaraya.raya.data.ConsentJournalEntry
import com.limaraya.raya.data.decodeConsentJournal
import com.limaraya.raya.data.encodeConsentJournal
import com.limaraya.raya.data.reconcileConsentJournal
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class ConsentFlowTest {
    @Test fun chunkStateRequiresExplicitContinueBetweenChunks() {
        val start = ConsentChunkState(done = 0, total = 600, chunkSize = 256)
        assertFalse(start.awaitingContinue)
        assertEquals(256, start.nextChunk)
        val afterFirst = start.afterChunk(256)
        assertTrue(afterFirst.awaitingContinue)
        assertEquals(344, afterFirst.remaining)
        assertEquals(256, afterFirst.nextChunk)
        val afterSecond = afterFirst.afterChunk(256)
        assertTrue(afterSecond.awaitingContinue)
        assertEquals(88, afterSecond.nextChunk)
        val done = afterSecond.afterChunk(88)
        assertTrue(done.complete)
        assertFalse(done.awaitingContinue)
        assertEquals(0, done.remaining)
        // Over-reporting a chunk can never exceed the total.
        assertEquals(600, start.afterChunk(10_000).done)
    }

    @Test fun approveGateFirstLaunchesImmediatelyLaterNeedsTap() = runBlocking {
        val gate = ConsentApproveGate()
        assertTrue(gate.mayLaunchImmediately())
        gate.noteLaunched()
        assertFalse(gate.mayLaunchImmediately())
        val waiting = async { gate.awaitTap() }
        yield()
        assertTrue(gate.awaitingTap)
        assertFalse(waiting.isCompleted)
        gate.continueTapped()
        assertTrue(waiting.await())
        assertFalse(gate.awaitingTap)
        // A consumed tap does not authorize the next consent.
        gate.noteLaunched()
        val stopped = async { gate.awaitTap() }
        yield()
        gate.stopTapped()
        assertFalse(stopped.await())
        // Reset starts a fresh operation whose first consent is immediate.
        gate.reset()
        assertTrue(gate.mayLaunchImmediately())
    }

    @Test fun journalRoundTripsAndRejectsCorruptPayloads() {
        val entry = ConsentJournalEntry(
            "gallery-delete-timeline", 256, 600,
            listOf(
                ConsentCheck("content://media/external/images/media/1", ConsentCheckKind.Trashed),
                ConsentCheck(
                    "content://media/external/images/media/2",
                    ConsentCheckKind.Path, "Pictures/Raya/",
                ),
            ),
        )
        assertEquals(entry, decodeConsentJournal(encodeConsentJournal(entry)))
        assertNull(decodeConsentJournal(encodeConsentJournal(entry.copy(doneBefore = 599))))
        assertNull(decodeConsentJournal("not json"))
        assertNull(decodeConsentJournal("""{"v":2}"""))
        assertNull(
            decodeConsentJournal(
                encodeConsentJournal(entry.copy(owner = " ")),
            ),
        )
    }

    @Test fun reconcileCountsMatchedUnmatchedUnknownAndNotAttempted() {
        val entry = ConsentJournalEntry(
            "organize-folders", 10, 20,
            listOf(
                ConsentCheck("content://media/external/images/media/1", ConsentCheckKind.Path, "A/"),
                ConsentCheck("content://media/external/images/media/2", ConsentCheckKind.Path, "A/"),
                ConsentCheck("content://media/external/images/media/3", ConsentCheckKind.Path, "A/"),
                ConsentCheck("content://media/external/images/media/4", ConsentCheckKind.Path, "A/"),
            ),
        )
        val answers = listOf(true, true, false, null)
        var index = 0
        val result = reconcileConsentJournal(entry) { answers[index++] }
        assertEquals(2, result.matched)
        assertEquals(1, result.unmatched)
        assertEquals(1, result.unknown)
        assertEquals(12, result.verifiedDone)
        assertEquals(2, result.failedOrUnverified)
        assertEquals(6, result.notAttempted)
    }

    @Test fun hostReceiptSurfacesOnExpiryAndDeposit() {
        val host = RayaDocumentPickerHostState()
        var origin: String? = "Albums"
        host.contextChanged(origin, true, { origin }, { true })
        host.launchTransport = { _, _ -> }
        // Deposit from a lock-cancelled consumer shows once below auth.
        host.depositReceipt("3 of 10 done")
        assertEquals("3 of 10 done", host.noticeReceipt)
        host.acknowledgeInterruption()
        assertNull(host.noticeReceipt)
        // Held state is origin-bound and auth-bound.
        host.putHeld("gallery-delete-albums", "operation")
        assertEquals("operation", host.peekHeld<String>("gallery-delete-albums"))
        origin = "Trash"
        host.contextChanged(origin, true, { origin }, { true })
        assertNull(host.peekHeld<String>("gallery-delete-albums"))
        host.clearHeld("gallery-delete-albums")
        assertNull(host.peekHeld<String>("gallery-delete-albums"))
    }
}
