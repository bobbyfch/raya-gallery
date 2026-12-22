package com.limaraya.raya.feature.collections

/**
 * A stable two-column grid on phones and tablets, with a readable single
 * column only when the usable width or accessibility text size demands it.
 */
internal fun youGridColumns(contentWidthDp: Float, fontScale: Float): Int =
    if (contentWidthDp < 270f || (fontScale >= 1.45f && contentWidthDp < 480f)) 1 else 2
