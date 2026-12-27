package com.limaraya.raya.data

/** Stable IDs are stored independently of labels, translations and enum ordinals. */
enum class RayaTab(val storageId: String) {
    Timeline("timeline"), Search("search"), Album("albums"),
    Collections("collections"), Tools("tools");

    val label: String
        get() = when (this) {
            Timeline -> t("Moments", "Momen")
            Search -> t("Search", "Cari")
            Album -> t("Albums", "Album")
            Collections -> t("You", "Kamu")
            Tools -> t("Tools", "Alat")
        }
}

val DEFAULT_TAB_ORDER = listOf(
    RayaTab.Timeline, RayaTab.Search, RayaTab.Album, RayaTab.Collections, RayaTab.Tools,
)

/**
 * Urutan tersimpan dari versi empat tab tidak boleh menaruh Cari di ujung:
 * tab baru disisipkan sesudah Momen, urutan kustom sisanya dipertahankan.
 */
internal fun normalizeTabOrder(order: List<RayaTab>): List<RayaTab> {
    val distinct = order.distinct()
    if (distinct.isEmpty()) return DEFAULT_TAB_ORDER
    val withSearch = if (RayaTab.Search in distinct) distinct else {
        val timeline = distinct.indexOf(RayaTab.Timeline)
        if (timeline >= 0) distinct.toMutableList().apply { add(timeline + 1, RayaTab.Search) }
        else listOf(RayaTab.Search) + distinct
    }
    return (withSearch + DEFAULT_TAB_ORDER).distinct()
}

/** Rak perpustakaan di tab Kamu: satu permukaan, filter garis bawah ala X. */
enum class LibraryShelf {
    Semua, Album, Koleksi, Pintar, Ai;

    val label: String
        get() = when (this) {
            Semua -> t("All", "Semua")
            Album -> t("Albums", "Album")
            Koleksi -> t("Collections", "Koleksi")
            Pintar -> t("Smart", "Pintar")
            Ai -> "AI"
        }
}

internal fun decodeTabOrder(raw: String?): List<RayaTab> = normalizeTabOrder(
    raw.orEmpty().split(',').mapNotNull { id ->
        val clean = id.trim()
        RayaTab.entries.firstOrNull {
            it.storageId.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
        }
    },
)

internal fun moveTab(order: List<RayaTab>, tab: RayaTab, targetIndex: Int): List<RayaTab> {
    val current = order.indexOf(tab)
    if (current < 0 || targetIndex !in order.indices || targetIndex == current) return order
    return order.toMutableList().apply { add(targetIndex, removeAt(current)) }
}

fun tabTransitionDirection(from: RayaTab, to: RayaTab, order: List<RayaTab> = DEFAULT_TAB_ORDER): Int =
    (order.indexOf(to) - order.indexOf(from)).coerceIn(-1, 1)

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
    PilihSemua, Slideshow, Kolase, BatalPilih, Bandingkan, PindahSalin, BersihkanMetadata, Tags, BatchFileEdit, LepasFavorit, Tunjukkan, Tumpuk, Sampul,
}


/** Selection commands are explicit and idempotent, never per-item toggles. */
internal enum class SelectionMembership { Empty, None, Some, All }

internal fun selectionMembership(keys: Set<String>, membership: Set<String>): SelectionMembership {
    if (keys.isEmpty()) return SelectionMembership.Empty
    val included = keys.count(membership::contains)
    return when (included) {
        0 -> SelectionMembership.None
        keys.size -> SelectionMembership.All
        else -> SelectionMembership.Some
    }
}

/**
 * Bagi aksi jadi primer (tampil langsung) + overflow (menu …).
 * Maksimal [maxPrimary] primer agar tidak ada aksi tertutup di lebar
 * ±390dp: X + hitungan + 4 aksi + overflow pas satu baris.
 * Urutan masukan dipertahankan; yang tidak muat masuk overflow.
 */
internal fun selectionActionSlots(widthDp: Float, fontScale: Float): Int =
    ((widthDp - 128f - (fontScale - 1f).coerceAtLeast(0f) * 80f) / 52f).toInt().coerceIn(1, 4)

/** Action tiles are only 52dp wide. Keep their full accessible names when
 * visible labels would be truncated on narrow windows or scaled fonts. */
internal fun showSelectionActionLabels(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= 336f && fontScale <= 1.15f

internal fun SelectionActionId.isOverflowOnly(): Boolean =
    this == SelectionActionId.Tumpuk || this == SelectionActionId.Tunjukkan || this == SelectionActionId.LepasFavorit || this == SelectionActionId.Bandingkan || this == SelectionActionId.PindahSalin || this == SelectionActionId.BersihkanMetadata || this == SelectionActionId.Tags || this == SelectionActionId.BatchFileEdit || this == SelectionActionId.Sampul

fun selectionActionLayout(
    available: List<SelectionActionId>,
    maxPrimary: Int = 4,
): Pair<List<SelectionActionId>, List<SelectionActionId>> {
    val unique = available.distinct()
    val eligible = unique.filterNot(SelectionActionId::isOverflowOnly)
    // Ordinary deletion and favorites must not disappear behind a long menu.
    // Permanent deletion retains the existing ordering and confirmation.
    val preferred = listOf(SelectionActionId.Hapus, SelectionActionId.Favorit, SelectionActionId.Bagikan)
    val picked = if (SelectionActionId.Hapus in eligible) {
        (preferred.filter { it in eligible } + eligible).distinct()
            .take(maxPrimary.coerceAtLeast(0))
    } else eligible.take(maxPrimary.coerceAtLeast(0))
    val primary = eligible.filter { it in picked }
    val overflow = unique.filterNot { it in primary }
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


// Only the popup changes the persisted order. Scrubbing resolves a destination in the current order.
internal fun tabAtBarPosition(order: List<RayaTab>, x: Float, barWidth: Int, rtl: Boolean): RayaTab? {
    if (barWidth <= 0 || order.isEmpty() || !x.isFinite()) return null
    val physicalIndex = ((x / barWidth) * order.size).toInt().coerceIn(order.indices)
    return order[if (rtl) order.lastIndex - physicalIndex else physicalIndex]
}
