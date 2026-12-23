package com.limaraya.raya.feature.shortcuts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Caller must pass the exact currently visible, permission-checked, unlocked
 * media, not a Vault / archive / trash / temporary external item. The live
 * callback is checked both before and after decode. Pass null in Settings to
 * manage/pin the neutral widget and remove its copy without selecting media.
 */
@Composable
internal fun PhotoWidgetDialog(
    item: MediaItem?,
    onDismiss: () -> Unit,
    isSourceCurrent: () -> Boolean = { false },
) {
    val context = LocalContext.current
    val app = context.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val currentCheck by rememberUpdatedState(isSourceCurrent)
    val latestItem by rememberUpdatedState(item)
    var installed by remember { mutableStateOf(RayaPhotoWidgetStore.installed(app)) }
    var hasPhoto by remember { mutableStateOf(RayaPhotoWidgetStore.hasPhoto(app)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val supported = remember { RayaPhotoWidgetStore.canPin(app) }
    fun refresh() {
        installed = RayaPhotoWidgetStore.installed(app)
        hasPhoto = RayaPhotoWidgetStore.hasPhoto(app)
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val allowed = item?.isWidgetPhotoEligible() == true
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t("Home screen photo", "Foto layar utama")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.52f).dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(t("This exports a small, separate copy to all Raya photo widgets. It is visible outside the app, even when Raya is locked. Choose only a photo you want others to see.",
                    "Ini membuat salinan kecil terpisah untuk semua widget Foto Raya. Foto terlihat di luar aplikasi, termasuk saat Raya terkunci. Pilih hanya foto yang boleh dilihat orang lain."))
                Text(t("Deleting the original or changing access does not remove this copy. Clear it here or remove the last photo widget. The launcher may retain cached images.",
                    "Menghapus foto asli atau mengubah akses tidak menghapus salinan ini. Bersihkan di sini atau hapus widget foto terakhir. Launcher mungkin menyimpan cache gambar."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!installed) {
                    Text(
                        if (supported) t("Add the empty widget first, then open this action again to choose a photo.",
                            "Tambahkan widget kosong dulu, lalu buka tindakan ini lagi untuk memilih foto.")
                        else t("Add Raya photo from your launcher's widget menu.",
                            "Tambahkan Foto Raya dari menu widget launcher."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (supported) Button(onClick = {
                        // Neutral pin only; cancellation never creates a photo copy.
                        val requested = RayaPhotoWidgetStore.pinNeutral(context)
                        message = if (requested) t("Finish adding the widget in your launcher.", "Selesaikan pemasangan widget di launcher.")
                            else t("Could not request the widget. Try your launcher menu.", "Widget tidak bisa diminta. Coba menu launcher.")
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(t("Add empty widget", "Tambah widget kosong"))
                    }
                } else if (item == null) {
                    Text(t("Open an ordinary photo to choose it for the widget.", "Buka foto biasa untuk memilihnya sebagai widget."))
                } else if (!allowed) {
                    Text(t("This format or media source is not supported for the widget.", "Format atau sumber media ini tidak didukung untuk widget."))
                }
                if (hasPhoto || installed) TextButton(onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val cleared = withContext(Dispatchers.IO) { RayaPhotoWidgetStore.clear(app) }
                            refresh()
                            message = if (cleared) t("Local widget photo cleared. The launcher may still have a cached image.",
                                "Salinan widget lokal dibersihkan. Launcher mungkin masih memiliki cache gambar.")
                            else t("Could not fully clear the widget. Try again or remove it.", "Widget belum sepenuhnya dibersihkan. Coba lagi atau hapus widget.")
                        } finally { busy = false }
                    }
                }, enabled = !busy) { Text(t("Clear widget photo", "Bersihkan foto widget"), color = MaterialTheme.colorScheme.error) }
                if (!installed) TextButton(onClick = ::refresh, enabled = !busy) { Text(t("Check again", "Cek lagi")) }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            if (installed && item != null && allowed) {
                Button(
                    enabled = !busy,
                    onClick = {
                        val selection = latestItem ?: return@Button
                        if (!currentCheck() || !selection.isWidgetPhotoEligible()) {
                            message = t("This photo is no longer available.", "Foto ini tidak tersedia lagi.")
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            try {
                                val bitmap = withContext(Dispatchers.IO) { decodeWidgetPhoto(app, selection) }
                                if (bitmap == null || latestItem?.key != selection.key ||
                                    latestItem?.dateAddedSec != selection.dateAddedSec || latestItem?.volumeName != selection.volumeName ||
                                    !currentCheck()) {
                                    message = t("Could not use this photo. No new widget photo was exported.",
                                        "Foto ini tidak bisa digunakan. Tidak ada foto widget baru yang diekspor.")
                                    return@launch
                                }
                                val saved = withContext(Dispatchers.IO) { RayaPhotoWidgetStore.publish(app, bitmap) {
                                    currentCheck() && latestItem == selection
                                } }
                                refresh()
                                message = if (saved) t("Photo sent to the home screen widget.", "Foto dikirim ke widget layar utama.")
                                    else t("Widget update failed. Check the launcher and try again.", "Pembaruan widget gagal. Cek launcher dan coba lagi.")
                            } finally { busy = false }
                        }
                    },
                ) { Text(t("Display photo", "Tampilkan foto")) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(t("Close", "Tutup")) } },
    )
}
