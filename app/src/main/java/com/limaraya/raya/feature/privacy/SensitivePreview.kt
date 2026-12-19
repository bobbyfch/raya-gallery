package com.limaraya.raya.feature.privacy

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.os.CancellationSignal
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.SensitiveAssessment
import com.limaraya.raya.data.SensitivePreviewStore
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class SensitivePreviewState {
    Off, Checking, Clear, Sensitive, Unavailable;
    val conceal: Boolean get() = this == Checking || this == Sensitive || this == Unavailable
}

@Composable
fun rememberSensitivePreview(item: MediaItem): SensitivePreviewState {
    val app = LocalContext.current.applicationContext
    remember(app) { SensitivePreviewStore.initialize(app) }
    val config by SensitivePreviewStore.config.collectAsState()
    if (!config.enabled) return SensitivePreviewState.Off
    // Do not reuse a prior item's Clear state for even a single frame.
    return key(item.key, item.sizeBytes, item.sortTimeMs, item.durationMs, config.generation) {
        val state by produceState(SensitivePreviewState.Checking) {
            value = when (SensitivePreviewStore.analyze(app, item, config.generation)) {
                SensitiveAssessment.Clear -> SensitivePreviewState.Clear
                SensitiveAssessment.Sensitive -> SensitivePreviewState.Sensitive
                SensitiveAssessment.Unavailable -> SensitivePreviewState.Unavailable
            }
        }
        state
    }
}

/** Never draws a raw frame. Builds at most a 12×12 preview on all supported API levels. */
@Composable
fun SensitivePreviewCover(
    item: MediaItem,
    modifier: Modifier = Modifier,
    pixelate: Boolean = false,
) {
    val resolver = LocalContext.current.contentResolver
    val mosaic = if (pixelate) {
        key(item.key, item.sizeBytes, item.sortTimeMs) {
            val result by produceState<ImageBitmap?>(null) {
                value = withContext(Dispatchers.IO) { makeMosaic(resolver, item.uri) }
            }
            result
        }
    } else null
    val surface = MaterialTheme.colorScheme.surfaceVariant
    val icon = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier.background(surface).semantics {
            contentDescription = t("Sensitive preview hidden", "Pratinjau sensitif disembunyikan")
        },
        contentAlignment = Alignment.Center,
    ) {
        if (mosaic != null) Canvas(Modifier.matchParentSize()) {
            drawImage(
                image = mosaic,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                alpha = 0.55f,
                filterQuality = FilterQuality.Low,
            )
        }
        RayaIcon(R.drawable.ic_shield, contentDescription = null, modifier = Modifier.size(19.dp), tint = icon)
    }
}

private fun makeMosaic(resolver: ContentResolver, uri: Uri): ImageBitmap? {
    // The thumbnail is additionally downsampled ourselves; providers can ignore loadThumbnail's hint.
    return runCatching {
        val original = resolver.loadThumbnail(uri, Size(12, 12), CancellationSignal())
        try {
            val reduced = Bitmap.createScaledBitmap(original, 12, 12, true)
            // Never retain the original drawable/bitmap in Compose, even if a provider violates its size hint.
            if (reduced === original) reduced.copy(Bitmap.Config.ARGB_8888, false).asImageBitmap()
            else reduced.asImageBitmap()
        } finally {
            original.recycle()
        }
    }.getOrNull()
}

@Composable
fun SensitivePreviewSettings() {
    val app = LocalContext.current.applicationContext
    remember(app) { SensitivePreviewStore.initialize(app) }
    val config by SensitivePreviewStore.config.collectAsState()
    val scope = rememberCoroutineScope()
    val handler = LocalUriHandler.current
    var busy by remember { mutableStateOf(false) }
    var importFailed by remember { mutableStateOf(false) }
    var showModelInfo by remember { mutableStateOf(false) }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            importFailed = false
            try {
                importFailed = !SensitivePreviewStore.importModel(app, uri)
            } finally {
                busy = false
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t("Blur sensitive previews", "Buramkan pratinjau sensitif"), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (config.hasModel) t("On device. Video frames are sampled.", "Di perangkat. Video diperiksa dari cuplikan.")
                    else t("Import a local detector to turn this on.", "Impor model lokal untuk mengaktifkan."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = config.enabled,
                enabled = config.hasModel && !busy,
                onCheckedChange = { enabled ->
                    scope.launch {
                        busy = true
                        try { SensitivePreviewStore.setEnabled(app, enabled) } finally { busy = false }
                    }
                },
                modifier = Modifier.semantics { contentDescription = t("Blur sensitive previews", "Buramkan pratinjau sensitif") },
            )
        }
        if (!config.hasModel) {
            FilledTonalButton(onClick = { showModelInfo = true }, enabled = !busy) {
                Text(if (busy) t("Checking…", "Memeriksa…") else t("Import detector", "Impor model"))
            }
        } else {
            TextButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        try { SensitivePreviewStore.forgetModel(app) } finally { busy = false }
                    }
                },
            ) { Text(t("Remove detector", "Hapus model")) }
        }
        if (importFailed) Text(
            t("Model couldn't be verified. Select the original NudeNet v3.4 320n.onnx file.", "Model tidak lolos verifikasi. Pilih 320n.onnx asli dari NudeNet v3.4."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (showModelInfo) AlertDialog(
        onDismissRequest = { showModelInfo = false },
        title = { Text(t("Import on-device detector", "Impor model di perangkat")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t(
                    "Select the original NudeNet v3.4 file, 320n.onnx. Detection stays on device and can miss short moments in video.",
                    "Pilih 320n.onnx asli dari NudeNet v3.4. Pemindaian tetap di perangkat dan bisa melewatkan momen singkat dalam video.",
                ))
                TextButton(onClick = {
                    runCatching { handler.openUri("https://github.com/notAI-tech/NudeNet/releases/tag/v3.4-weights") }
                }) { Text(t("Model source", "Sumber model")) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                showModelInfo = false
                openDocument.launch(arrayOf("*/*"))
            }) { Text(t("Choose file", "Pilih file")) }
        },
        dismissButton = { TextButton(onClick = { showModelInfo = false }) { Text(t("Cancel", "Batal")) } },
    )
}
