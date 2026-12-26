package com.limaraya.raya.data

import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class TimelineGrouping {
    Day, Month, Year, None;

    fun bucket(timeMs: Long, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
        return when (this) {
            Day -> date.toEpochDay()
            Month -> date.year.toLong() * 12 + date.monthValue
            Year -> date.year.toLong()
            None -> 0
        }
    }
}

/**
 * Columns from a target tile size, not breakpoint steps (Material 3 adaptive
 * feed guidance: derive columns from a minimum/target tile width). The old
 * +2/+4/+5 ladder dropped tile size ~40% at 600dp and again at 840dp content;
 * target-tile keeps pref-3 tiles at 105-138dp from 320dp to 1600dp with no
 * cliff, and columns never decrease as the window grows. The preference is a
 * floor on narrow phones (320dp pref-3 stays 3) bounded by a 56dp min tile.
 */
fun adaptiveGridColumns(preferred: Int, widthDp: Int): Int {
    val pref = preferred.coerceIn(2, 6)
    // Targets sized so a phone density does not multiply into tiny
    // landscape thumbnails: pref-4 at 772dp content is 7 columns of
    // ~109dp, not 8 of ~93dp (Bobby landscape screenshot). Portrait
    // counts are unchanged because the preference floor governs there.
    val targetTileDp = when (pref) {
        2 -> 192
        3 -> 128
        4 -> 112
        5 -> 88
        else -> 72
    }
    val gapDp = 2
    val byTarget = ((widthDp + gapDp).toFloat() / (targetTileDp + gapDp)).roundToInt()
    val prefFloor = minOf(pref, maxOf(1, (widthDp + gapDp) / (56 + gapDp)))
    return maxOf(byTarget, prefFloor).coerceIn(1, 16)
}

/** Width of the Moments/Albums pane, not of the separate settings route. */
// 72dp rail: M3 indicator pill 56dp wide plus 8dp breathing room each
// side. The old 84dp rail with a 68x52dp icon+label pill read giant
// against a 390dp-tall landscape window.
internal const val GALLERY_RAIL_WIDTH_DP = 72
internal fun usesGalleryRail(widthDp: Int, heightDp: Int): Boolean =
    // Medium (600-839dp) and up: M3 navigation rail for 3-7 destinations;
    // a bottom bar stretched across 600dp+ wastes vertical browsing room.
    (widthDp >= 600 && heightDp >= 480) ||
        (widthDp >= 840 && heightDp >= 400) ||
        // A short, wide phone window needs vertical browsing room more than
        // a bottom dock. Keep the rail scrollable for tiny windows/large text.
        (widthDp >= 520 && heightDp >= 240 && widthDp > heightDp && heightDp < 440)

internal fun galleryContentWidthDp(widthDp: Int, heightDp: Int): Int =
    (widthDp - if (usesGalleryRail(widthDp, heightDp)) GALLERY_RAIL_WIDTH_DP else 0).coerceAtLeast(1)


/**
 * List-detail pane widths for expanded windows (M3 canonical layout):
 * list pane 36% clamped to 300-380dp, detail takes the rest and stays
 * >=440dp whenever the content width is >=840dp.
 */
internal fun albumPaneWidthsDp(contentWidthDp: Int): Pair<Int, Int> {
    val list = (contentWidthDp * 0.36f).roundToInt().coerceIn(300, 380)
    return list to (contentWidthDp - list - 1).coerceAtLeast(0)
}

internal const val ALBUM_GRID_EDGE_DP = 16
internal const val ALBUM_GRID_GAP_DP = 16
internal const val ALBUM_COVER_CORNER_DP = 18

internal fun adaptiveAlbumColumnLimit(widthDp: Int): Int =
    ((widthDp - ALBUM_GRID_EDGE_DP) / 64).coerceIn(1, 5)

/**
 * The preference is a phone density, not a request to stretch two album
 * covers across a tablet. Keep a useful caption below the cover in short
 * windows. Tiny split panes are the only one-column fallback.
 */
internal fun adaptiveAlbumColumns(
    preferred: Int,
    widthDp: Int,
    heightDp: Int = Int.MAX_VALUE,
    fontScale: Float = 1f,
): Int {
    val maximum = adaptiveAlbumColumnLimit(widthDp)
    val minimum = if (widthDp >= 200) 2 else 1
    val maxCover = if (heightDp < 440) {
        // Reserve space for chrome, caption, and scrolling, including large text.
        (heightDp - 110 - (fontScale.coerceAtLeast(1f) * 24f).roundToInt()).coerceIn(96, 180)
    } else 240
    val available = widthDp - ALBUM_GRID_EDGE_DP * 2 + ALBUM_GRID_GAP_DP
    val needed = ceil(available.toDouble() / (maxCover + ALBUM_GRID_GAP_DP)).toInt()
    return maxOf(preferred, minimum, needed).coerceIn(1, maximum)
}

internal fun galleryDateGrouping(
    sortedByDate: Boolean,
    explicit: TimelineGrouping?,
    style: DateHeaderStyle,
    columns: Int,
    groupByMonthPinchOut: Boolean,
): TimelineGrouping = when {
    !sortedByDate || style == DateHeaderStyle.Sembunyi -> TimelineGrouping.None
    explicit != null -> explicit
    style == DateHeaderStyle.Ringkas || groupByMonthPinchOut && columns <= 2 -> TimelineGrouping.Month
    else -> TimelineGrouping.Day
}

internal fun TimelineGrouping.headerLabel(timeMs: Long, zone: ZoneId): String = when (this) {
    TimelineGrouping.Day -> dayLabel(timeMs)
    TimelineGrouping.Month -> monthLabel(timeMs)
    TimelineGrouping.Year -> bucket(timeMs, zone).toString()
    TimelineGrouping.None -> ""
}

internal fun galleryTileWidthDp(widthDp: Float, horizontalInsetDp: Float, gapDp: Int, columns: Int): Float =
    ((widthDp - horizontalInsetDp - gapDp * (columns - 1)) / columns.coerceAtLeast(1)).coerceAtLeast(0f)

internal fun compactGridBadges(tileWidthDp: Float, fontScale: Float): Boolean =
    tileWidthDp < 92 || fontScale > 1.3f
