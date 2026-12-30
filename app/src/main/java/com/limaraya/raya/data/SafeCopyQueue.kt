package com.limaraya.raya.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Non-destructive, copy-producing operations only. Never use this queue for deletion or in-place writes. */
internal enum class CopyOperation { PasteTone, PhotoConvert }
internal enum class CopyJobPhase { Queued, Running, Stopping, Stopped, Finished, Interrupted, AccessRevoked }
internal enum class CopyFailure { Unavailable, Unsupported, Memory, Save, NotSmaller, TargetMissed, OriginalSizeUnknown, Unknown }

internal data class CopyJobProgress(
    val id: Long,
    val operation: CopyOperation,
    val total: Int,
    val saved: Int = 0,
    val failures: Map<CopyFailure, Int> = emptyMap(),
    val phase: CopyJobPhase = CopyJobPhase.Queued,
) {
    val failed get() = failures.values.sum()
    val processed get() = saved + failed
    val remaining get() = total - processed
    val resumable get() = remaining > 0 && (phase == CopyJobPhase.Stopped || phase == CopyJobPhase.Interrupted)
    val terminal get() = phase == CopyJobPhase.Finished || phase == CopyJobPhase.Stopped || phase == CopyJobPhase.Interrupted || phase == CopyJobPhase.AccessRevoked
}

/** Observer of a running copy batch; no Android dependency is required by the queue. */
internal interface CopyJobNotice {
    fun update(progress: CopyJobProgress)
    fun close(progress: CopyJobProgress)
}

internal fun interface CopyJobNoticeFactory {
    fun begin(progress: CopyJobProgress, stop: () -> Unit): CopyJobNotice?
    fun dismiss(id: Long) = Unit
}

/**
 * Activity ViewModel-owned queue; caller and worker share its main-thread scope.
 * Runs one copy at a time, including across tab changes and configuration changes.
 * No durable URI store, no automatic restart after process death. A stopped job can
 * resume only unstarted inputs; failed/possibly committed writes are never replayed.
 */
