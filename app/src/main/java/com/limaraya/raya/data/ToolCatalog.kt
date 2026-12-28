package com.limaraya.raya.data

enum class ToolGroup {
    Optimize, Create, Check, Transform;

    val label: String
        get() = when (this) {
            Create -> t("Studio", "Studio")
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
    Story(ToolGroup.Create),
    Memories(ToolGroup.Create),
    Vault(ToolGroup.Check);

    val title: String
        get() = when (this) {
            Collage -> t("Collage", "Kolase")
            Compress -> t("Convert", "Konversi")
            PasteTone -> t("Paste tone", "Tempel tone")
            Cleanup -> t("Clean up files", "Rapikan file")
            OrganizeFolders -> t("Organize albums", "Rapikan album")
            PrivacyScan -> t("Privacy check", "Cek privasi")
            BatchRename -> t("Rename files", "Ganti nama")
            LongScreenshot -> t("Long screenshot", "Screenshot panjang")
            ExtractAudio -> t("Extract audio", "Ekstrak audio")
            Redact -> t("Redact", "Sensor foto")
            Wallpaper -> t("Wallpaper", "Wallpaper")
            Story -> t("Story", "Cerita")
            Memories -> t("Memories", "Kenangan")
            Vault -> t("Vault", "Brankas")
        }

    val description: String
        get() = when (this) {
            Collage -> t("Combine photos", "Susun foto")
            Compress -> t("Resize or convert media", "Ubah ukuran atau format")
            PasteTone -> t("Apply copied edits", "Terapkan edit salinan")
            Cleanup -> t("Duplicates and large files", "Duplikat dan file besar")
            OrganizeFolders -> t("Group or move files", "Kelompokkan file")
            PrivacyScan -> t("GPS and AI labels", "GPS dan label AI")
            BatchRename -> t("Preview before renaming", "Pratinjau dulu")
            LongScreenshot -> t("Join screenshots", "Sambungkan screenshot")
            ExtractAudio -> t("Save sound from video", "Simpan suara dari video")
            Redact -> t("Hide private details", "Tutup detail pribadi")
            Wallpaper -> t("Fit photos to your screen", "Foto pas di layar")
            Story -> t("Slideshow and journal", "Slideshow dan jurnal")
            Memories -> t("Collage, story, and zine", "Hari besar dan kilas balik")
            Vault -> t("Locked on this device", "Terkunci di perangkat ini")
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
