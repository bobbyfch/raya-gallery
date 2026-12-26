package com.limaraya.raya.ui.components

import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.ConsentCheck
import com.limaraya.raya.data.ConsentCheckKind
import com.limaraya.raya.data.ConsentJournal
import com.limaraya.raya.data.ConsentJournalEntry
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REQUEST_CHUNK = 256

internal fun frameworkCanManageMedia(item: MediaItem): Boolean =
    item.uri.scheme == "content" &&
        item.uri.authority == MediaStore.AUTHORITY &&
        item.uri.lastPathSegment?.toLongOrNull() != null

private fun allTrashed(context: Context, items: List<MediaItem>): Boolean {
    val args = Bundle().apply {
        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
    }
    return items.all { item ->
        runCatching {
            context.contentResolver.query(
                item.uri, arrayOf(MediaStore.MediaColumns.IS_TRASHED), args, null,
            )?.use { it.moveToFirst() && it.getInt(0) == 1 } == true
        }.getOrDefault(false)
    }
}

private data class DeleteProgress(
    val items: List<MediaItem>,
    val permanent: Boolean,
    val verifyTrash: Boolean,
    val index: Int = 0,
)

private data class DeleteResult(
    val complete: Boolean,
    val attempted: Boolean,
    val done: Int = 0,
    val total: Int = 0,
)

/**
 * Chunked trash/delete through the broker consent above the lock gate.
 * Each chunk is one system consent; the next chunk is never launched
 * automatically — after a chunk the user sees the partial receipt and
 * taps continue explicitly. The operation snapshot rides the broker
 * draft slot, the awaiting-continue state the opaque held slot, and a
 * journal entry is written before each consent for process-death
 * reconcile. Callbacks run only below auth.
 */
