package com.limaraya.raya.feature.editor

/**
 * Cara masuk menentukan workflow, bukan mesinnya. Preset, Light, Color,
 * Effects dan Crop identik di kedua mode; yang berbeda hanya chrome dan
 * tujuan hasil.
 *
 * [Standalone] dibuka dari viewer: hasil akhir adalah salinan baru lewat
 * Export. [CollageCell] dibuka dari satu sel kolase: kolase tetap tujuan
 * utama, Selesai menerapkan hasil ke sel itu dan kembali ke kolase utuh.
 * Tidak ada Export per foto dan tidak ada salinan yang terlihat pengguna;
 * ekspor yang terlihat tetap kolase finalnya.
 */
internal enum class EditorMode { Standalone, CollageCell }

/** Aksi utama di bar atas editor. */
internal enum class EditorPrimaryAction { Export, ApplyToCell }

/**
 * Kebijakan chrome per mode, dipisah dari Compose supaya bisa dites
 * sebagai logika murni dan tidak ada jalur UI yang diam-diam
 * menampilkan ekspor di mode kolase.
 */
internal data class EditorChromePolicy(
    val primaryAction: EditorPrimaryAction,
    /** Tombol Export + sheet ekspor salinan. */
    val showExport: Boolean,
    /** Item menu yang mengekspor berkas (mis. Ekspor warna sebagai LUT). */
    val showExportMenuItems: Boolean,
    /** Bar atas memakai panah kembali ke kolase, bukan X tutup editor. */
    val backReturnsToCollage: Boolean,
)

internal fun editorChromePolicy(mode: EditorMode): EditorChromePolicy = when (mode) {
    EditorMode.Standalone -> EditorChromePolicy(
        primaryAction = EditorPrimaryAction.Export,
        showExport = true,
        showExportMenuItems = true,
        backReturnsToCollage = false,
    )
    EditorMode.CollageCell -> EditorChromePolicy(
        primaryAction = EditorPrimaryAction.ApplyToCell,
        showExport = false,
        showExportMenuItems = false,
        backReturnsToCollage = true,
    )
}

/**
 * Selesai di mode kolase hanya merender bila ada editan. Tanpa editan
 * sel tidak berubah, jadi tidak ada berkas internal yang dibuat sia-sia.
 */
internal fun collageApplyNeedsRender(hasEdits: Boolean): Boolean = hasEdits
