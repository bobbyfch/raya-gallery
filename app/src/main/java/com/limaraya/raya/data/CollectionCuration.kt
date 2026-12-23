package com.limaraya.raya.data

internal const val MAX_CURATION_ITEMS = 2_000
internal enum class CurationChoice { Keep, Skip }

/** Immutable review reducer. Decisions contain no URI, path or media bytes.
 * Undo always returns to the immediately preceding image. */
internal data class CurationState(
    val total: Int,
    val decisions: List<CurationChoice> = emptyList(),
) {
    init { require(total in 0..MAX_CURATION_ITEMS && decisions.size <= total) }
    val nextIndex: Int get() = decisions.size
    val reviewed: Int get() = decisions.size
    val kept: Int get() = decisions.count { it == CurationChoice.Keep }
    val finished: Boolean get() = nextIndex == total

    fun decide(choice: CurationChoice): CurationState =
        if (finished) this else copy(decisions = decisions + choice)
    fun undo(): CurationState = if (decisions.isEmpty()) this else copy(decisions = decisions.dropLast(1))
    fun keptIndices(): List<Int> = decisions.mapIndexedNotNull { index, choice ->
        index.takeIf { choice == CurationChoice.Keep }
    }
}

/** Only photos supported by Raya's own preview path. WebP stays eligible; the
 * preview is always still. GIF and video are intentionally not scored here. */
internal fun curationEligible(item: MediaItem): Boolean =
    !item.trashed && !item.isVideo && !item.isGif && !item.needsExternalDecoder &&
        item.uri.scheme == "content" && item.uri.authority == "media"

internal fun curationCandidates(items: List<MediaItem>): List<MediaItem> =
    items.asSequence().filter(::curationEligible).distinctBy { it.key }.toList()

internal fun canCurate(items: List<MediaItem>): Boolean =
    items.size in 1..MAX_CURATION_ITEMS && items.any(::curationEligible)

/** No unreviewed/skip item is implicitly included. */
internal fun <T> curationKeepers(items: List<T>, state: CurationState): List<T> {
    if (items.size != state.total) return emptyList()
    return state.keptIndices().map(items::get)
}

/** A cancelled drag never chooses. The threshold is in px, calculated by UI density. */
internal fun curationSwipeChoice(displacement: Float, threshold: Float): CurationChoice? =
    when {
        !displacement.isFinite() || !threshold.isFinite() || threshold <= 0 -> null
        displacement >= threshold -> CurationChoice.Keep
        displacement <= -threshold -> CurationChoice.Skip
        else -> null
    }