@Composable
private fun rememberDeletionRunner(
    owner: String,
    authorize: (List<MediaItem>) -> Boolean = { true },
    onPartial: (done: Int, total: Int) -> Unit = { _, _ -> },
    onFinish: (DeleteResult) -> Unit,
): (List<MediaItem>, Boolean, Boolean) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val finish by rememberUpdatedState(onFinish)
    val allowed by rememberUpdatedState(authorize)
    var awaiting by remember(owner) { mutableStateOf<DeleteProgress?>(null) }
    var launching by remember(owner) { mutableStateOf(false) }

    fun toastReceipt(done: Int, failed: Int, notAttempted: Int, total: Int) {
        Toast.makeText(
            context, consentReceiptText(done, failed, notAttempted, total), Toast.LENGTH_LONG,
        ).show()
    }
    fun clearJournal() {
        scope.launch { withContext(Dispatchers.IO) { ConsentJournal.clear(context, owner) } }
    }

    lateinit var consent: BrokerConsent
    fun launchChunk(operation: DeleteProgress, fromContinue: Boolean) {
        val end = (operation.index + REQUEST_CHUNK).coerceAtMost(operation.items.size)
        val chunk = operation.items.subList(operation.index, end)
        if (!allowed(chunk)) {
            if (fromContinue) {
                awaiting = operation
                consent.putHeld(operation)
            }
            toastReceipt(operation.index, chunk.size, operation.items.size - end, operation.items.size)
            if (!fromContinue) finish(DeleteResult(false, operation.index > 0, operation.index, operation.items.size))
            return
        }
        launching = true
        scope.launch {
            val journaled = withContext(Dispatchers.IO) {
                ConsentJournal.write(
                    context,
                    ConsentJournalEntry(
                        owner, operation.index, operation.items.size,
                        chunk.map {
                            ConsentCheck(
                                it.uri.toString(),
                                if (operation.permanent) ConsentCheckKind.Gone
                                else ConsentCheckKind.Trashed,
                            )
                        },
                    ),
                )
            }
            val request = if (journaled) try {
                if (operation.permanent) deleteRequest(context, chunk)
                else trashRequest(context, chunk, trash = true)
            } catch (_: Exception) { null } else null
            val receipt = consentReceiptText(
                operation.index, 0, operation.items.size - operation.index, operation.items.size,
            )
            val launched = request != null &&
                consent.launch(request, draftPayload = operation, receipt = receipt)
            launching = false
            if (!launched) {
                withContext(Dispatchers.IO) { ConsentJournal.clear(context, owner) }
                Toast.makeText(
                    context,
                    if (journaled) consentBusyText() else t(
                        "Couldn't prepare the request. Nothing was changed.",
                        "Permintaan tidak bisa disiapkan. Tidak ada yang diubah.",
                    ),
                    Toast.LENGTH_LONG,
                ).show()
                if (fromContinue) {
                    awaiting = operation
                    consent.putHeld(operation)
                } else {
                    finish(DeleteResult(false, operation.index > 0, operation.index, operation.items.size))
                }
            }
        }
    }

    consent = rememberBrokerConsent(owner) { approved, token ->
        val operation = consent.takeDraft<DeleteProgress>(token)
        if (operation == null) {
            // Draft lost: journal reconcile decides at next start; report
            // explicitly instead of claiming success.
            consent.depositReceipt(t(
                "A delete request finished but its details were lost. " +
                    "Check Trash before trying again.",
                "Permintaan hapus selesai tetapi rinciannya hilang. " +
                    "Cek Sampah sebelum mencoba lagi.",
            ))
            finish(DeleteResult(false, true))
            return@rememberBrokerConsent
        }
        val end = (operation.index + REQUEST_CHUNK).coerceAtMost(operation.items.size)
        if (!approved) {
            clearJournal()
            if (operation.items.size > REQUEST_CHUNK || operation.index > 0) {
                toastReceipt(
                    operation.index, end - operation.index,
                    operation.items.size - end, operation.items.size,
                )
            }
            finish(DeleteResult(false, operation.index > 0, operation.index, operation.items.size))
            return@rememberBrokerConsent
        }
        scope.launch {
            val verified = !operation.verifyTrash || withContext(Dispatchers.IO) {
                allTrashed(context, operation.items.subList(operation.index, end))
            }
            clearJournal()
            when {
                !verified -> {
                    toastReceipt(
                        operation.index, end - operation.index,
                        operation.items.size - end, operation.items.size,
                    )
                    finish(DeleteResult(false, true, operation.index, operation.items.size))
                }
                end == operation.items.size -> {
                    consent.clearHeld()
                    if (operation.items.size > REQUEST_CHUNK) {
                        toastReceipt(end, 0, 0, operation.items.size)
                    }
                    finish(DeleteResult(true, true, end, operation.items.size))
                }
                else -> {
                    // Partial receipt + explicit continue tap; never
                    // auto-launch the next chunk consent.
                    val next = operation.copy(index = end)
                    awaiting = next
                    consent.putHeld(next)
                    onPartial(end, operation.items.size)
                }
            }
        }
    }
    // Restore an awaiting-continue operation held above the gate across a
    // lock that disposed this consumer.
    LaunchedEffect(owner) {
        if (awaiting == null) awaiting = consent.peekHeld<DeleteProgress>()
    }

    awaiting?.let { operation ->
        val state = ConsentChunkState(operation.index, operation.items.size, REQUEST_CHUNK)
        RayaAlertDialog(
            onDismissRequest = {
                awaiting = null
                consent.clearHeld()
                toastReceipt(state.done, 0, state.remaining, state.total)
                finish(DeleteResult(false, true, state.done, state.total))
            },
            title = { Text(t("Partly done", "Sebagian selesai")) },
            text = {
                Text(
                    consentReceiptText(state.done, 0, state.remaining, state.total) + " " + t(
                        "Continue with the next ${state.nextChunk} items? Android will ask again.",
                        "Lanjutkan ${state.nextChunk} item berikutnya? Android akan meminta izin lagi.",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !launching,
                    onClick = {
                        awaiting = null
                        consent.clearHeld()
                        launchChunk(operation, fromContinue = true)
                    },
                ) { Text(t("Continue", "Lanjutkan")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    awaiting = null
                    consent.clearHeld()
                    toastReceipt(state.done, 0, state.remaining, state.total)
                    finish(DeleteResult(false, true, state.done, state.total))
                }) { Text(t("Stop here", "Berhenti di sini")) }
            },
        )
    }

    return remember(owner, consent) {
        { items, permanent, verifyTrash ->
            when {
                items.isEmpty() -> Unit
                consent.busy || launching -> Toast.makeText(
                    context, consentBusyText(), Toast.LENGTH_LONG,
                ).show()
                awaiting != null -> Toast.makeText(
                    context,
                    t(
                        "Finish or stop the partly done deletion first.",
                        "Selesaikan atau hentikan penghapusan yang sebagian dulu.",
                    ),
                    Toast.LENGTH_LONG,
                ).show()
                else -> {
                    val snapshot = items.distinctBy { it.uri }
                    if (snapshot.all(::frameworkCanManageMedia)) {
                        launchChunk(DeleteProgress(snapshot, permanent, verifyTrash), fromContinue = false)
                    } else {
                        finish(DeleteResult(false, false, 0, snapshot.size))
                    }
                }
            }
        }
    }
}

