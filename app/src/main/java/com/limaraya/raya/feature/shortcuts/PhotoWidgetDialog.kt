package com.limaraya.raya.feature.shortcuts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The caller provides the exact ordinary, visible, permission-checked still.
 * It never selects from Vault, archive, hidden or temporary external media.
 * Settings can manage an existing copy, or place a neutral widget.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    var slots by remember { mutableStateOf<List<PhotoWidgetSlot>>(emptyList()) }
    var selectedId by remember { mutableStateOf<Int?>(null) }
    var style by remember { mutableStateOf(PhotoWidgetStyle.Rounded) }
    var initialized by remember { mutableStateOf(false) }
    var supported by remember { mutableStateOf(RayaPhotoWidgetStore.canPin(context)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pollToken by remember { mutableStateOf(0) }
    var pendingPinBefore by remember { mutableStateOf<Set<Int>?>(null) }
    var pendingPinWithPhoto by remember { mutableStateOf(false) }

    suspend fun refresh() {
        supported = RayaPhotoWidgetStore.canPin(context)
        val current = withContext(Dispatchers.IO) { RayaPhotoWidgetStore.slots(app) }
        if (current == null) {
            message = t("Couldn't read your widgets. Try again.", "Widget belum terbaca. Coba lagi.")
            return
        }
        if (!initialized || selectedId != null && current.none { it.id == selectedId }) {
            val first = current.firstOrNull { !it.hasPhoto }
                ?: current.firstOrNull().takeIf { item == null || !supported }
            selectedId = first?.id
            style = first?.style ?: style
            initialized = true
        }
        slots = current
        pendingPinBefore?.let { previous ->
            val added = current.firstOrNull { it.id !in previous && (!pendingPinWithPhoto || it.hasPhoto) }
            if (added != null) {
                pendingPinBefore = null
                message = if (pendingPinWithPhoto) t("Photo widget added.", "Widget foto sudah terpasang.")
                    else t("Widget added. Choose a photo in Raya.", "Widget terpasang. Pilih foto di Raya.")
                selectedId = added.id
                style = added.style
            }
        }
    }
    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(pollToken) {
        if (pollToken > 0) {
            repeat(16) {
                delay(750)
                if (pendingPinBefore != null) refresh()
            }
            if (pendingPinBefore != null) {
                message = t("Widget not visible yet? Add Raya photo from your home screen's widget menu.",
                    "Widget belum muncul? Tambah Foto Raya dari menu widget layar utama.")
            }
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { refresh() }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val slot = slots.firstOrNull { it.id == selectedId }
    val allowed = item?.isWidgetPhotoEligible() == true
    val mayChooseStyle = allowed || slot?.hasPhoto == true
    val canConfirm = initialized && !busy && when {
        item != null && !allowed -> false
        selectedId == null -> supported
        item != null -> slot != null
        else -> slot?.hasPhoto == true && slot.style != style
    }
    val confirmation = when {
        selectedId == null -> t("Add widget", "Tambah widget")
        item != null -> t("Set photo", "Pasang foto")
        else -> t("Save shape", "Simpan bentuk")
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t("Photo widget", "Widget foto")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.58f).dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Keep the independent home-screen export visible/locked boundary explicit.
                Text(t("Choose a photo to show on your home screen.", "Pilih foto untuk layar utama."),
                    style = MaterialTheme.typography.bodyMedium)
                if (slots.isNotEmpty()) {
                    Text(t("Widget", "Widget"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        slots.forEachIndexed { index, entry ->
                            FilterChip(selected = selectedId == entry.id, enabled = !busy, onClick = {
                                selectedId = entry.id; style = entry.style; message = null
                            }, label = {
                                Text(if (entry.hasPhoto) t("Photo ${index + 1}", "Foto ${index + 1}")
                                    else t("Empty ${index + 1}", "Kosong ${index + 1}"))
                            })
                        }
                        if (supported) FilterChip(selected = selectedId == null, enabled = !busy,
                            onClick = { selectedId = null; message = null },
                            label = { Text(t("New widget", "Widget baru")) })
                    }
                }
                if (mayChooseStyle) {
                    Text(t("Shape", "Bentuk"), style = MaterialTheme.typography.labelLarge)
                    PhotoWidgetStyle.entries.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { choice ->
                                WidgetShapeChoice(choice, selected = style == choice, enabled = !busy,
                                    modifier = Modifier.weight(1f)) { style = choice }
                            }
                        }
                    }
                }
                if (item != null && !allowed) {
                    Text(t("Choose an ordinary photo.", "Pilih foto biasa."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (item == null) {
                    Text(t("To change the photo, open it in Raya and choose Info › Widget.",
                        "Untuk mengganti foto, buka Info foto › Widget."),
                        style = MaterialTheme.typography.bodyMedium)
                }
                if (!supported) {
                    Text(t("Add Raya photo from your home screen's widget menu, then select a photo here.",
                        "Tambah Foto Raya dari menu widget layar utama, lalu pilih foto di Raya."),
                        style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { scope.launch { refresh() } }, enabled = !busy) {
                        Text(t("Refresh", "Muat ulang"))
                    }
                }
                if (allowed || slot?.hasPhoto == true) {
                    Text(t("The copy stays visible when Raya is locked or the original is deleted. Clear it here.",
                        "Salinan tetap terlihat saat Raya terkunci atau foto asli dihapus. Hapus di sini."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (slot?.hasPhoto == true) TextButton(onClick = {
                    val id = slot.id
                    busy = true
                    scope.launch {
                        try {
                            val cleared = withContext(Dispatchers.IO) { RayaPhotoWidgetStore.clear(app, id) }
                            refresh()
                            message = if (cleared) t("Photo cleared. Your launcher may retain an old image.",
                                "Foto dihapus. Layar utama mungkin masih menyimpan gambar lama.")
                            else t("Couldn't clear the photo. Try again.", "Foto belum terhapus. Coba lagi.")
                        } finally { busy = false }
                    }
                }, enabled = !busy) { Text(t("Remove widget photo", "Hapus foto widget"), color = MaterialTheme.colorScheme.error) }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            if (canConfirm || busy) Button(enabled = canConfirm, onClick = {
                val id = selectedId
                val chosenStyle = style
                val selection = latestItem
                if (selection != null && (!currentCheck() || !selection.isWidgetPhotoEligible())) {
                    message = t("This photo is no longer available.", "Foto ini tidak tersedia lagi.")
                    return@Button
                }
                busy = true
                scope.launch {
                    try {
                        if (selection != null) {
                            val bitmap = withContext(Dispatchers.IO) { decodeWidgetPhoto(app, selection) }
                            if (bitmap == null || latestItem != selection || !currentCheck()) {
                                bitmap?.recycle()
                                message = t("Couldn't use this photo.", "Foto ini tidak bisa dipakai.")
                                return@launch
                            }
                            if (id == null) {
                                val requested = RayaPhotoWidgetStore.requestPin(context, bitmap, chosenStyle,
                                    pinValidation = {
                                        // Revalidate both Raya scope and OS media access on the callback worker.
                                        // The URI is never sent to the launcher or persisted with the request.
                                        currentCheck() && latestItem == selection && runCatching {
                                            app.contentResolver.openFileDescriptor(selection.uri, "r")?.use { true } ?: false
                                        }.getOrDefault(false)
                                    }) { currentCheck() && latestItem == selection }
                                message = if (requested) t("Finish adding the widget on your home screen.",
                                    "Selesaikan penambahan di layar utama.")
                                else t("Try the home screen's widget menu.", "Coba lewat menu widget layar utama.")
                                if (requested) {
                                    pendingPinBefore = slots.map { it.id }.toSet()
                                    pendingPinWithPhoto = true
                                    pollToken++
                                } else bitmap.recycle()
                            } else {
                                val saved = withContext(Dispatchers.IO) {
                                    RayaPhotoWidgetStore.publish(app, id, bitmap, chosenStyle) {
                                        currentCheck() && latestItem == selection
                                    }
                                }
                                bitmap.recycle()
                                message = if (saved) t("Photo sent to the widget.", "Foto dikirim ke widget.")
                                else t("Couldn't update the widget.", "Widget belum terbarui.")
                            }
                        } else if (id == null) {
                            val requested = RayaPhotoWidgetStore.requestPin(context, null, chosenStyle) { true }
                            message = if (requested) t("Finish adding the widget on your home screen.",
                                "Selesaikan penambahan di layar utama.")
                            else t("Try the home screen's widget menu.", "Coba lewat menu widget layar utama.")
                            if (requested) {
                                pendingPinBefore = slots.map { it.id }.toSet()
                                pendingPinWithPhoto = false
                                pollToken++
                            }
                        } else {
                            val updated = withContext(Dispatchers.IO) { RayaPhotoWidgetStore.restyle(app, id, chosenStyle) }
                            message = if (updated) t("Shape updated.", "Bentuk diperbarui.")
                            else t("Couldn't update the widget.", "Widget belum terbarui.")
                        }
                        refresh()
                    } finally { busy = false }
                }
            }) { Text(if (busy) t("Working…", "Memproses…") else confirmation) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(t("Close", "Tutup")) } },
    )
}

@Composable
private fun WidgetShapeChoice(style: PhotoWidgetStyle, selected: Boolean, enabled: Boolean,
                              modifier: Modifier = Modifier, onClick: () -> Unit) {
    val label = when (style) {
        PhotoWidgetStyle.Rounded -> t("Classic", "Klasik")
        PhotoWidgetStyle.Bloom -> t("Raya Bloom", "Kelopak Raya")
        PhotoWidgetStyle.Circle -> t("Circle", "Lingkaran")
        PhotoWidgetStyle.Print -> t("Print", "Cetak")
    }
    val colors = MaterialTheme.colorScheme
    val tint = if (selected) colors.primary else colors.primary.copy(alpha = 0.65f)
    Surface(
        modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (selected) 2.dp else 1.dp,
            if (selected) colors.primary else colors.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Canvas(Modifier.size(42.dp)) {
                when (style) {
                    PhotoWidgetStyle.Rounded -> drawRoundRect(tint, cornerRadius = CornerRadius(size.minDimension * 0.13f))
                    PhotoWidgetStyle.Circle -> drawCircle(tint)
                    PhotoWidgetStyle.Bloom -> {
                        val path = Path()
                        for (step in 0..180) {
                            val angle = (step * 2.0 * PI / 180.0) - PI / 2.0
                            val r = size.minDimension * 0.48 * bloomWidgetRadius(angle)
                            val x = center.x + (r * cos(angle)).toFloat()
                            val y = center.y + (r * sin(angle)).toFloat()
                            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                        drawPath(path, tint)
                    }
                    PhotoWidgetStyle.Print -> {
                        val w = size.width * 0.8f
                        val start = (size.width - w) / 2f
                        drawRoundRect(Color.White, topLeft = Offset(start, 0f), size = Size(w, size.height),
                            cornerRadius = CornerRadius(2.dp.toPx()))
                        val inset = w * 0.055f
                        drawRect(tint, topLeft = Offset(start + inset, inset),
                            size = Size(w - 2 * inset, size.height * 0.81f - inset))
                    }
                }
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
