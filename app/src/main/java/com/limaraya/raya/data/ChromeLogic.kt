package com.limaraya.raya.data

/**
 * Logika murni chrome bawah (navigasi 4 menu, Tools, selection morph,
 * target kembali viewer). Tanpa Android/Compose supaya bisa di-unit-test
 * di JVM dan dipakai bersama MainActivity + layar-layar fitur.
 *
 * Keputusan gelombang 1 (19 Des 2026):
 * - Menu utama tepat empat: Timeline, Album, Tools, Cari.
 * - Album HANYA album (folder perangkat + album pintar). Semua
 *   non-album yang dulu nyampur di Album pindah ke Tools.
 * - Satu bar bawah saja: saat seleksi aktif bar yang sama berubah
 *   (morph) jadi selection bar; tidak pernah dua bar bertumpuk.
 */

/** Empat menu utama, urutan tampil kiri ke kanan. */
enum class RayaTab {
    Timeline, Album, Tools, Cari;

    val label: String
        get() = when (this) {
            Timeline -> "Timeline"
            Album -> "Album"
            Tools -> "Tools"
            Cari -> t("Search", "Cari")
        }
}

/** Arah geser transisi antar menu: +1 ke kanan, -1 ke kiri, 0 diam. */
fun tabTransitionDirection(from: RayaTab, to: RayaTab): Int =
    (to.ordinal - from.ordinal).coerceIn(-1, 1)

/** Kelompok hub Tools, urutan tampil atas ke bawah. */
enum class ToolGroup {
    Kelola, BersihBersih, Privasi, BuatLihat;

    val label: String
        get() = when (this) {
            Kelola -> t("Manage", "Kelola")
            BersihBersih -> t("Clean up", "Bersih-bersih")
            Privasi -> t("Privacy", "Privasi")
            BuatLihat -> t("Create & view", "Buat & lihat")
        }
}

/**
 * Satu entri Tools. [id] stabil (dipakai rute + test kelengkapan),
 * [legacyRoute] nama rute lama yang dulu terjangkau dari Album supaya
 * audit "tidak ada fitur hilang" bisa dicek mesin.
 */
data class ToolEntry(
    val id: String,
    val group: ToolGroup,
    val legacyRoute: String,
) {
    val title: String
        get() = when (id) {
            "trash" -> t("Trash", "Sampah")
            "archive" -> t("Archive", "Arsip")
            "favorites" -> t("Favorites", "Favorit")
            "settings" -> t("Settings", "Pengaturan")
            "cleanup" -> t("Clean up", "Bersih-bersih")
            "vault" -> "Vault"
            "privacy" -> t("Privacy dashboard", "Dashboard privasi")
            "memories" -> "Memories"
            "slideshow" -> "Slideshow"
            "collage" -> t("Collage", "Kolase")
            "compress" -> t("Compress photo", "Kompres foto")
            else -> id
        }

    val description: String
        get() = when (id) {
            "trash" -> t("Restore or delete permanently", "Pulihkan atau hapus permanen")
            "archive" -> t(
                "Hidden from the timeline, not deleted",
                "Tersembunyi dari timeline, bukan dihapus",
            )
            "favorites" -> t("Everything you marked with a heart", "Semua yang kamu tandai hati")
            "settings" -> t("Theme, motion, gestures, privacy", "Tema, gerak, gesture, privasi")
            "cleanup" -> t(
                "Duplicates, similar, old screenshots, large files",
                "Duplikat, mirip, screenshot lama, file besar",
            )
            "vault" -> t("Encrypted, PIN/biometrics", "Terenkripsi, PIN/biometrik")
            "privacy" -> t("GPS & AI-label traces in your library", "Jejak GPS & label AI di library")
            "memories" -> t("This day in past years", "Hari ini tahun lalu")
            "slideshow" -> t("Play photos as a show", "Putar foto sebagai tayangan")
            "collage" -> t("Combine 2–9 photos into one", "Gabung 2–9 foto jadi satu")
            "compress" -> t("Save a smaller copy", "Simpan salinan lebih kecil")
            else -> ""
        }
}

/**
 * Katalog Tools lengkap. Setiap fitur non-album yang dulu ada di Album
 * (Sampah, Vault, Memories, Bersih-bersih, Arsip, Privasi, Kolase)
 * wajib ada di sini, ditambah Favorit (dulu hanya chip filter),
 * Slideshow (dulu hanya dari album pintar/memories), dan Pengaturan.
 */
val TOOL_CATALOG: List<ToolEntry> = listOf(
    ToolEntry(
        id = "trash", group = ToolGroup.Kelola,
        legacyRoute = "Trash",
    ),
    ToolEntry(
        id = "archive", group = ToolGroup.Kelola,
        legacyRoute = "ArchiveDialog",
    ),
    ToolEntry(
        id = "favorites", group = ToolGroup.Kelola,
        legacyRoute = "FavoritesFilter",
    ),
    ToolEntry(
        id = "settings", group = ToolGroup.Kelola,
        legacyRoute = "Settings",
    ),
    ToolEntry(
        id = "cleanup", group = ToolGroup.BersihBersih,
        legacyRoute = "Cleanup",
    ),
    ToolEntry(
        id = "vault", group = ToolGroup.Privasi,
        legacyRoute = "Vault",
    ),
    ToolEntry(
        id = "privacy", group = ToolGroup.Privasi,
        legacyRoute = "PrivacyDialog",
    ),
    ToolEntry(
        id = "memories", group = ToolGroup.BuatLihat,
        legacyRoute = "Memories",
    ),
    ToolEntry(
        id = "slideshow", group = ToolGroup.BuatLihat,
        legacyRoute = "Slideshow",
    ),
    ToolEntry(
        id = "compress", group = ToolGroup.BuatLihat,
        legacyRoute = "CompressPhoto",
    ),
    ToolEntry(
        id = "collage", group = ToolGroup.BuatLihat,
        legacyRoute = "Collage",
    ),
)

