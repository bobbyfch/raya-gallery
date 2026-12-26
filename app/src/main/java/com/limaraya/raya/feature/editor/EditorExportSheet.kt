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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.t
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
    val config = LocalConfiguration.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 480.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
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
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(t("Save a copy", "Simpan salinan"), style = MaterialTheme.typography.titleLarge)
                        Text(t("The original stays unchanged.", "Foto asli tetap utuh."),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Button(
                    onClick = { onExport(EditorExportOptions(format, edge, quality, keepDate)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
                        .heightIn(min = 48.dp),
                ) { Text(t("Save copy", "Simpan salinan")) }
            }
        }
    }
}
