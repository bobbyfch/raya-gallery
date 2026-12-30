package com.limaraya.raya.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class SafeCopyQueueTest {
    @Test
    fun serialJobsReportActualPartialOutcomesAndDoNotDuplicateInputs() = runBlocking {
        val firstGate = CompletableDeferred<Unit>()
        val attempted = mutableListOf<String>()
        var reloads = 0
        val queue = SafeCopyQueue(this) { reloads++ }
        assertTrue(queue.submit(CopyOperation.PasteTone, listOf("a", "a", "b")) {
            attempted += it
            if (it == "a") firstGate.await()
            if (it == "b") CopyFailure.Unavailable else null
        })
        assertTrue(queue.submit(CopyOperation.PasteTone, listOf("c")) { attempted += it; null })
        yield()
        assertEquals(listOf("a"), attempted)
        assertEquals(CopyJobPhase.Queued, queue.jobs.value.last().phase)
        firstGate.complete(Unit)
        yield()
        assertEquals(listOf("a", "b", "c"), attempted)
        val first = queue.jobs.value.first()
        assertEquals(2, first.total)
        assertEquals(1, first.saved)
        assertEquals(mapOf(CopyFailure.Unavailable to 1), first.failures)
        assertEquals(CopyJobPhase.Finished, first.phase)
        assertEquals(2, reloads)
    }

    @Test
    fun stopDuringWriteAndResumeOnlyRemaining() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val attempted = mutableListOf<Int>()
        val queue = SafeCopyQueue(this)
        queue.submit(CopyOperation.PasteTone, listOf(1, 2, 3)) {
            attempted += it
            if (it == 1) gate.await()
            null
        }
        yield()
        val id = queue.jobs.value.single().id
        queue.stop(id)
        assertEquals(CopyJobPhase.Stopping, queue.jobs.value.single().phase)
        gate.complete(Unit)
        yield()
        assertEquals(CopyJobPhase.Stopped, queue.jobs.value.single().phase)
        assertEquals(2, queue.jobs.value.single().remaining)
        queue.resume(id)
        yield()
        assertEquals(listOf(1, 2, 3), attempted)
        assertEquals(3, queue.jobs.value.single().saved)
        assertFalse(queue.jobs.value.single().resumable)
    }

    @Test
    fun unexpectedWriteIsNeverReplayedAndOtherJobsContinue() = runBlocking {
        val attempted = mutableListOf<Int>()
        val queue = SafeCopyQueue(this)
        queue.submit(CopyOperation.PasteTone, listOf(1, 2, 3)) {
            attempted += it
            if (it == 2) error("uncertain write")
            null
        }
        queue.submit(CopyOperation.PasteTone, listOf(4)) { attempted += it; null }
        yield()
        val interrupted = queue.jobs.value.first()
        assertEquals(CopyJobPhase.Interrupted, interrupted.phase)
        assertEquals(mapOf(CopyFailure.Unknown to 1), interrupted.failures)
        assertEquals(1, interrupted.remaining)
        assertEquals(listOf(1, 2, 4), attempted)
        queue.resume(interrupted.id)
        yield()
        assertEquals(listOf(1, 2, 4, 3), attempted)
        assertEquals(2, queue.jobs.value.last().saved)
    }

    @Test
    fun queueLimitAndQueuedStopAreSafe() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val queue = SafeCopyQueue(this)
        val attempted = mutableListOf<Int>()
        repeat(SafeCopyQueue.MAX_ACTIVE) { index ->
            assertTrue(queue.submit(CopyOperation.PasteTone, listOf(index)) {
                attempted += it
                if (it == 0) gate.await()
                null
            })
        }
        assertFalse(queue.submit(CopyOperation.PasteTone, listOf(99)) { null })
        yield()
        val stopped = queue.jobs.value.last().id
        queue.stop(stopped)
        gate.complete(Unit)
        yield()
        assertFalse(attempted.contains(SafeCopyQueue.MAX_ACTIVE - 1))
        assertEquals(CopyJobPhase.Stopped, queue.jobs.value.single { it.id == stopped }.phase)
        queue.dismiss(stopped)
        assertFalse(queue.jobs.value.any { it.id == stopped })
    }
    @Test
    fun resumableJobsAreNeverSilentlyEvicted() = runBlocking {
        val queue = SafeCopyQueue(this)
        val ids = mutableListOf<Long>()
        repeat(10) { index ->
            assertTrue(queue.submit(CopyOperation.PasteTone, listOf(index)) { null })
            val id = queue.jobs.value.last().id
            ids += id
            queue.stop(id) // stop before suspended worker gets its first turn
        }
        assertFalse(queue.submit(CopyOperation.PasteTone, listOf(100)) { null })
        assertEquals(ids, queue.jobs.value.map { it.id })
        assertTrue(queue.jobs.value.all { it.resumable })
        queue.dismiss(ids.first())
        assertTrue(queue.submit(CopyOperation.PasteTone, listOf(100)) { null })
    }

    @Test
    fun permissionRevocationDiscardsUnstartedUrisAndNeverResumesRevokedJobs() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val attempted = mutableListOf<Int>()
        val queue = SafeCopyQueue(this)
        queue.submit(CopyOperation.PasteTone, listOf(1, 2)) {
            attempted += it
            gate.await()
            null
        }
        queue.submit(CopyOperation.PasteTone, listOf(3)) { attempted += it; null }
        queue.submit(CopyOperation.PasteTone, listOf(4)) { attempted += it; null }
        val stoppedId = queue.jobs.value.last().id
        queue.stop(stoppedId)
        yield()
        queue.invalidateAccess()
        val revoked = queue.jobs.value.toList()
        assertTrue(revoked.all { it.phase == CopyJobPhase.AccessRevoked && !it.resumable })
        assertEquals(mapOf(CopyFailure.Unknown to 1), revoked.first().failures)
        revoked.forEach { queue.resume(it.id) }
        queue.submit(CopyOperation.PasteTone, listOf(5)) { attempted += it; null }
        withTimeout(2000) { queue.jobs.first { it.last().phase == CopyJobPhase.Finished } }
        assertEquals(listOf(1, 5), attempted)
    }

    @Test
    fun nestedCancellationIsUncertainButDoesNotAbandonQueue() = runBlocking {
        val attempted = mutableListOf<Int>()
        val queue = SafeCopyQueue(this)
        queue.submit(CopyOperation.PasteTone, listOf(1, 2)) {
            attempted += it
            if (it == 1) throw CancellationException("child timeout")
            null
        }
        queue.submit(CopyOperation.PasteTone, listOf(3)) { attempted += it; null }
        withTimeout(2000) { queue.jobs.first { it.last().phase == CopyJobPhase.Finished } }
        val first = queue.jobs.value.first()
        assertEquals(CopyJobPhase.Interrupted, first.phase)
        assertEquals(mapOf(CopyFailure.Unknown to 1), first.failures)
        assertEquals(1, first.remaining)
        queue.resume(first.id)
        withTimeout(2000) { queue.jobs.first { it.last().phase == CopyJobPhase.Finished } }
        assertEquals(listOf(1, 3, 2), attempted)
    }

    @Test
    fun narrowedLibraryScopeRevokesOnlyAffectedJobsAndPreservesIndependentPickerWork() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val attempted = mutableListOf<String>()
        val queue = SafeCopyQueue(this)
        queue.submit(CopyOperation.PasteTone, listOf("local1", "local2"), libraryKey = { it }) {
            attempted += it
            gate.await()
            null
        }
        queue.submit(CopyOperation.PasteTone, listOf("external")) { attempted += it; null }
        queue.submit(CopyOperation.PasteTone, listOf("local3"), libraryKey = { it }) { attempted += it; null }
        yield()
        // Limited→limited retained local2, local3, revoked current local1.
        queue.invalidateLibraryAccess(setOf("local2", "local3"))
        withTimeout(2000) { queue.jobs.first { it.last().phase == CopyJobPhase.Finished } }
        val revoked = queue.jobs.value.first()
        assertEquals(CopyJobPhase.AccessRevoked, revoked.phase)
        assertEquals(mapOf(CopyFailure.Unknown to 1), revoked.failures)
        assertFalse(revoked.resumable)
        assertEquals(listOf("local1", "external", "local3"), attempted)
    }

    @Test
    fun revokingQueuedLocalWorkDoesNotCancelAnActiveIndependentGrant() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val attempted = mutableListOf<String>()
        val queue = SafeCopyQueue(this)
        queue.submit(CopyOperation.PasteTone, listOf("external")) {
            attempted += it
            gate.await()
            null
        }
        queue.submit(CopyOperation.PasteTone, listOf("local"), libraryKey = { it }) { attempted += it; null }
        yield()
        queue.invalidateLibraryAccess(emptySet())
        assertEquals(CopyJobPhase.Running, queue.jobs.value.first().phase)
        assertEquals(CopyJobPhase.AccessRevoked, queue.jobs.value.last().phase)
        gate.complete(Unit)
        withTimeout(2000) { queue.jobs.first { it.first().phase == CopyJobPhase.Finished } }
        assertEquals(listOf("external"), attempted)
    }

    @Test
    fun noticeLifecycleDoesNotBlockCopyAndClosesExactlyOnce() = runBlocking {
        val closed = mutableListOf<CopyJobProgress>()
        val factory = CopyJobNoticeFactory { _, _ ->
            object : CopyJobNotice {
                override fun update(progress: CopyJobProgress) { error("notification unavailable") }
                override fun close(progress: CopyJobProgress) { closed += progress }
            }
        }
        val queue = SafeCopyQueue(this, noticeFactory = factory)
        assertTrue(queue.submit(CopyOperation.PhotoConvert, listOf(1, 2)) { null })
        yield()
        assertEquals(2, queue.jobs.value.single().saved)
        assertEquals(1, closed.size)
        assertEquals(CopyJobPhase.Finished, closed.single().phase)
    }

}
