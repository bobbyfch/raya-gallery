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
                    t("${summary.verified} of ${summary.selected} copies verified", "${summary.verified} dari ${summary.selected} salinan terverifikasi"),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (summary.verified > 0) {
                    Text(
                        summary.formats.joinToString(" · ") + " · " + formatSize(summary.bytes),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(t(
                        "Output containers checked for GPS, EXIF, XMP/IPTC and AI metadata blocks. New neutral filenames.",
                        "Wadah file diperiksa untuk blok GPS, EXIF, XMP/IPTC dan metadata AI. Nama file baru dinetralkan.",
                    ), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(t("Nothing can be shared or saved.", "Tidak ada yang bisa dibagikan atau disimpan."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (summary.verified > 0) {
            Text(t("Detected in sources · absent from verified copies", "Terdeteksi pada sumber · tidak ada pada salinan terverifikasi"), style = MaterialTheme.typography.labelLarge)
            if (summary.detected.isEmpty()) {
                Text(t(
                    "No known metadata markers detected in readable source headers.",
                    "Tidak ada penanda metadata yang dikenali pada header sumber yang terbaca.",
                ), style = MaterialTheme.typography.bodySmall)
            }
            for ((category, count) in summary.detected) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(category.label(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(t("$count files", "$count file"), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(t(
                "Source inspection is limited to accessible header data; metadata may be outside the scan.",
                "Pemeriksaan sumber terbatas pada data header yang dapat diakses; metadata lain mungkin di luar pindai.",
            ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (summary.unknownSources > 0) Text(t(
                "${summary.unknownSources} source headers could not be read. Their outputs passed structural checks, but source removals cannot be listed.",
                "${summary.unknownSources} header sumber tidak terbaca. Output lolos pemeriksaan struktur, tetapi jejak sumbernya tidak bisa dirinci.",
            ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t("Still visible", "Tetap terlihat"), style = MaterialTheme.typography.labelLarge)
            Text(t(
                "Faces, landmarks, text, watermarks and other details in the image pixels remain. The photo may be resized, converted or recompressed; output format and dimensions remain readable.",
                "Wajah, lokasi yang tampak, teks, watermark dan detail piksel lain tetap terlihat. Foto dapat diubah ukuran, format atau kompresinya; format dan dimensi keluaran tetap terbaca.",
            ), style = MaterialTheme.typography.bodySmall)
        }
        if (summary.unsupported > 0 || summary.notVerified > 0 || summary.limitReached > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(t("Not included", "Tidak disertakan"), style = MaterialTheme.typography.labelLarge)
                if (summary.unsupported > 0) Text(t(
                    "${summary.unsupported} unsupported files (such as video or GIF).",
                    "${summary.unsupported} file tidak didukung (misalnya video atau GIF).",
                ), style = MaterialTheme.typography.bodySmall)
                if (summary.notVerified > 0) Text(t(
                    "${summary.notVerified} outputs could not be verified. The originals remain unchanged.",
                    "${summary.notVerified} keluaran tidak lolos pemeriksaan. File asli tetap utuh.",
                ), style = MaterialTheme.typography.bodySmall)
                if (summary.limitReached > 0) Text(t(
                    "${summary.limitReached} exceed the preview storage or file-count limit. Try a smaller selection or free space.",
                    "${summary.limitReached} melebihi batas penyimpanan atau jumlah file preview. Coba pilih lebih sedikit atau kosongkan ruang.",
                ), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun VoidTraceCategory.label() = when (this) {
    VoidTraceCategory.Gps -> t("GPS location", "Lokasi GPS")
    VoidTraceCategory.DeviceExif -> t("Camera / device / software", "Kamera / perangkat / perangkat lunak")
    VoidTraceCategory.CaptureDetails -> t("Capture date / EXIF settings", "Tanggal foto / pengaturan EXIF")
    VoidTraceCategory.Xmp -> t("XMP metadata", "Metadata XMP")
    VoidTraceCategory.Iptc -> t("IPTC metadata", "Metadata IPTC")
    VoidTraceCategory.AiCredentials -> t("AI / content credentials", "AI / kredensial konten")
}
