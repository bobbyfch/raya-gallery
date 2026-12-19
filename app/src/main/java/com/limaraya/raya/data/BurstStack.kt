package com.limaraya.raya.data

import kotlin.math.abs

internal data class BurstFrame(
    val name: String,
    val folder: String,
    val sortTimeMs: Long,
    val capturedMs: Long,
    val dateBucket: Long,
    val width: Int,
    val height: Int,
    val isPhoto: Boolean,
)

private val burstName = Regex(
    """^(.+?)[_.-]BURST(?:[_.-]?([0-9]{1,20}))?(?:[_.-](?:COVER|BEST))?$""",
    RegexOption.IGNORE_CASE,
)
private val cameraSerial = Regex(
    """^((?:IMG|DSC|DSCF|DSCN|PXL)[_-])([0-9]{2,8})$""",
    RegexOption.IGNORE_CASE,
)

private data class BurstEvidence(val family: String, val frameNumber: Int?, val tagged: Boolean)

private fun BurstFrame.evidence(): BurstEvidence? {
    if (!isPhoto || sortTimeMs <= 0L || folder.isBlank()) return null
    val stem = name.substringBeforeLast('.')
    val tag = burstName.matchEntire(stem)
    if (tag != null) {
        // Short burst suffixes usually identify frames; longer camera-generated
        // IDs identify a specific capture session (e.g. BURST20261208121905).
        val id = tag.groupValues[2].takeIf { it.length > 6 }.orEmpty()
        return BurstEvidence(tag.groupValues[1].uppercase() + ":" + id, null, tagged = true)
    }
    if (capturedMs <= 0L || width <= 0 || height <= 0) return null
    val number = cameraSerial.matchEntire(stem) ?: return null
    return BurstEvidence(
        number.groupValues[1].uppercase() + ":" + number.groupValues[2].length,
        number.groupValues[2].toIntOrNull(),
        tagged = false,
    )
}

/** Conservative hints for contiguous captures in the existing timeline order.
 * No pixel inspection, face scoring, duplicate deletion, or crossing date headings.
 */
internal fun findBurstStacks(frames: List<BurstFrame>): List<IntRange> {
    if (frames.size < 2) return emptyList()
    val out = ArrayList<IntRange>()
    var first = 0
    var previous = frames.first().evidence()
    var direction = 0
    fun emit(end: Int) {
        val minSize = if (previous?.tagged == true) 2 else 3
        if (end - first + 1 >= minSize) out += first..end
    }
    for (index in 1..frames.lastIndex) {
        val left = frames[index - 1]
        val right = frames[index]
        val next = right.evidence()
        val before = previous
        val sameFamily = before != null && next != null &&
            before.family == next.family && before.tagged == next.tagged
        val common = sameFamily && left.folder == right.folder && left.dateBucket == right.dateBucket
        val step = (next?.frameNumber ?: 0) - (before?.frameNumber ?: 0)
        val compatible = when {
            !common -> false
            next?.tagged == true ->
                abs(right.sortTimeMs - left.sortTimeMs) <= 8_000L &&
                    abs(right.sortTimeMs - frames[first].sortTimeMs) <= 30_000L
            else ->
                left.width == right.width && left.height == right.height &&
                    abs(right.capturedMs - left.capturedMs) <= 800L &&
                    abs(right.capturedMs - frames[first].capturedMs) <= 3_000L &&
                    abs(step) == 1 && (direction == 0 || direction == step)
        }
        if (!compatible) {
            emit(index - 1)
            first = index
            direction = 0
        } else if (step != 0) {
            direction = step
        }
        previous = next
    }
    emit(frames.lastIndex)
    return out
}
