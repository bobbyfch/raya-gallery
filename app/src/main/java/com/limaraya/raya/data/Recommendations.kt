package com.limaraya.raya.data

// Sistem rekomendasi pengaturan dihapus 26 Des 2026: default sudah
// dipilihkan, jadi chip saran per baris tidak lagi diperlukan. Yang
// tersisa hanya saran kompresi editor, bukan pengaturan.

/** Advice for an export copy. Never modifies the original or starts an export. */
internal data class CompressionAdvice(val maxEdge: Int, val quality: Int)

internal fun suggestedCompression(sourceBytes: Long?, freeStorageGb: Double): CompressionAdvice? = when {
    sourceBytes == null || sourceBytes < 512L * 1024L -> null
    freeStorageGb.isFinite() && freeStorageGb in 0.0..<1.0 -> CompressionAdvice(1080, 82)
    sourceBytes >= 16L * 1024L * 1024L -> CompressionAdvice(4096, 82)
    else -> CompressionAdvice(2048, 82)
}