/** Shared single/batch deletion UX, independent of the viewer or grid that requested it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberGalleryDeletion(
    owner: String,
    settings: RayaSettings,
    onChanged: (Boolean) -> Unit,
    forcePermanent: Boolean = false,
    authorize: (List<MediaItem>) -> Boolean = { true },
): (List<MediaItem>) -> Unit {
    val context = LocalContext.current
    val permanent = forcePermanent || settings.deleteBehavior == DeleteBehavior.Permanent
    val ask = settings.deleteBehavior.requiresGalleryConfirmation(settings.confirmMoveToTrash, forcePermanent)
    var pending by remember(permanent, ask) { mutableStateOf<Pair<List<MediaItem>, Boolean>?>(null) }
    val run = rememberDeletionRunner(owner, authorize = authorize) { result ->
        if (result.attempted) onChanged(result.complete)
        if (!result.complete && result.attempted && result.total <= REQUEST_CHUNK) {
            Toast.makeText(context, t("Some items may not have changed.", "Sebagian item mungkin belum diproses."), Toast.LENGTH_SHORT).show()
        }
    }
    pending?.let { (items, permanent) ->
        if (permanent) {
            // Hapus permanen: action sheet kartu grup + Batal terpisah.
            // Pindah ke Sampah tetap alert biasa di bawah.
            ModalBottomSheet(
                onDismissRequest = { pending = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                t("Delete permanently?", "Hapus permanen?"),
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)
                                    .semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                t(
                                    "${items.size} items will be deleted and cannot be restored.",
                                    "${items.size} item akan dihapus dan tidak bisa dipulihkan.",
                                ),
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .56f),
                            )
                            Text(
                                t("Delete permanently", "Hapus permanen"),
                                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                    .clickable(role = Role.Button) {
                                        pending = null; run(items, permanent, false)
                                    }
                                    .padding(vertical = 16.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        onClick = { pending = null },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            t("Cancel", "Batal"),
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .padding(vertical = 16.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        } else RayaAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(t("Move to Trash?", "Pindahkan ke Sampah?")) },
            text = {
                Text(
                    t(
                        "${items.size} items can be restored from Android Trash.",
                        "${items.size} item bisa dipulihkan dari Sampah Android.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { pending = null; run(items, permanent, false) }) {
                    Text(t("Move to Trash", "Pindahkan ke Sampah"))
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(t("Cancel", "Batal")) } },
        )
    }
    return remember(context, ask, permanent, run) {
        { items ->
            if (items.isNotEmpty()) {
                if (items.any { !frameworkCanManageMedia(it) }) {
                    Toast.makeText(
                        context,
                        t("Raya cannot delete this selection from its provider.", "Raya tidak bisa menghapus pilihan ini dari penyedianya."),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else if (ask || items.any(MediaItem::trashed)) pending = items.toList() to permanent
                else run(items, false, false)
            }
        }
    }
}

/** Exact reviewed revisions, not merely URI keys. The whole review must
 * match before first confirmation; subsequent chunks require their own rows. */
internal fun <T, K> trashReviewMatches(
    reviewed: List<T>, current: List<T>, fullAccess: Boolean, exact: Boolean = true,
    key: (T) -> K,
): Boolean {
    if (!fullAccess || reviewed.isEmpty() || exact && reviewed.size != current.size) return false
    val currentByKey = current.associateBy(key)
    return reviewed.all { currentByKey[key(it)] == it }
}