internal class SafeCopyQueue(
    private val scope: CoroutineScope,
    private val noticeFactory: CopyJobNoticeFactory? = null,
    private val onSaved: () -> Unit = {},
) {
    private class Work(
        val libraryKey: String?,
        val save: suspend () -> CopyFailure?,
    )

    private class Entry(
        var progress: CopyJobProgress,
        val remaining: ArrayDeque<Work>,
        var current: Work? = null,
        var notice: CopyJobNotice? = null,
    )

    private val entries = mutableListOf<Entry>()
    private val state = MutableStateFlow<List<CopyJobProgress>>(emptyList())
    val jobs = state.asStateFlow()
    private var nextId = 1L
    private var worker: Job? = null

    fun <T> submit(
        operation: CopyOperation,
        inputs: List<T>,
        libraryKey: (T) -> String? = { null },
        save: suspend (T) -> CopyFailure?,
    ): Boolean {
        val unique = inputs.distinct()
        if (unique.isEmpty() || unique.size > MAX_INPUTS || entries.count { !it.progress.terminal } >= MAX_ACTIVE) return false
        // Never silently discard a stopped batch that still has unstarted inputs.
        trimHistory()
        if (entries.size >= MAX_RECORDS) return false
        entries += Entry(CopyJobProgress(nextId++, operation, unique.size), ArrayDeque(unique.map { input ->
            Work(libraryKey(input)) { save(input) }
        }))
        trimHistory()
        publish()
        start()
        return true
    }

    fun stop(id: Long) {
        val entry = entries.firstOrNull { it.progress.id == id } ?: return
        entry.progress = when (entry.progress.phase) {
            CopyJobPhase.Queued -> entry.progress.copy(phase = CopyJobPhase.Stopped)
            CopyJobPhase.Running -> entry.progress.copy(phase = CopyJobPhase.Stopping)
            else -> return
        }
        publish()
    }

    fun resume(id: Long) {
        val entry = entries.firstOrNull { it.progress.id == id } ?: return
        if (!entry.progress.resumable || entries.count { !it.progress.terminal } >= MAX_ACTIVE) return
        // A resumed batch joins the end instead of jumping ahead of jobs already waiting.
        entries.remove(entry)
        entries.add(entry)
        entry.progress = entry.progress.copy(phase = CopyJobPhase.Queued)
        publish()
        start()
    }

    fun dismiss(id: Long) {
        if (entries.removeAll { it.progress.id == id && it.progress.terminal }) {
            runCatching { noticeFactory?.dismiss(id) }
        }
        publish()
    }

    /** Compare retained local keys against the newly authoritative provider scope.
     * An external picker/document grant has an independent lifetime; it never
     * carries a local key and is checked by the actual provider when opened.
     * If any unstarted or in-flight local input was revoked, cancel the whole
     * affected job, release every closure, and never replay its uncertain write.
     */
    fun invalidateLibraryAccess(allowedKeys: Set<String>) {
        invalidateWhere { entry ->
            fun revoked(work: Work): Boolean = work.libraryKey?.let { it !in allowedKeys } == true
            entry.current?.let(::revoked) == true || entry.remaining.any(::revoked)
        }
    }

    /** Full ownership/session invalidation, including explicitly granted work. */
    fun invalidateAccess() = invalidateWhere { true }

    private fun invalidateWhere(affected: (Entry) -> Boolean) {
        var cancelWorker = false
        var changed = false
        for (entry in entries) {
            if (entry.remaining.isEmpty() && entry.current == null && entry.progress.terminal) continue
            if (!affected(entry)) continue
            changed = true
            val progress = entry.progress
            if (progress.phase == CopyJobPhase.Running || progress.phase == CopyJobPhase.Stopping) cancelWorker = true
            entry.remaining.clear()
            val failures = if (entry.current != null) {
                progress.failures + (CopyFailure.Unknown to ((progress.failures[CopyFailure.Unknown] ?: 0) + 1))
            } else progress.failures
            entry.current = null
            entry.progress = progress.copy(failures = failures, phase = CopyJobPhase.AccessRevoked)
            closeNotice(entry)
        }
        if (cancelWorker) worker?.cancel()
        if (changed) publish()
    }

    private fun start() {
        if (worker?.isCompleted == false || entries.none { it.progress.phase == CopyJobPhase.Queued }) return
        val launched = scope.launch(start = CoroutineStart.LAZY) {
            while (true) {
                val entry = entries.firstOrNull { it.progress.phase == CopyJobPhase.Queued } ?: break
                entry.progress = entry.progress.copy(phase = CopyJobPhase.Running)
                val savedBefore = entry.progress.saved
                // Notification delivery is advisory and cannot stop a media write.
                entry.notice = runCatching {
                    noticeFactory?.begin(entry.progress) { stop(entry.progress.id) }
                }.getOrNull()
                publish()
                try {
                    while (entry.remaining.isNotEmpty() && entry.progress.phase == CopyJobPhase.Running) {
                        // Remove before attempting. An unexpected error can leave an ambiguous write;
                        // this item must not be retried automatically.
                        val work = entry.remaining.removeFirst()
                        entry.current = work
                        var interrupted = false
                        val failure = try {
                            work.save()
                        } catch (cancel: CancellationException) {
                            // A nested timeout/child cancellation is not necessarily
                            // parent cancellation. Record an uncertain write and
                            // continue with other jobs unless the worker is cancelled.
                            currentCoroutineContext().ensureActive()
                            interrupted = true
                            CopyFailure.Unknown
                        } catch (_: Exception) {
                            interrupted = true
                            CopyFailure.Unknown
                        }
                        currentCoroutineContext().ensureActive()
                        entry.current = null
                        val snapshot = entry.progress
                        entry.progress = if (failure == null) {
                            snapshot.copy(saved = snapshot.saved + 1)
                        } else {
                            snapshot.copy(failures = snapshot.failures + (failure to ((snapshot.failures[failure] ?: 0) + 1)))
                        }
                        if (interrupted) entry.progress = entry.progress.copy(phase = CopyJobPhase.Interrupted)
                        runCatching { entry.notice?.update(entry.progress) }
                        publish()
                    }
                    if (entry.progress.phase != CopyJobPhase.Interrupted && entry.progress.phase != CopyJobPhase.AccessRevoked) {
                        entry.progress = entry.progress.copy(
                            phase = if (entry.remaining.isEmpty()) CopyJobPhase.Finished else CopyJobPhase.Stopped,
                        )
                    }
                } finally {
                    // The ViewModel can be cleared during a write. Never report that
                    // uncertain output as saved, and always remove the Stop callback.
                    if (!entry.progress.terminal) {
                        val progress = entry.progress
                        val failures = if (entry.current != null) {
                            progress.failures + (CopyFailure.Unknown to ((progress.failures[CopyFailure.Unknown] ?: 0) + 1))
                        } else progress.failures
                        entry.current = null
                        entry.progress = progress.copy(failures = failures, phase = CopyJobPhase.Interrupted)
                    }
                    closeNotice(entry)
                    publish()
                }
                trimHistory()
                publish()
                if (entry.progress.saved > savedBefore) {
                    // Refresh is advisory: an observer error must not abandon subsequent jobs.
                    try {
                        onSaved()
                    } catch (_: Exception) {
                        // MediaStore's existing observer can still refresh completed outputs.
                    }
                }
            }
        }
        worker = launched
        launched.invokeOnCompletion {
            // A newly selected, authorized batch may have arrived while cancellation
            // was unwinding. Do not overlap it with the revoked worker.
            scope.launch {
                if (worker === launched) {
                    worker = null
                    start()
                }
            }
        }
        launched.start()
    }

    private fun closeNotice(entry: Entry) {
        val notice = entry.notice ?: return
        entry.notice = null
        runCatching { notice.close(entry.progress) }
    }

    private fun publish() {
        state.value = entries.map(Entry::progress)
    }

    private fun trimHistory() {
        // Bound retained operations, releasing queued URI/recipe references when old jobs are dismissed.
        val terminal = entries.filter { it.progress.terminal && !it.progress.resumable }
        terminal.dropLast(MAX_HISTORY).forEach {
            entries.remove(it)
            runCatching { noticeFactory?.dismiss(it.progress.id) }
        }
    }

    companion object {
        const val MAX_ACTIVE = 4
        const val MAX_INPUTS = 100
        private const val MAX_HISTORY = 5
        private const val MAX_RECORDS = 10
    }
}
