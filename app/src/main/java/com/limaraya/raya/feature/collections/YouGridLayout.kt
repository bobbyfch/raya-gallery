package com.limaraya.raya.feature.collections

/**
 * Feed-style columns for You/Collections: the tile size is capped, the
 * column count grows with width (Material 3 feed canonical layout).
 * Two columns forever stretched collection covers to 360dp wide in
 * 844dp landscape and 370dp on tablets; three columns from 620dp and
 * four from 940dp keep covers at 220-260dp. A readable single column
 * remains only when the usable width or accessibility text demands it;
 * large text caps the count one step below the width's allowance.
 */
internal fun youGridColumns(contentWidthDp: Float, fontScale: Float): Int {
    if (contentWidthDp < 270f || (fontScale >= 1.45f && contentWidthDp < 480f)) return 1
    val byWidth = when {
        contentWidthDp >= 940f -> 4
        contentWidthDp >= 620f -> 3
        else -> 2
    }
    return if (fontScale >= 1.45f) minOf(byWidth, 3) else byWidth
}
