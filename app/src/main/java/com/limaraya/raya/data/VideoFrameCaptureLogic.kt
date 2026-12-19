package com.limaraya.raya.data

/** Keep the requested point within the seekable half-open media interval. */
internal fun videoFrameTimeUs(positionMs: Long, durationMs: Long): Long {
    val safeDurationEnd = if (durationMs > 0) durationMs - 1 else Long.MAX_VALUE
    return positionMs.coerceIn(0L, minOf(safeDurationEnd, Long.MAX_VALUE / 1_000L)) * 1_000L
}

/**
 * Android's scaled retriever can still decode the source at its coded size.
 * Reject unknown and oversized inputs before decoding; bound the JPEG too.
 */
internal fun videoFrameMaxEdge(width: Int, height: Int): Int? {
    if (width !in 1..8192 || height !in 1..8192 || width.toLong() * height > 16_000_000L) return null
    return maxOf(width, height).coerceAtMost(2560)
}
