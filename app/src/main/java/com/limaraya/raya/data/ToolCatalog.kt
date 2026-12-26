package com.limaraya.raya.data

enum class ToolGroup {
    Optimize, Create, Check, Transform;

    val label: String
        get() = when (this) {
            Create -> t("Create", "Buat")
            Optimize -> t("Organize", "Rapikan")
            Check -> t("Privacy", "Privasi")
            Transform -> t("Transform", "Ubah file")
        }
}

enum class ToolEntry(val group: ToolGroup) {
    Collage(ToolGroup.Create),
    Compress(ToolGroup.Transform),
    PasteTone(ToolGroup.Create),
    Cleanup(ToolGroup.Optimize),
    OrganizeFolders(ToolGroup.Optimize),
    PrivacyScan(ToolGroup.Check),
    BatchRename(ToolGroup.Transform),
    LongScreenshot(ToolGroup.Create),
    ExtractAudio(ToolGroup.Transform),
    Redact(ToolGroup.Check),
    Wallpaper(ToolGroup.Create),
    Story(ToolGroup.Create);

    val title: String
        get() = when (this) {
            Collage -> t("Collage", "Kolase")
            Compress -> t("Convert & compress", "Konversi & kompres")
            PasteTone -> t("Paste tone", "Tempel tone")
            Cleanup -> t("Clean up", "Bersihkan")
            OrganizeFolders -> t("Organize library", "Rapikan galeri")
            PrivacyScan -> t("Privacy scan", "Cek privasi")
            BatchRename -> t("Batch rename", "Ganti nama massal")
            LongScreenshot -> t("Long screenshot", "Screenshot panjang")
            ExtractAudio -> t("Extract audio", "Ekstrak audio")
            Redact -> t("Redact", "Sensor foto")
            Wallpaper -> t("Wallpaper", "Wallpaper")
            Story -> t("Story studio", "Buat cerita")
        }

    val description: String
        get() = when (this) {
            Collage -> t("Combine photos", "Susun beberapa foto")
            Compress -> t("Resize or convert photos and videos", "Ubah ukuran atau format media")
            PasteTone -> t("Apply copied edits to photos", "Terapkan edit yang disalin ke foto")
            Cleanup -> t("Duplicates, similar, blurry & large files", "Duplikat, mirip, buram & file besar")
            OrganizeFolders -> t("Group or move files", "Kelompokkan atau pindahkan file")
            PrivacyScan -> t("Check GPS and AI labels", "Cek GPS dan label AI")
            BatchRename -> t("Preview and rename files", "Pratinjau dan ganti nama file")
            LongScreenshot -> t("Join overlapping screenshots", "Sambungkan tangkapan layar")
            ExtractAudio -> t("Save sound from video", "Simpan suara dari video")
            Redact -> t("Hide private details", "Tutup detail pribadi")
            Wallpaper -> t("Photos that fit your screen", "Foto yang pas dengan layarmu")
            Story -> t("Video, slideshow & photo journal", "Video, slideshow & jurnal foto")
        }
}

/** Contextual tools are not empty or disabled placeholders. Persist their IDs while hidden. */
internal fun ToolEntry.isAvailable(hasCopiedTone: Boolean): Boolean =
    this != ToolEntry.PasteTone || hasCopiedTone

fun toolsGrouped(hasCopiedTone: Boolean = false): List<Pair<ToolGroup, List<ToolEntry>>> =
    groupTools(ToolEntry.entries.filter { it.isAvailable(hasCopiedTone) })

internal fun groupTools(entries: List<ToolEntry>): List<Pair<ToolGroup, List<ToolEntry>>> =
    ToolGroup.entries.mapNotNull { group ->
        entries.filter { it.group == group }.takeIf { it.isNotEmpty() }?.let { group to it }
    }
