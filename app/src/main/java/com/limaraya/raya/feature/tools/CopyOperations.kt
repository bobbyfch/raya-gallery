package com.limaraya.raya.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.data.CopyFailure
import com.limaraya.raya.data.CopyJobPhase
import com.limaraya.raya.data.CopyJobProgress
import com.limaraya.raya.data.CopyOperation
import com.limaraya.raya.data.SafeCopyQueue
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaAlertDialog

/** A compact entry point; only rendered when a real job or its result exists. */
@Composable
internal fun CopyOperations(queue: SafeCopyQueue) {
    val jobs by queue.jobs.collectAsStateWithLifecycle()
    var show by rememberSaveable { mutableStateOf(false) }
    if (jobs.isEmpty()) return
    val active = jobs.count { !it.terminal }
    val current = jobs.firstOrNull { it.phase == CopyJobPhase.Running || it.phase == CopyJobPhase.Stopping }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (active > 0) t("Processing ($active)", "Sedang diproses ($active)") else t("Recent results", "Hasil terakhir"),
                style = MaterialTheme.typography.titleSmall,
            )
            current?.let {
                LinearProgressIndicator(progress = { it.processed.toFloat() / it.total }, modifier = Modifier.fillMaxWidth())
                Text(t("${it.processed} of ${it.total}", "${it.processed} dari ${it.total}"), style = MaterialTheme.typography.bodySmall)
            }
        }
        TextButton(onClick = { show = true }) { Text(t("Details", "Detail")) }
    }
    if (show) RayaAlertDialog(
        onDismissRequest = { show = false },
        title = { Text(t("File processing", "Proses file")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (job in jobs.asReversed()) {
                    CopyJobDetails(job, queue, active < SafeCopyQueue.MAX_ACTIVE)
                    HorizontalDivider()
                }
                Text(
                    t("You can keep browsing. Jobs aren't restored if the app is closed.", "Tetap bisa buka galeri. Proses tidak dilanjutkan jika aplikasi ditutup."),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = { show = false }) { Text(t("Close", "Tutup")) } },
    )
}

@Composable
private fun CopyJobDetails(job: CopyJobProgress, queue: SafeCopyQueue, capacity: Boolean) {
    val title = when (job.operation) {
        CopyOperation.PasteTone -> t("Paste tone", "Tempel tone")
        CopyOperation.PhotoConvert -> t("Convert & compress", "Konversi & kompres")
    }
    val phase = when (job.phase) {
        CopyJobPhase.Queued -> t("Waiting", "Menunggu")
        CopyJobPhase.Running -> t("Processing", "Memproses")
        CopyJobPhase.Stopping -> t("Finishing current file", "Menyelesaikan file ini")
        CopyJobPhase.Stopped -> t("Stopped", "Dihentikan")
        CopyJobPhase.Finished -> t("Done", "Selesai")
        CopyJobPhase.Interrupted -> t("Interrupted", "Terhenti")
        CopyJobPhase.AccessRevoked -> t("Stopped: photo access changed", "Terhenti: akses foto berubah")
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(phase, style = MaterialTheme.typography.labelMedium)
        if (!job.terminal) LinearProgressIndicator(progress = { job.processed.toFloat() / job.total }, modifier = Modifier.fillMaxWidth())
        val countLabel = if (job.phase == CopyJobPhase.AccessRevoked) t("not processed", "tidak diproses") else t("remaining", "tersisa")
        val knownFailed = job.failed - (job.failures[CopyFailure.Unknown] ?: 0)
        Text(t("${job.saved} saved · $knownFailed failed · ${job.remaining} $countLabel", "${job.saved} tersimpan · $knownFailed gagal · ${job.remaining} $countLabel"))
        if (job.saved > 0) Text("Pictures/Raya", style = MaterialTheme.typography.bodySmall)
        for ((reason, count) in job.failures) {
            Text(when (reason) {
                CopyFailure.Unavailable -> t("$count unavailable", "$count tidak bisa diakses")
                CopyFailure.Unsupported -> t("$count unsupported", "$count tidak didukung")
                CopyFailure.Memory -> t("$count not enough memory", "$count gagal karena memori kurang")
                CopyFailure.Save -> t("$count couldn't be saved", "$count gagal disimpan")
                CopyFailure.NotSmaller -> t("$count would not be smaller", "$count tidak akan lebih kecil")
                CopyFailure.TargetMissed -> t("$count exceeded the target size", "$count melebihi target ukuran")
                CopyFailure.OriginalSizeUnknown -> t("$count original size unknown", "$count ukuran asli tidak diketahui")
                CopyFailure.Unknown -> t("$count uncertain; check saved copies", "$count belum pasti; cek salinan")
            }, style = MaterialTheme.typography.bodySmall)
        }
        if (job.phase == CopyJobPhase.Queued || job.phase == CopyJobPhase.Running) {
            TextButton(onClick = { queue.stop(job.id) }) { Text(t("Stop", "Hentikan")) }
        } else if (job.terminal) {
            if (job.resumable) TextButton(onClick = { queue.resume(job.id) }, enabled = capacity) {
                Text(t("Continue remaining (${job.remaining})", "Lanjutkan sisa (${job.remaining})"))
            }
            TextButton(onClick = { queue.dismiss(job.id) }) { Text(if (job.resumable) t("Discard remaining", "Abaikan sisa") else t("Clear result", "Bersihkan riwayat")) }
        }
    }
}
