package com.limaraya.raya.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedLookVariantsDialog(
    item: MediaItem,
    source: EditorDraftSource,
    current: EditorState,
    onApply: (EditorState) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestCurrent by rememberUpdatedState(current)
    val latestApply by rememberUpdatedState(onApply)
    var session by remember(item.key, source) { mutableStateOf<SavedLookVariants.Session?>(null) }
    var values by remember(item.key, source) { mutableStateOf<List<SavedLookVariant>?>(null) }
    var loaded by remember(item.key, source) { mutableStateOf(false) }
    var busy by remember(item.key, source) { mutableStateOf(false) }
    var name by remember(item.key, source) { mutableStateOf("") }
    var problem by remember(item.key, source) { mutableStateOf<String?>(null) }
    var confirmDelete by remember(item.key, source) { mutableStateOf<SavedLookVariant?>(null) }
    LaunchedEffect(item.key, source) {
        val opened = SavedLookVariants.open(context, item, source)
        session = opened
        values = opened?.read()
        loaded = true
    }
    fun write(next: List<SavedLookVariant>?, after: () -> Unit = {}) {
        val currentValues = values ?: return
        val active = session ?: return
        if (busy) return
        if (next == null) {
            problem = t("Choose a unique name or remove an old variation.", "Pilih nama yang berbeda atau hapus variasi lama.")
            return
        }
        busy = true
        problem = null
        scope.launch {
            try {
                if (active.replace(currentValues, next)) { values = next; after() }
                else {
                    values = active.read()
                    problem = t("Couldn't save. The original may have changed or storage is full.", "Gagal menyimpan. Foto asli mungkin berubah atau penyimpanan penuh.")
                }
            } finally { busy = false }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        val limit = (LocalConfiguration.current.screenHeightDp * .80f).dp
        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = limit).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(t("Edit variations", "Variasi edit"), style = MaterialTheme.typography.titleLarge)
                Text(t("Save different edits without copies. Apply to preview; Undo takes you back.",
                    "Simpan variasi edit tanpa salinan. Terapkan untuk melihat hasil, lalu Urungkan jika ingin kembali."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!loaded || busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (loaded && values == null) item {
                Text(t("Variations aren't available for this original.", "Variasi tidak tersedia untuk foto asli ini."),
                    color = MaterialTheme.colorScheme.error)
            }
            if (loaded && values != null) {
                item {
                    OutlinedTextField(
                        value = name, onValueChange = { if (it.length <= 40) name = it },
                        label = { Text(t("Variation name", "Nama variasi")) },
                        enabled = !busy && values.orEmpty().size < SAVED_LOOK_VARIANT_LIMIT,
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                    )
                    Button(
                        onClick = { values?.let { write(addSavedLookVariant(it, name, latestCurrent)) { name = "" } } },
                        enabled = !busy && recipeName(name) != null && values.orEmpty().size < SAVED_LOOK_VARIANT_LIMIT &&
                            values.orEmpty().none { it.name.equals(name.trim(), true) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) { Text(t("Save current edit", "Simpan edit sekarang")) }
                    Text("${values.orEmpty().size}/$SAVED_LOOK_VARIANT_LIMIT",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (values.orEmpty().isEmpty()) item {
                    Text(t("No saved variations yet", "Belum ada variasi tersimpan"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(values.orEmpty(), key = { it.id }) { row ->
                    val available = remember(row) { row.snapshot() != null }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(row.name, style = MaterialTheme.typography.titleSmall)
                            if (!available) Text(t("Missing preset or LUT", "Preset atau LUT tidak tersedia"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(enabled = available && !busy, onClick = {
                            val active = session ?: return@TextButton
                            busy = true
                            problem = null
                            scope.launch {
                                try {
                                    val state = active.apply(row.id)
                                    if (state != null) latestApply(state)
                                    else problem = t("This variation is no longer available.", "Variasi ini tidak lagi tersedia.")
                                } finally { busy = false }
                            }
                        }) { Text(t("Apply", "Terapkan")) }
                        IconButton(onClick = { confirmDelete = row }, enabled = !busy) {
                            RayaIcon(R.drawable.ic_raya_trash_regular, t("Delete variation", "Hapus variasi"))
                        }
                    }
                    HorizontalDivider()
                }
            }
            problem?.let { text -> item { Text(text, color = MaterialTheme.colorScheme.error) } }
            item { TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(t("Done", "Selesai"))
            } }
        }
    }
    confirmDelete?.let { selected ->
        RayaAlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(t("Delete variation?", "Hapus variasi?")) },
            text = { Text(t("The original photo and current edit stay unchanged.", "Foto asli dan edit sekarang tetap utuh.")) },
            confirmButton = { TextButton(onClick = {
                confirmDelete = null
                values?.let { write(it.filterNot { row -> row.id == selected.id }) }
            }) { Text(t("Delete variation", "Hapus variasi")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(t("Cancel", "Batal")) } },
        )
    }
}