/** Katalog berkelompok, urutan grup mengikuti enum, entri kosong dibuang. */
fun toolsGrouped(
    catalog: List<ToolEntry> = TOOL_CATALOG,
): List<Pair<ToolGroup, List<ToolEntry>>> =
    ToolGroup.entries.mapNotNull { group ->
        val entries = catalog.filter { it.group == group }
        if (entries.isEmpty()) null else group to entries
    }

/** Mode bar bawah tunggal. */
enum class BottomBarMode { Navigasi, Seleksi }

/**
 * Bar bermorph ke seleksi hanya bila permukaan yang sedang tampil
 * benar-benar punya seleksi aktif. Seleksi sisa dari tab lain tidak
 * boleh menimpa navigasi (dulu selection bar melayang di atas bottom
 * bar sehingga "N terpilih" tertutup dan tidak bisa dipakai).
 */
fun bottomBarMode(selectionCount: Int, surfaceHasSelection: Boolean): BottomBarMode =
    if (surfaceHasSelection && selectionCount > 0) {
        BottomBarMode.Seleksi
    } else {
        BottomBarMode.Navigasi
    }

/** Aksi seleksi yang dikenal bar; urutan = prioritas tampil. */
enum class SelectionActionId {
    Bagikan, Favorit, Arsip, Pulihkan, Hapus, HapusPermanen,
    PilihSemua, Slideshow, Kolase, BatalPilih,
}

/**
 * Bagi aksi jadi primer (tampil langsung) + overflow (menu …).
 * Maksimal [maxPrimary] primer agar tidak ada aksi tertutup di lebar
 * ±390dp: X + hitungan + 4 aksi + overflow pas satu baris.
 * Urutan masukan dipertahankan; yang tidak muat masuk overflow.
 */
fun selectionActionLayout(
    available: List<SelectionActionId>,
    maxPrimary: Int = 4,
): Pair<List<SelectionActionId>, List<SelectionActionId>> {
    val unique = available.distinct()
    val primary = unique.take(maxPrimary.coerceAtLeast(0))
    val overflow = unique.drop(primary.size)
    return primary to overflow
}

/** Rencana kembali dari viewer ke grid. */
sealed interface ViewerReturnPlan {
    /** Thumbnail target sudah terlihat; morph langsung ke sana. */
    data object MorphToVisible : ViewerReturnPlan

    /** Target ada di grid tapi di luar layar; grid harus scroll dulu. */
    data class ScrollThenMorph(val flatIndex: Int) : ViewerReturnPlan

    /** Target tidak ada di permukaan asal (terfilter/terhapus); fade saja. */
    data object FadeOnly : ViewerReturnPlan
}

/**
 * Tentukan target kembali viewer.
 *
 * Akar glitch back lama: sesudah swipe ke foto lain, thumbnail foto
 * itu sering belum terkomposisi di grid asal (di luar viewport lazy
 * grid), jadi shared-element tidak punya target — foto menghilang di
 * tengah jalan lalu grid muncul di posisi scroll lama (kedip/lompat).
 * Rencana ini memaksa grid scroll ke item yang sedang dibuka sebelum
 * morph, atau fade jujur bila item memang tidak ada di permukaan asal.
 */
fun viewerReturnPlan(
    currentKey: String?,
    gridKeys: List<String>,
    visibleKeys: Set<String>,
): ViewerReturnPlan {
    if (currentKey == null) return ViewerReturnPlan.FadeOnly
    val index = gridKeys.indexOf(currentKey)
    if (index < 0) return ViewerReturnPlan.FadeOnly
    return if (currentKey in visibleKeys) {
        ViewerReturnPlan.MorphToVisible
    } else {
        ViewerReturnPlan.ScrollThenMorph(index)
    }
}

/**
 * Shared-element viewer hanya aman bila:
 * - halaman sudah settle (bukan halaman yang sedang disapu pager;
 *   dulu modifier berpindah di tengah swipe saat currentPage flip),
 * - bukan video yang sedang diputar di SurfaceView/PlayerView
 *   (surface tidak bisa ikut morph; poster thumbnail yang morph),
 * - tidak sedang zoom (bounds ter-zoom tidak sama dengan thumbnail).
 */
fun viewerSharedElementEnabled(
    isSettledPage: Boolean,
    isVideo: Boolean,
    zoomed: Boolean,
): Boolean = isSettledPage && !zoomed && !isVideo

/**
 * Poster video ikut morph menggantikan surface pemutar: poster selalu
 * terkomposisi di belakang PlayerView, jadi saat back ia yang terbang
 * ke thumbnail sementara surface memudar bersama layar — tidak ada
 * frame hitam dari surface yang tidak bisa ikut shared-element.
 */
fun videoPosterSharedElementEnabled(isSettledPage: Boolean): Boolean =
    isSettledPage
