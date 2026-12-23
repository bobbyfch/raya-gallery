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

/** Preserve density preference while using the wider window for more tiles. */
fun adaptiveGridColumns(preferred: Int, widthDp: Int): Int {
    val extra = when {
        widthDp >= 1200 -> 5
        widthDp >= 840 -> 4
        widthDp >= 600 -> 2
        else -> 0
    }
    val cap = if (widthDp in 1..359) 5 else 10
    return (preferred.coerceIn(2, 6) + extra).coerceAtMost(cap)
}

/** Width of the Moments/Albums pane, not of the separate settings route. */
internal const val GALLERY_RAIL_WIDTH_DP = 84
internal fun usesGalleryRail(widthDp: Int, heightDp: Int): Boolean =
    (widthDp >= 840 && heightDp >= 400) ||
        // A short, wide phone window needs vertical browsing room more than
        // a bottom dock. Keep the rail scrollable for tiny windows/large text.
        (widthDp >= 520 && heightDp >= 240 && widthDp > heightDp && heightDp < 440)

internal fun galleryContentWidthDp(widthDp: Int, heightDp: Int): Int =
    (widthDp - if (usesGalleryRail(widthDp, heightDp)) GALLERY_RAIL_WIDTH_DP else 0).coerceAtLeast(1)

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

internal fun galleryThumbnailAspectRatio(stableId: Long, layout: GridLayoutMode): Float =
    if (layout == GridLayoutMode.Mosaic) mosaicAspectRatio((stableId % 5).toInt()) else 1f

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
