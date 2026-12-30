package com.limaraya.raya.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EditorExportSheet(
    onExport: (EditorExportOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var formatName by rememberSaveable { mutableStateOf(EditorExportFormat.Jpeg.name) }
    var edge by rememberSaveable { mutableIntStateOf(0) }
    var quality by rememberSaveable { mutableIntStateOf(95) }
    var keepDate by rememberSaveable { mutableStateOf(false) }
    val format = EditorExportFormat.entries.firstOrNull { it.name == formatName } ?: EditorExportFormat.Jpeg
    val current = EditorExportOptions(format, edge, quality, keepDate)
    val builtIn = EditorExportProfile.entries.any { it.options == current }
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<EditorExportOptions?>(null) }
    var profileReady by remember { mutableStateOf(false) }
    var profileBusy by remember { mutableStateOf(false) }
    var profileFailed by remember { mutableStateOf(false) }
    LaunchedEffect(app) {
        saved = withContext(Dispatchers.IO) {
            runCatching { decodeEditorExportProfile(app.getSharedPreferences("editor_export_profiles", 0)
                .getString("custom", null)) }.getOrNull()
        }
        profileReady = true
    }
    fun applyProfile(options: EditorExportOptions) {
        formatName = options.format.name; edge = options.maxEdge
        quality = options.quality; keepDate = options.keepCameraDate
    }
    fun persistProfile(options: EditorExportOptions?) {
        profileBusy = true
        profileFailed = false
        scope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    runCatching {
                        val editor = app.getSharedPreferences("editor_export_profiles", 0).edit()
                        if (options == null) editor.remove("custom")
                        else editor.putString("custom", encodeEditorExportProfile(options))
                        editor.commit()
                    }.getOrDefault(false)
                }
                if (success) saved = options else profileFailed = true
            } finally { profileBusy = false }
        }
    }
    val config = LocalConfiguration.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 480.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxHeight < 400.dp
            Column(Modifier.fillMaxWidth().heightIn(max = minOf(maxHeight, config.screenHeightDp.dp))) {
                // The options can scroll independently; saving is always visible.
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                ) {
                    Text(t("Save a copy", "Simpan salinan"), style = MaterialTheme.typography.titleLarge)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(t("Export profile", "Profil ekspor"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorExportProfile.entries.forEach { profile ->
                            val label = when (profile) {
                                EditorExportProfile.Full -> t("Full quality", "Kualitas penuh")
                                EditorExportProfile.Share -> t("Share", "Bagikan")
                                EditorExportProfile.Small -> t("Small file", "File kecil")
                            }
                            FilterChip(selected = current == profile.options, onClick = { applyProfile(profile.options) },
                                label = { Text(label) })
                        }
                        saved?.let { custom ->
                            FilterChip(selected = !builtIn && current == custom, onClick = { applyProfile(custom) },
                                label = { Text(t("My profile", "Profil saya")) })
                        }
                    }
                    Text(t("Format", "Format"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorExportFormat.entries.forEach {
                            FilterChip(selected = format == it, onClick = { formatName = it.name }, label = { Text(it.label) })
                        }
                    }
                    Text(t("Longest edge", "Sisi terpanjang"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 2048, 1280).forEach {
                            FilterChip(selected = edge == it, onClick = { edge = it }, label = {
                                Text(if (it == 0) t("Full size", "Ukuran penuh") else "$it px")
                            })
                        }
                    }
                    Text(t("Full size follows the device’s memory limit.", "Ukuran penuh mengikuti batas memori HP."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val qualityLabel = t("Quality", "Kualitas")
                    Text("$qualityLabel · $quality%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = quality.toFloat(),
                        onValueChange = { quality = it.roundToInt() },
                        valueRange = 40f..100f,
                        steps = 11,
                        modifier = Modifier.semantics { contentDescription = qualityLabel },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val label = t("Keep camera date", "Simpan tanggal kamera")
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                            Text(t("If a date exists. Location and other camera metadata stay out.",
                                "Jika tanggal tersedia. Lokasi dan metadata kamera lain tidak disalin."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = keepDate, onCheckedChange = { keepDate = it },
                            modifier = Modifier.semantics { contentDescription = label })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = profileReady && !profileBusy && saved != current && !builtIn,
                            onClick = { persistProfile(current) }) {
                            Text(if (saved == null) t("Save profile", "Simpan profil") else t("Update profile", "Perbarui profil"))
                        }
                        if (saved != null) TextButton(enabled = !profileBusy, onClick = { persistProfile(null) }) {
                            Text(t("Remove profile", "Hapus profil"))
                        }
                    }
                    if (profileFailed) Text(t("Couldn't save profile.", "Profil tidak tersimpan."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Button(
                    onClick = { onExport(current) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
                        .heightIn(min = 48.dp),
                ) { Text(t("Save", "Simpan")) }
            }
        }
    }
}
