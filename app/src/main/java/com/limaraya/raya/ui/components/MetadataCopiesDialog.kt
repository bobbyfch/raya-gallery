package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.limaraya.raya.data.saveVoidCopies
import com.limaraya.raya.data.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MetadataCopiesDialog(
    items: List<MediaItem>,
    settings: RayaSettings,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<VoidBatchResult?>(null) }
    val total = items.size
    val final = result
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t("Remove metadata", "Bersihkan metadata")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    final != null -> {
                        Text(t("${final.saved} copies saved in Pictures/Raya.", "${final.saved} salinan disimpan di Pictures/Raya."))
                        if (final.skipped > 0 || final.failed > 0) Text(t(
                            "${final.skipped} unsupported · ${final.failed} not verified",
                            "${final.skipped} tidak didukung · ${final.failed} tidak lolos pemeriksaan",
                        ))
                    }
                    busy -> {
                        LinearProgressIndicator(progress = { done.toFloat() / total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                        Text(t("$done of $total checked", "$done dari $total diperiksa"))
                    }
                    else -> Text(t(
                        "Make clean copies in Pictures/Raya. The originals stay untouched. Only supported still photos can be saved.",
                        "Buat salinan bersih di Pictures/Raya. File asli tetap utuh. Hanya foto diam yang didukung.",
                    ))
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy && total > 0, onClick = {
                if (final != null) {
                    onDismiss()
                } else {
                    busy = true
                    scope.launch {
                        try {
                            val saved = saveVoidCopies(context, items, settings) { done = it }
                            withContext(Dispatchers.Main.immediate) {
                                result = saved
                                if (saved.saved > 0) onSaved()
                            }
                        } finally {
                            busy = false
                        }
                    }
                }
            }) { Text(if (final != null) t("Done", "Selesai") else t("Save copies", "Simpan salinan")) }
        },
        dismissButton = if (!busy && final == null) ({ TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) } }) else null,
    )
}
