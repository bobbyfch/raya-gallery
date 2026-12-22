package com.limaraya.raya.data

import kotlin.math.abs

/** Small, deterministic luminance signature from a downscaled thumbnail. */
internal data class PhotoSignature(val hash: Long, val meanLuma: Int, val contrast: Int)

internal const val STACK_SCAN_LIMIT = 192
private const val RECENT_MS = 14L * 24 * 60 * 60 * 1000
private const val GAP_MS = 2_500L
private const val SPAN_MS = 8_000L
private const val STACK_MAX = 12

private fun canPair(a: BurstFrame, b: BurstFrame): Boolean =
    a.isPhoto && b.isPhoto && a.folder.isNotBlank() && a.folder == b.folder &&
        a.dateBucket == b.dateBucket && a.capturedMs > 0L && b.capturedMs > 0L &&
        a.width > 0 && a.height > 0 && a.width == b.width && a.height == b.height &&
        abs(a.capturedMs - b.capturedMs) <= GAP_MS

/**
 * Select adjacent recent captures, newest first, in either date sort order.
 * This is a bounded hint only: old/non-adjacent media remains individually visible.
 * Never decode known burst stacks or unrelated single shots.
 */
internal fun similarStackCandidates(
    frames: List<BurstFrame>,
    existing: List<IntRange>,
    limit: Int = STACK_SCAN_LIMIT,
): Set<Int> {
    if (frames.size < 2 || limit < 2) return emptySet()
    val excluded = existing.flatMap { it }.toHashSet()
    val newestFirst = frames.first().sortTimeMs >= frames.last().sortTimeMs
    val newest = if (newestFirst) frames.first().sortTimeMs else frames.last().sortTimeMs
    val pairs = if (newestFirst) 0 until frames.lastIndex else frames.lastIndex - 1 downTo 0
    val result = linkedSetOf<Int>()
    for (index in pairs) {
        val a = frames[index]
        val b = frames[index + 1]
        if (newest - maxOf(a.sortTimeMs, b.sortTimeMs) > RECENT_MS) break
        if (newest - minOf(a.sortTimeMs, b.sortTimeMs) > RECENT_MS ||
            index in excluded || index + 1 in excluded || !canPair(a, b)) continue
        val cost = (if (index in result) 0 else 1) + (if (index + 1 in result) 0 else 1)
        if (result.size + cost > limit) break
        result += index
        result += index + 1
        if (result.size >= limit) break
    }
    return result
}

private fun similar(a: PhotoSignature?, b: PhotoSignature?): Boolean {
    if (a == null || b == null || a.contrast < 18 || b.contrast < 18) return false
    // Flat images are easily confused by dHash (e.g. white walls or dark frames).
    if (a.hash == 0L || a.hash == -1L || b.hash == 0L || b.hash == -1L) return false
    return abs(a.meanLuma - b.meanLuma) <= 20 &&
        java.lang.Long.bitCount(a.hash xor b.hash) <= 5
}

/** Compare with both the previous frame and the anchor, not transitive chaining.
 * Only fully evidenced, contiguous groups can collapse; failed decodes stay individual.
 */
internal fun findSimilarPhotoStacks(
    frames: List<BurstFrame>,
    signatures: Map<Int, PhotoSignature>,
): List<IntRange> {
    if (signatures.size < 2) return emptyList()
    val out = ArrayList<IntRange>()
    var first = -1
    var previous = -1
    fun emit() {
        if (first >= 0 && previous > first) out += first..previous
    }
    // At most STACK_SCAN_LIMIT signatures from the candidate pass, not the whole library.
    for (index in signatures.keys.sorted()) {
        if (index !in frames.indices) continue
        val joining = first >= 0 && index == previous + 1 &&
            index - first < STACK_MAX &&
            canPair(frames[previous], frames[index]) &&
            abs(frames[index].capturedMs - frames[first].capturedMs) <= SPAN_MS &&
            similar(signatures[previous], signatures[index]) &&
            similar(signatures[first], signatures[index])
        if (!joining) {
            emit()
            first = index
        }
        previous = index
    }
    emit()
    return out
}
