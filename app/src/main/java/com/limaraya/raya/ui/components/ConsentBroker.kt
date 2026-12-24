package com.limaraya.raya.ui.components

import android.app.Activity
import android.app.PendingIntent
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.limaraya.raya.data.t
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pure chunk/receipt arithmetic for consent operations split into system
 * dialogs. A chunk is never launched automatically after the previous one:
 * [awaitingContinue] means the UI must show the partial receipt and wait
 * for an explicit user tap.
 */
internal data class ConsentChunkState(val done: Int, val total: Int, val chunkSize: Int) {
    val remaining: Int get() = (total - done).coerceAtLeast(0)
    val complete: Boolean get() = done >= total
    val awaitingContinue: Boolean get() = !complete && done > 0
    val nextChunk: Int get() = minOf(chunkSize, remaining)
    fun afterChunk(approvedCount: Int): ConsentChunkState =
        copy(done = (done + approvedCount).coerceIn(0, total))
}

/** Explicit partial receipt: done / failed-or-unverified / not attempted. */
internal fun consentReceiptText(done: Int, failed: Int, notAttempted: Int, total: Int): String = t(
    "$done of $total done · $failed failed or unverified · $notAttempted not attempted.",
    "$done dari $total selesai · $failed gagal atau belum terverifikasi · $notAttempted belum diproses.",
)

/**
 * Approve-loop gate: the first system consent of an operation launches from
 * the user's start tap; every subsequent consent needs a fresh explicit tap
 * on the continue notice. A tap is consumed by exactly one consent, and a
 * stop request refuses all further consents.
 */
internal class ConsentApproveGate {
    var approvalsUsed: Int = 0
        private set
    var awaitingTap: Boolean by mutableStateOf(false)
        private set
    private var tap: CompletableDeferred<Boolean>? = null

    /** True when the next consent may launch immediately (first only). */
    fun mayLaunchImmediately(): Boolean = approvalsUsed == 0

    fun noteLaunched() { approvalsUsed++ }

    /** Suspend until the user taps continue (true) or stop (false). */
    suspend fun awaitTap(): Boolean {
        val pending = CompletableDeferred<Boolean>()
        tap = pending
        awaitingTap = true
        return try {
            pending.await()
        } finally {
            awaitingTap = false
            if (tap === pending) tap = null
        }
    }

    fun reset() { approvalsUsed = 0 }
    fun continueTapped() { tap?.complete(true) }
    fun stopTapped() { tap?.complete(false) }
}

/**
 * Broker-backed consent launcher for one owner. Call only below the auth
 * gate. The result callback runs below auth after origin + authorization
 * revalidation (see [RayaPickerResultEffect]); the draft payload bound at
 * launch is taken by the consumer via `host.takeDraft(owner, token)`.
 * A refused launch (broker busy, locked, no origin) returns false so the
 * caller can show an explicit status instead of hanging.
 */
internal class BrokerConsent(
    val owner: String,
    internal val host: RayaDocumentPickerHostState?,
) {
    val busy: Boolean get() = host?.hasPendingOrReturned(owner) == true

    fun launch(
        request: IntentSenderRequest?,
        draftPayload: Any? = null,
        receipt: String? = null,
    ): Boolean {
        if (request == null) return false
        return host?.launchConsent(owner, request, draftPayload = draftPayload, receipt = receipt) == true
    }

    fun launch(
        pendingIntent: PendingIntent,
        draftPayload: Any? = null,
        receipt: String? = null,
    ): Boolean = launch(
        IntentSenderRequest.Builder(pendingIntent.intentSender).build(), draftPayload, receipt,
    )

    fun <T> takeDraft(token: Long): T? = host?.takeDraft(owner, token)

    fun depositReceipt(text: String) { host?.depositReceipt(text) }
    fun putHeld(payload: Any) { host?.putHeld(owner, payload) }
    fun <T> peekHeld(): T? = host?.peekHeld(owner)
    fun clearHeld() { host?.clearHeld(owner) }
}

@Composable
internal fun rememberBrokerConsent(
    owner: String,
    onResult: (approved: Boolean, token: Long) -> Unit,
): BrokerConsent {
    val host = LocalRayaDocumentPicker.current
    val latest by rememberUpdatedState(onResult)
    RayaPickerResultEffect(owner) { result ->
        latest(result.activity?.resultCode == Activity.RESULT_OK, result.request.token)
    }
    return remember(owner, host) { BrokerConsent(owner, host) }
}