@Composable
internal fun CollectionDeleteDialog(
    name: String,
    items: List<MediaItem>,
    allowTrashContents: Boolean,
    accessesEntireLibrary: Boolean,
    onDismiss: () -> Unit,
    onDeleteCollection: () -> Unit,
    onMediaChanged: () -> Unit,
) {
    // Freeze the exact reviewed URIs only when the current library is ready.
    // Recomposition (permission changes, source updates) cannot add members.
    var reviewed by remember(name) { mutableStateOf<List<MediaItem>?>(null) }
    val candidates = remember(items) { items.filterNot(MediaItem::trashed).distinctBy { it.uri } }
    val snapshot = reviewed.orEmpty()
    val eligible = allowTrashContents && accessesEntireLibrary && candidates.isNotEmpty() &&
        candidates.all(::frameworkCanManageMedia)
    var running by remember(name) { mutableStateOf(false) }
    var incomplete by remember(name) { mutableStateOf(false) }
    var invalidated by remember(name) { mutableStateOf(false) }
    val fullAccess = allowTrashContents && accessesEntireLibrary
    val reviewCurrent = remember(snapshot, candidates, fullAccess) {
        trashReviewMatches(snapshot, candidates, fullAccess, key = MediaItem::key)
    }
    val review = reviewed != null && (running || reviewCurrent)
    // Immediately suppress stale names/actions; the effect also discards the
    // reviewed snapshot, so restoring access never revives old approval.
    LaunchedEffect(reviewed, reviewCurrent, running) {
        if (!running && reviewed != null && !reviewCurrent) {
            reviewed = null
            invalidated = true
        }
    }
    val run = rememberDeletionRunner("collection-delete-contents", authorize = { chunk ->
        trashReviewMatches(chunk, candidates, fullAccess, exact = false, key = MediaItem::key)
    }) { result ->
        running = false
        if (result.attempted) onMediaChanged()
        if (result.complete) onDeleteCollection()
        else {
            incomplete = true
            reviewed = null
        }
    }
    RayaAlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = {
            Text(if (review) t("Review items for Trash", "Tinjau isi untuk Sampah") else t("Delete collection?", "Hapus koleksi?"))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        running -> t("Waiting for Android confirmation…", "Menunggu konfirmasi Android…")
                        review -> t(
                            "${snapshot.size} items will move to Android Trash, including items also used by other collections.",
                            "${snapshot.size} item masuk Sampah Android, termasuk yang juga dipakai koleksi lain.",
                        )
                        reviewed != null && !reviewCurrent || invalidated -> t(
                            "Access or collection contents changed. Review again before moving any media.",
                            "Akses atau isi koleksi berubah. Tinjau kembali sebelum memindahkan media.",
                        )
                        incomplete -> t(
                            "The collection was kept. Check Trash for items that already moved before trying again.",
                            "Koleksi tetap ada. Cek Sampah untuk item yang sudah pindah sebelum mencoba lagi.",
                        )
                        else -> t(
                            "Delete “$name” without changing any original files.",
                            "Hapus “$name” tanpa mengubah file asli.",
                        )
                    },
                )
                if (review && reviewCurrent && !running) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                        items(snapshot, key = { it.key }) { Text(it.name, style = MaterialTheme.typography.bodyMedium) }
                    }
                } else if (!incomplete && !running && !accessesEntireLibrary) {
                    Text(
                        t("Contents cannot be moved with limited media access.", "Isi tidak bisa dipindahkan saat akses foto terbatas."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!review && !incomplete && eligible) {
                    TextButton(onClick = { invalidated = false; reviewed = candidates.toList() }) { Text(t("Review collection contents", "Tinjau isi koleksi")) }
                }
            }
        },
        confirmButton = {
            if (!running && !incomplete) {
                TextButton(
                    enabled = reviewed == null || reviewCurrent,
                    onClick = {
                        if (reviewed != null) {
                            if (reviewCurrent) {
                                running = true
                                run(snapshot, false, true)
                            }
                        } else onDeleteCollection()
                    },
                ) {
                    Text(
                        if (review) t("Move to Trash", "Pindahkan ke Sampah")
                        else t("Delete collection only", "Hapus koleksi saja"),
                    )
                }
            }
        },
        dismissButton = {
            if (!running) {
                TextButton(onClick = { if (review) reviewed = null else onDismiss() }) {
                    Text(if (review) t("Back", "Kembali") else t("Cancel", "Batal"))
                }
            }
        },
    )
}
