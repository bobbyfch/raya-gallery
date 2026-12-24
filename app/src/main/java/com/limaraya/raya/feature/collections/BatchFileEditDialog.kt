package com.limaraya.raya.feature.collections

import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.clearJournal
import com.limaraya.raya.ui.components.consentBusyText
import com.limaraya.raya.ui.components.consentReceiptText
import com.limaraya.raya.ui.components.launchJournaled
import com.limaraya.raya.ui.components.rememberBrokerConsent
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class BatchFileSession(val items: List<MediaItem>) {
    var result: List<BatchFileOutcome>? = null
    var error: String? = null
    var copyMode: Boolean = true
    var input: String = ""
}

@Composable
fun BatchFileEditDialog(
    vm: RayaViewModel,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
    reopenOwner: String = "batch-file-date",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val requested = remember(items) { items.distinctBy(MediaItem::key) }
    val requestedKeys = remember(requested) { requested.mapTo(HashSet()) { it.key } }
    val sessionHost = LocalRayaDocumentPicker.current
    val session = remember {
        sessionHost?.peekSessionDraft<BatchFileSession>(reopenOwner)
            ?.takeIf { it.items.map(MediaItem::key) == items.map(MediaItem::key) }
            ?: BatchFileSession(items)
    }
    fun saveSession() {
        sessionHost?.putSessionDraft(reopenOwner, session)
        sessionHost?.markReopen(reopenOwner)
    }
    fun closeDialog(applied: Boolean = false) {
        sessionHost?.clearSession(reopenOwner)
        if (applied) onApplied() else onDismiss()
    }
    var copyMode by remember { mutableStateOf(session.copyMode) }
    var input by remember { mutableStateOf(session.input) }
    var busy by remember { mutableStateOf(false) }
    var pendingDate by remember { mutableStateOf<Long?>(null) }
    var grantedDate by remember { mutableStateOf<Long?>(null) }
    val scopeReviewing = LocalMediaScopeReview.current
    var result by remember { mutableStateOf(session.result) }
    var error by remember { mutableStateOf(session.error) }
    val plan = remember(input, requested) {
        requested.mapIndexedNotNull { index, item ->
            numberedCopyName(input, item.name, index + 1)?.let { BatchFileTarget(item, it) }
        }
    }
    val date = remember(input) { batchDateValue(input) }
    val validCount = requested.size in 1..MAX_BATCH_FILE_ITEMS
    val fits = remember(requested) {
        requested.all { it.sizeBytes in 1..MAX_BATCH_COPY_BYTES } &&
            requested.size <= MAX_BATCH_FILE_ITEMS && requested.sumOf { it.sizeBytes } <= MAX_BATCH_COPY_BYTES
    }
    // The provider revalidates generation, identity and path individually again after consent.
    fun stillSelected(): Boolean = vm.items.value.filter { !it.trashed && it.key in requestedKeys }.toSet().containsAll(requested)
    // Broker consent above the lock gate; the agreed date rides the
    // draft slot and a journal entry covers process death mid-consent.
    lateinit var grant: com.limaraya.raya.ui.components.BrokerConsent
    grant = rememberBrokerConsent("batch-file-date") { approved, token ->
        val agreedDate = grant.takeDraft<Long>(token) ?: pendingDate
        pendingDate = null
        if (!approved || agreedDate == null) {
            grant.clearJournal(context)
            busy = false
            error = t("Android did not authorize changes. ", "Android tidak mengizinkan perubahan. ") +
                consentReceiptText(0, requested.size, 0, requested.size)
            session.error = error; session.copyMode = false; saveSession()
        } else {
            // Keep authorization separate from execution; the granted
            // effect below revalidates selection and scope review.
            copyMode = false
            grantedDate = agreedDate
        }
    }
    // Busy follows the broker so a lock/recompose cannot re-enable the
    // action while its consent result is still waiting below auth.
    val brokerBusy = grant.busy
    LaunchedEffect(brokerBusy) { if (brokerBusy) busy = true }
    LaunchedEffect(grantedDate, scopeReviewing) {
        val agreedDate = grantedDate ?: return@LaunchedEffect
        if (scopeReviewing) return@LaunchedEffect
        // Give the resume permission observer its turn. The reviewed scope is
        // the effect's key, so a new review cancels this delay and restarts it.
        delay(120)
        grantedDate = null
        if (!stillSelected()) {
            grant.clearJournal(context)
            busy = false
            error = t("Selection changed. ", "Pilihan berubah. ") +
                consentReceiptText(0, requested.size, 0, requested.size)
        } else scope.launch {
            try {
                result = applyBatchDate(context, requested, agreedDate)
                session.result = result; session.error = null; session.copyMode = false
                saveSession()
                grant.clearJournal(context)
                vm.refresh()
            } catch (cancelled: CancellationException) {
                val receipt = t(
                    "Date operation interrupted. Check the affected files before retrying. ",
                    "Operasi tanggal terhenti. Periksa file sebelum mencoba lagi. ",
                ) + consentReceiptText(0, requested.size, 0, requested.size)
                session.error = receipt; session.copyMode = false; saveSession()
                grant.depositReceipt(receipt)
                throw cancelled
            }
            catch (_: Exception) {
                grant.clearJournal(context)
                error = t("Date operation interrupted. Check the affected files before retrying.", "Operasi tanggal terhenti. Periksa file sebelum mencoba lagi.")
                vm.refresh()
            } finally { busy = false }
        }
    }
    // Hide content while permissions are being reviewed, but do not dispose the
    // ActivityResult registration, the granted date, or its coroutine scope.
    if (scopeReviewing) return
    fun close() {
        if (busy) return
        closeDialog(applied = result != null)
    }
    RayaAlertDialog(
        onDismissRequest = ::close,
        title = { Text(t("Batch file edits", "Edit file sekaligus")) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val completed = result
                if (completed != null) {
                    Text(t("${completed.count { it.status == BatchFileStatus.Changed }} verified · ${completed.size} requested",
                        "${completed.count { it.status == BatchFileStatus.Changed }} terverifikasi · ${completed.size} diminta"))
                    completed.filter { it.status != BatchFileStatus.Changed }.forEach { outcome ->
                        val status = when (outcome.status) {
                            BatchFileStatus.Unchanged -> t("Already correct", "Sudah sesuai")
                            BatchFileStatus.Conflict -> t("Name occupied; skipped", "Nama sudah ada; dilewati")
                            BatchFileStatus.SourceChanged -> t("Source changed or not accessible", "Sumber berubah atau tidak dapat diakses")
                            BatchFileStatus.Unverified -> t("Failed or not verified; check file", "Gagal atau belum terverifikasi; periksa file")
                            BatchFileStatus.Changed -> t("Verified", "Terverifikasi")
                        }
                        Text("${outcome.item.name}: $status", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text(t("${requested.size} selected", "${requested.size} dipilih"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = copyMode, enabled = !busy, onClick = { if (!copyMode) { copyMode = true; input = ""; error = null } },
                            label = { Text(t("Named copies", "Salinan bernama")) })
                        FilterChip(selected = !copyMode, enabled = !busy, onClick = { if (copyMode) { copyMode = false; input = ""; error = null } },
                            label = { Text(t("Date", "Tanggal")) })
                    }
                    Text(if (copyMode) t("Create numbered copies in Raya. Originals stay unchanged; existing names are skipped.",
                        "Buat salinan bernomor di Raya. File asli tetap utuh; nama yang sudah ada dilewati.")
                    else t("Set the gallery date to 12:00 for all selected files. Original dates in the files stay; Android may reset the gallery date.",
                        "Atur tanggal galeri ke pukul 12.00. Tanggal dalam file tetap utuh; Android bisa mengembalikan tanggal galeri."),
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = input, onValueChange = { input = it.take(64); error = null },
                        label = { Text(if (copyMode) t("Name prefix", "Awalan nama") else "YYYY-MM-DD") },
                        enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    if (copyMode) {
                        plan.take(5).forEach { target ->
                            Text("${target.item.name} → ${target.name}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (plan.size > 5) Text(t("… and ${plan.size - 5} more", "… dan ${plan.size - 5} lainnya"))
                        if (!fits) Text(t("Copies require known sizes and a total of at most 4 GiB.", "Salinan memerlukan ukuran yang diketahui dan total maksimal 4 GiB."),
                            color = MaterialTheme.colorScheme.error)
                    } else date?.let { Text(fullDateLabel(it), style = MaterialTheme.typography.bodySmall) }
                    if (!validCount) Text(t("Select 1–$MAX_BATCH_FILE_ITEMS files.", "Pilih 1–$MAX_BATCH_FILE_ITEMS file."), color = MaterialTheme.colorScheme.error)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (busy) CircularProgressIndicator()
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (result != null ||
                validCount && if (copyMode) fits && plan.size == requested.size else date != null),
                onClick = {
                    if (result != null) { closeDialog(applied = true); return@TextButton }
                    if (!stillSelected()) {
                        error = t("Selection changed. Reopen this action.", "Pilihan berubah. Buka kembali aksi ini.")
                        return@TextButton
                    }
                    busy = true
                    error = null
                    session.copyMode = copyMode; session.input = input
                    session.result = null; session.error = null; saveSession()
                    if (copyMode) scope.launch {
                        try {
                            result = copyBatchFiles(context, plan)
                            session.result = result; saveSession()
                            vm.refresh()
                        } catch (cancelled: CancellationException) {
                            val receipt = t(
                                "Copy interrupted. Check the destination before retrying. ",
                                "Salinan terhenti. Periksa folder tujuan sebelum mencoba lagi. ",
                            ) + consentReceiptText(0, requested.size, 0, requested.size)
                            session.error = receipt; saveSession()
                            grant.depositReceipt(receipt)
                            throw cancelled
                        }
                        catch (_: Exception) {
                            error = t("Copy interrupted. Check the destination before retrying.", "Salinan terhenti. Periksa folder tujuan sebelum mencoba lagi.")
                            vm.refresh()
                        } finally { busy = false }
                    } else scope.launch {
                        try {
                            val request = requestBatchDateWrite(context, requested)
                            if (request == null) {
                                busy = false
                                error = t("Cannot verify the selected files or request Android write access.", "File terpilih tidak dapat diverifikasi atau izin tulis Android tidak tersedia.")
                            } else {
                                pendingDate = date
                                val launched = grant.launchJournaled(
                                    context,
                                    ConsentJournalEntry(
                                        "batch-file-date", 0, requested.size,
                                        requested.map {
                                            ConsentCheck(
                                                it.uri.toString(),
                                                ConsentCheckKind.Date, date.toString(),
                                            )
                                        },
                                    ),
                                    IntentSenderRequest.Builder(request.intentSender).build(),
                                    draftPayload = date,
                                )
                                if (!launched) {
                                    pendingDate = null
                                    busy = false
                                    error = consentBusyText()
                                }
                            }
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) {
                            busy = false
                            pendingDate = null
                            error = t("Could not request Android write access.", "Tidak dapat meminta izin tulis Android.")
                        }
                    }
                }) { Text(if (result != null) t("Done", "Selesai") else if (copyMode) t("Create copies", "Buat salinan") else t("Request date change", "Minta ubah tanggal")) }
        },
        dismissButton = { if (result == null) TextButton(enabled = !busy, onClick = { closeDialog() }) { Text(t("Cancel", "Batal")) } },
    )
}
