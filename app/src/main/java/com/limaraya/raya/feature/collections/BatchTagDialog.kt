package com.limaraya.raya.feature.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.BatchTagResult
import com.limaraya.raya.data.MAX_BATCH_TAG_ITEMS
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.OrganizeStore
import com.limaraya.raya.data.normalizeBatchTag
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Batch labels are local metadata; this dialog never changes media bytes or EXIF. */
@Composable
fun BatchTagDialog(
    vm: RayaViewModel,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { OrganizeStore(context) }
    val scope = rememberCoroutineScope()
    val current by vm.items.collectAsStateWithLifecycle()
    val meta by vm.itemMeta.collectAsStateWithLifecycle()
    val requested = remember(items) { items.distinctBy(MediaItem::key) }
    val keys = remember(requested) { requested.mapTo(HashSet()) { it.key } }
    val accessible = remember(current, requested) {
        current.filter { !it.trashed && it.key in keys }.toSet().containsAll(requested)
    }
    var tag by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BatchTagResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val clean = normalizeBatchTag(tag)
    val changedEstimate = remember(meta, clean, keys) {
        keys.count { key ->
            val tags = meta[key]?.tags.orEmpty()
            clean != null && tags.size < 32 && tags.none { it.equals(clean, true) }
        }
    }
    val valid = keys.size in 1..MAX_BATCH_TAG_ITEMS && accessible && clean != null
    fun close() {
        if (working) return
        if (result != null) onApplied() else onDismiss()
    }
    RayaAlertDialog(
        onDismissRequest = ::close,
        title = { Text(t("Add tags", "Tambah tag")) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                result?.let { completed ->
                    Text(t("${completed.changed} tagged · ${completed.alreadyTagged} already had this tag",
                        "${completed.changed} ditag · ${completed.alreadyTagged} sudah memiliki tag ini"))
                    if (completed.atLimit > 0) Text(t("${completed.atLimit} unchanged because their tag limit is full.",
                        "${completed.atLimit} tidak diubah karena batas tag penuh."), style = MaterialTheme.typography.bodySmall)
                } ?: run {
                    Text(t("Tag ${keys.size} selected items. This only changes Raya's local labels.",
                        "Beri tag pada ${keys.size} item terpilih. Hanya label lokal Raya yang berubah."),
                        style = MaterialTheme.typography.bodyMedium)
                    requested.take(3).forEach { item ->
                        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (requested.size > 3) Text(t("and ${requested.size - 3} more", "dan ${requested.size - 3} lainnya"),
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = tag, onValueChange = { tag = it.take(64); error = null },
                        enabled = !working, label = { Text(t("Tag", "Tag")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), isError = tag.isNotBlank() && clean == null)
                    if (clean != null) Text(t("$changedEstimate new labels (existing tags are preserved).",
                        "$changedEstimate label baru (tag lama tetap ada)."), style = MaterialTheme.typography.bodySmall)
                    if (!accessible) Text(t("Selection changed. Reopen this action with current files.",
                        "Pilihan berubah. Buka kembali aksi ini dengan file yang tersedia."),
                        color = MaterialTheme.colorScheme.error)
                    if (keys.size > MAX_BATCH_TAG_ITEMS) Text(t("Choose up to $MAX_BATCH_TAG_ITEMS items at a time.",
                        "Pilih maksimal $MAX_BATCH_TAG_ITEMS item sekali aksi."), color = MaterialTheme.colorScheme.error)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (working) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working && (result != null || valid),
                onClick = {
                    if (result != null) { onApplied(); return@TextButton }
                    val value = clean ?: return@TextButton
                    val live = vm.items.value.filter { !it.trashed && it.key in keys }.toSet()
                    if (!live.containsAll(requested)) {
                        error = t("Selection changed. No labels saved.", "Pilihan berubah. Tidak ada label disimpan.")
                        return@TextButton
                    }
                    working = true
                    scope.launch {
                        try {
                            result = store.addTag(keys, value)
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            error = t("Could not save labels.", "Label gagal disimpan.")
                        } finally {
                            working = false
                        }
                    }
                },
            ) { Text(if (result != null) t("Done", "Selesai") else t("Confirm tags", "Konfirmasi tag")) }
        },
        dismissButton = {
            if (result == null) TextButton(enabled = !working, onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}
