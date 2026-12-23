package com.limaraya.raya.feature.memories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.CollectionKind
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaAlertDialog
import kotlinx.coroutines.launch

@Composable
internal fun SaveMemoryCollectionDialog(
    title: String,
    items: List<MediaItem>,
    currentItems: () -> List<MediaItem>,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { RayaCollectionsStore(context) }
    val scope = rememberCoroutineScope()
    var name by remember(title) { mutableStateOf(title.take(64)) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val label = normalizedCollectionName(name)
    RayaAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(t("Save to collections", "Simpan sebagai koleksi")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    name, { name = it.take(64); error = false },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(t("Collection name", "Nama koleksi")) },
                    enabled = !saving, isError = error,
                )
                Text(t("${items.size} memories · original files stay where they are",
                    "${items.size} kenangan · berkas asli tetap di tempatnya"),
                    style = MaterialTheme.typography.bodySmall)
                if (error) Text(t("Couldn’t save. Try a different name or reopen the memory.",
                    "Gagal menyimpan. Coba nama lain atau buka ulang kenangannya."),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(enabled = label != null && !saving && items.isNotEmpty(), onClick = {
                val titleToSave = label ?: return@Button
                saving = true
                scope.launch {
                    val live = currentItems()
                    // Don't silently save a subset after permission or visibility changed.
                    val id = if (live.size == items.size)
                        store.createWithItems(titleToSave, live, kind = CollectionKind.Chapter)
                    else null
                    saving = false
                    if (id != null) onSaved() else error = true
                }
            }) { Text(if (saving) t("Saving…", "Menyimpan…") else t("Save", "Simpan")) }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(t("Cancel", "Batal")) } },
    )
}
