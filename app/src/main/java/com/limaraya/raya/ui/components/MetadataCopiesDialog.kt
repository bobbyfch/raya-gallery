package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.VoidBatchResult
import com.limaraya.raya.data.VoidPreviewSession
import com.limaraya.raya.data.VoidPreviewSummary
import com.limaraya.raya.data.prepareVoidPreview
import com.limaraya.raya.data.savePreparedVoidCopies
import com.limaraya.raya.data.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun MetadataCopiesDialog(
    items: List<MediaItem>,
    settings: RayaSettings,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    if (LocalMediaScopeReview.current) return
    var attempt by remember(items, settings) { mutableIntStateOf(0) }
    key(items, settings, attempt) {
        MetadataCopiesDialogContent(items, settings, onDismiss, onSaved, onRetry = { attempt++ })
    }
}

@Composable
private fun MetadataCopiesDialogContent(
    items: List<MediaItem>,
    settings: RayaSettings,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val session = remember { VoidPreviewSession() }
    DisposableEffect(session) { onDispose { session.close() } }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableIntStateOf(0) }
    var summary by remember { mutableStateOf<VoidPreviewSummary?>(null) }
    var result by remember { mutableStateOf<VoidBatchResult?>(null) }
    var failure by remember { mutableStateOf(false) }
    val total = items.size
    val final = result
    val reviewed = summary
    val canRetry = final == null && (
        (reviewed != null && reviewed.verified == 0 && (reviewed.notVerified > 0 || reviewed.limitReached > 0)) ||
            (failure && reviewed == null)
        )
    RayaAlertDialog(
        onDismissRequest = { if (!busy || reviewed == null) onDismiss() },
        title = { Text(t("Remove metadata", "Bersihkan metadata")) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    final != null -> {
                        Text(if (final.saved == 0) t("No copies saved.", "Tidak ada salinan tersimpan.")
                            else t("${final.saved} copies saved in the Raya album.", "${final.saved} salinan tersimpan di album Raya."))
                        if (final.skipped > 0 || final.failed > 0) Text(t(
                            "${final.skipped} unsupported · ${final.failed} not saved. Originals unchanged.",
                            "${final.skipped} tidak didukung · ${final.failed} gagal disimpan. Foto asli tetap utuh.",
                        ))
                    }
                    busy -> {
                        val limit = reviewed?.verified ?: total
                        LinearProgressIndicator(progress = { done.toFloat() / limit.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                        Text(if (reviewed == null) t("Preparing $done of $limit", "Menyiapkan $done dari $limit") else t("Saving $done of $limit", "Menyimpan $done dari $limit"))
                    }
                    failure -> Text(if (reviewed == null) t(
                        "Could not make copies. Try fewer photos.",
                        "Salinan gagal dibuat. Coba pilih lebih sedikit foto.",
                    ) else t(
                        "Saving stopped. Check the Raya album. Originals unchanged.",
                        "Penyimpanan terhenti. Cek album Raya. Foto asli tetap utuh.",
                    ))
                    reviewed != null -> VoidPreviewDetails(reviewed)
                    else -> Text(t(
                        "Make new photo copies without hidden details like location or camera info. The originals stay unchanged.",
                        "Buat salinan tanpa info tersembunyi seperti lokasi atau kamera. Foto asli tetap utuh.",
                    ))
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy && total > 0, onClick = {
                if (canRetry) {
                    session.close()
                    onRetry()
                } else if (final != null || failure || reviewed?.verified == 0) {
                    onDismiss()
                } else {
                    busy = true
                    done = 0
                    scope.launch {
                        try {
                            if (reviewed == null) {
                                summary = prepareVoidPreview(context, items, settings, session) { done = it }
                            } else {
                                val saved = savePreparedVoidCopies(context, session, reviewed) { done = it }
                                result = saved
                                session.close()
                                if (saved.saved > 0) onSaved()
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // A save can have published some copies already; never assert otherwise.
                            failure = true
                            if (reviewed != null) onSaved()
                            session.close()
                        } finally {
                            busy = false
                        }
                    }
                }
            }) { Text(when {
                canRetry -> t("Try again", "Coba lagi")
                final != null || failure || reviewed?.verified == 0 -> t("Done", "Selesai")
                reviewed == null -> t("Prepare copies", "Siapkan salinan")
                else -> t("Save ${reviewed.verified} copies", "Simpan ${reviewed.verified} salinan")
            }) }
        },
        dismissButton = if ((!busy || reviewed == null) && final == null && (!failure || canRetry)) ({
            TextButton(onClick = onDismiss) { Text(if (canRetry) t("Close", "Tutup") else t("Cancel", "Batal")) }
        }) else null,
    )
}