/**
 * Approve-loop consent through the broker: launches, then waits for the
 * result to be consumable below auth. If a lock disposes the consumer the
 * coroutine is cancelled and the caller deposits an explicit receipt; the
 * broker result itself expires into the interruption receipt rather than
 * being replayed. Subsequent consents wait for [ConsentApproveGate] tap.
 */
internal suspend fun BrokerConsent.approve(
    gate: ConsentApproveGate,
    pendingIntent: PendingIntent,
    receipt: String?,
    stopRequested: () -> Boolean,
): Boolean {
    if (stopRequested()) return false
    if (!gate.mayLaunchImmediately()) {
        if (!gate.awaitTap()) return false
        if (stopRequested()) return false
    }
    if (!launch(pendingIntent, receipt = receipt)) return false
    gate.noteLaunched()
    val host = host ?: return false
    // Transport gets up to 15 min in the broker; returned results 5 min.
    // Poll for consumability below auth instead of registering a launcher
    // below the gate; cancellation (lock/dispose) propagates to the caller.
    val approved = withTimeoutOrNull(960_000L) {
        while (true) {
            val returned = host.result(owner)
            if (returned != null) {
                val consumed = host.consume(owner, returned.request.token)
                if (consumed != null) {
                    return@withTimeoutOrNull consumed.activity?.resultCode == Activity.RESULT_OK &&
                        host.canProcess(consumed.request)
                }
            }
            if (!host.hasPendingOrReturned(owner)) return@withTimeoutOrNull false
            delay(250L)
        }
        @Suppress("UNREACHABLE_CODE") false
    }
    return approved == true && !stopRequested()
}

internal fun consentBusyText(): String = t(
    "Another system request is still open. Finish it first, then try again.",
    "Permintaan sistem lain masih terbuka. Selesaikan dulu, lalu coba lagi.",
)

/** Handle without a result effect, for approve-loop consumers that await
 * the broker result inside their operation coroutine. Do not combine with
 * [rememberBrokerConsent] for the same owner: exactly one consumer may
 * consume a result. */
@Composable
internal fun rememberBrokerConsentHandle(owner: String): BrokerConsent {
    val host = LocalRayaDocumentPicker.current
    return remember(owner, host) { BrokerConsent(owner, host) }
}

/**
 * Journal-then-launch for single-consent consumers: the process-death
 * journal is written before the system dialog opens and cleared again if
 * the broker refuses the launch, so a refused launch never leaves a
 * false interrupted-operation notice. The consumer clears the journal
 * when it handles the result below auth.
 */
internal suspend fun BrokerConsent.launchJournaled(
    context: android.content.Context,
    entry: com.limaraya.raya.data.ConsentJournalEntry,
    request: IntentSenderRequest?,
    draftPayload: Any? = null,
): Boolean {
    if (request == null) return false
    val journaled = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        com.limaraya.raya.data.ConsentJournal.write(context, entry)
    }
    if (!journaled) return false
    val receipt = consentReceiptText(
        entry.doneBefore, 0, entry.total - entry.doneBefore, entry.total,
    )
    val launched = launch(request, draftPayload = draftPayload, receipt = receipt)
    if (!launched) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.limaraya.raya.data.ConsentJournal.clear(context, entry.owner)
        }
    }
    return launched
}

internal fun BrokerConsent.clearJournal(context: android.content.Context) {
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        com.limaraya.raya.data.ConsentJournal.clear(context, owner)
    }
}

/**
 * Parent-side reopen: when a dialog marked itself waiting in the broker
 * (result/receipt/draft held above the gate) and this screen recomposes
 * below auth after an unlock, reopen it once. Explicit dismiss clears
 * the registration inside the dialog before the parent flag drops, so
 * this never resurrects a dialog the user closed.
 */
@Composable
internal fun RayaReopenEffect(owner: String, active: Boolean, onReopen: () -> Unit) {
    RayaReopenEffect(LocalRayaDocumentPicker.current, owner, active, onReopen)
}

@Composable
internal fun RayaReopenEffect(
    host: RayaDocumentPickerHostState?, owner: String, active: Boolean, onReopen: () -> Unit,
) {
    val waiting = host?.reopenWaiting(owner) == true
    val latest by rememberUpdatedState(onReopen)
    LaunchedEffect(waiting, active) {
        if (waiting && !active) latest()
    }
}
