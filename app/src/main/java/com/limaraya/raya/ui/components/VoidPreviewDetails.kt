package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.VoidFailureReason
import com.limaraya.raya.data.VoidPreviewSummary
import com.limaraya.raya.data.VoidTraceCategory
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.t

@Composable
internal fun VoidPreviewDetails(summary: VoidPreviewSummary, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    if (summary.verified == 0) t("No copies ready", "Belum ada salinan yang siap")
                    else t("${summary.verified} of ${summary.selected} copies ready", "${summary.verified} dari ${summary.selected} salinan siap"),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (summary.verified > 0) {
                    Text(
                        summary.formats.joinToString(" · ") + " · " + formatSize(summary.bytes),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(t(
                        "Copies checked for hidden file details and given new filenames.",
                        "Salinan sudah diperiksa dan diberi nama baru.",
                    ), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(t("The originals stay unchanged.", "Foto asli tetap utuh."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (summary.verified > 0) {
            Text(t("Found in the originals, not in copies", "Info yang ditemukan dan tidak disalin"), style = MaterialTheme.typography.labelLarge)
            if (summary.detected.isEmpty()) {
                Text(t(
                    "No known hidden details were found.",
                    "Tidak ditemukan info tersembunyi yang dikenali.",
                ), style = MaterialTheme.typography.bodySmall)
            }
            for ((category, count) in summary.detected) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(category.label(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(t("$count files", "$count file"), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(t(
                "The scan may not find every detail in the originals.",
                "Pemeriksaan mungkin tidak menemukan semua info di foto asli.",
            ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (summary.unknownSources > 0) Text(t(
                "The original details of ${summary.unknownSources} photos could not be read, but their copies passed the check.",
                "Info asli pada ${summary.unknownSources} foto tidak terbaca, tetapi salinannya lolos pemeriksaan.",
            ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t("Still visible", "Tetap terlihat"), style = MaterialTheme.typography.labelLarge)
            Text(t(
                "Faces, places, text and watermarks in the photo remain visible. Size and format may change.",
                "Wajah, tempat, teks dan tanda air di foto tetap terlihat. Ukuran dan format bisa berubah.",
            ), style = MaterialTheme.typography.bodySmall)
        }
        if (summary.unsupported > 0 || summary.notVerified > 0 || summary.limitReached > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(t("Not included", "Tidak disertakan"), style = MaterialTheme.typography.labelLarge)
                if (summary.unsupported > 0) Text(t(
                    "${summary.unsupported} files are not supported. Use still photos, not videos or animations.",
                    "${summary.unsupported} file tidak didukung. Gunakan foto biasa, bukan video atau animasi.",
                ), style = MaterialTheme.typography.bodySmall)
                for ((reason, count) in summary.failureReasons) {
                    Text(reason.explanation(count), style = MaterialTheme.typography.bodySmall)
                }
                val unclassified = summary.notVerified - summary.failureReasons.values.sum()
                if (unclassified > 0) Text(t(
                    "$unclassified copies could not be checked.",
                    "$unclassified salinan gagal diperiksa.",
                ), style = MaterialTheme.typography.bodySmall)
                if (summary.notVerified > 0) Text(t("Originals unchanged.", "Foto asli tetap utuh."), style = MaterialTheme.typography.bodySmall)
                if (summary.limitReached > 0) Text(t(
                    "${summary.limitReached} files skipped. Select fewer photos or free up space.",
                    "${summary.limitReached} foto dilewati. Pilih lebih sedikit atau kosongkan penyimpanan.",
                ), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun VoidTraceCategory.label() = when (this) {
    VoidTraceCategory.Gps -> t("Location", "Lokasi")
    VoidTraceCategory.DeviceExif -> t("Camera and device", "Kamera dan perangkat")
    VoidTraceCategory.CaptureDetails -> t("Photo date and settings", "Tanggal dan pengaturan foto")
    VoidTraceCategory.Xmp -> t("Editing details", "Info edit")
    VoidTraceCategory.Iptc -> t("File details", "Info file")
    VoidTraceCategory.AiCredentials -> t("AI or origin markers", "Penanda AI atau asal")
}


private fun VoidFailureReason.explanation(count: Int) = when (this) {
    VoidFailureReason.Unsupported -> t("$count unsupported files.", "$count file tidak didukung.")
    VoidFailureReason.Access -> t("$count photos cannot be accessed. Check photo permissions.", "$count foto tidak bisa diakses. Periksa izin foto.")
    VoidFailureReason.Decode -> t("$count photos could not be opened. Try a different photo.", "$count foto gagal dibuka. Coba foto lain.")
    VoidFailureReason.Encode -> t("$count copies could not be made. Try a different output format.", "$count salinan gagal dibuat. Coba format lain di pengaturan berbagi.")
    VoidFailureReason.Verify -> t("$count copies did not pass the privacy check. Try JPEG or PNG in sharing settings.", "$count salinan gagal pemeriksaan privasi. Coba JPEG atau PNG di pengaturan berbagi.")
    VoidFailureReason.Memory -> t("Not enough memory for $count photos. Reduce the maximum size in sharing settings.", "Memori tidak cukup untuk $count foto. Kurangi ukuran di pengaturan berbagi.")
    VoidFailureReason.Storage -> t("$count copies could not be written. Check available storage.", "$count salinan gagal ditulis. Periksa ruang penyimpanan.")
}
