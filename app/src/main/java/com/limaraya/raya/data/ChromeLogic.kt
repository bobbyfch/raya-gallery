package com.limaraya.raya.data

/** The four main destinations, in tab order. */
enum class RayaTab {
    Timeline, Album, Tools, Cari;

    val label: String
        get() = when (this) {
            Timeline -> "Timeline"
            Album -> "Album"
            Tools -> t("Tools", "Alat")
            Cari -> t("Search", "Cari")
        }
}

/** Arah geser transisi antar menu: +1 ke kanan, -1 ke kiri, 0 diam. */
fun tabTransitionDirection(from: RayaTab, to: RayaTab): Int =
    (to.ordinal - from.ordinal).coerceIn(-1, 1)

enum class ToolGroup {
    Create, Library;

    val label: String
        get() = when (this) {
            Create -> t("Create", "Buat")
            Library -> t("Library", "Galeri")
        }
}

enum class ToolEntry(val group: ToolGroup) {
    Collage(ToolGroup.Create),
    Compress(ToolGroup.Create),
    PasteTone(ToolGroup.Create),
    Cleanup(ToolGroup.Library),
    PrivacyScan(ToolGroup.Library);

    val title: String
        get() = when (this) {
            Collage -> t("Collage", "Kolase")
            Compress -> t("Compress photo", "Kompres foto")
            PasteTone -> t("Paste tone", "Tempel tone")
            Cleanup -> t("Clean up", "Bersih-bersih")
            PrivacyScan -> t("Privacy scan", "Cek privasi")
        }

    val description: String
        get() = when (this) {
            Collage -> t("Arrange photos in a layout", "Susun beberapa foto")
            Compress -> t("Save a smaller copy", "Simpan salinan lebih kecil")
            PasteTone -> t("Apply copied edits to photos", "Terapkan edit yang disalin ke foto")
            Cleanup -> t("Find duplicates and large files", "Cari duplikat dan file besar")
            PrivacyScan -> t("Check GPS and AI labels", "Cek GPS dan label AI")
        }
}

fun toolsGrouped(hasCopiedTone: Boolean = false): List<Pair<ToolGroup, List<ToolEntry>>> =
    ToolEntry.entries.filter { it != ToolEntry.PasteTone || hasCopiedTone }
        .groupBy(ToolEntry::group).toList()

enum class AlbumCollection {
    Memories, Trash, Archive, Vault;

    val title: String
        get() = when (this) {
            Memories -> t("Memories", "Kenangan")
            Trash -> t("Trash", "Sampah")
            Archive -> t("Archive", "Arsip")
            Vault -> t("Vault", "Brankas")
        }
}

/** The Album surface owns disposal, archive, and personal storage collections. */
val MANAGED_COLLECTIONS: List<AlbumCollection> =
    listOf(AlbumCollection.Trash, AlbumCollection.Archive, AlbumCollection.Vault)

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
