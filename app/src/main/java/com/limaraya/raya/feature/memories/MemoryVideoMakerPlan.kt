package com.limaraya.raya.feature.memories

internal val VIDEO_MAKER_TARGET_SECONDS = listOf(15, 30, 60)
internal const val VIDEO_MAKER_MAX_CLIPS = 16
internal const val VIDEO_MAKER_MIN_CLIP_MS = 750L

internal data class VideoMakerSource(
    val key: String,
    val video: Boolean,
    val eligible: Boolean,
    val durationMs: Long,
    val capturedMs: Long,
) {
    val maxClipMs: Long get() = if (video) durationMs.coerceIn(0L, 8_000L) else 4_000L
}

internal data class VideoMakerClip(val key: String, val video: Boolean, val startMs: Long, val durationMs: Long)
internal data class VideoMakerPlan(val clips: List<VideoMakerClip>, val targetSeconds: Int) {
    val durationMs get() = clips.sumOf { it.durationMs }
}

/** The target is a cap, not a promise to duplicate source media or pad empty frames.
 * Source order is preserved if capture dates are incomplete; otherwise chronological.
 * Even sampling includes endpoints. If both media types are available, reserve both. */
internal fun planMemoryVideo(sources: List<VideoMakerSource>, targetSeconds: Int): VideoMakerPlan? {
    if (targetSeconds !in VIDEO_MAKER_TARGET_SECONDS) return null
    val eligible = sources.filter { it.eligible && it.key.isNotBlank() && it.maxClipMs >= VIDEO_MAKER_MIN_CLIP_MS }
        .distinctBy { it.key }
    if (eligible.isEmpty()) return null
    val ordered = if (eligible.all { it.capturedMs > 0L }) eligible.sortedBy { it.capturedMs } else eligible
    val maximum = when (targetSeconds) { 15 -> 6; 30 -> 10; else -> VIDEO_MAKER_MAX_CLIPS }
    val indices = if (ordered.size <= maximum) ordered.indices.toMutableList() else
        List(maximum) { index -> (index.toLong() * (ordered.size - 1) / (maximum - 1)).toInt() }.toMutableList()
    if (ordered.any { it.video } && ordered.any { !it.video }) {
        val selectedType = ordered[indices.first()].video
        if (indices.all { ordered[it].video == selectedType }) {
            val replacement = ordered.indices.first { ordered[it].video != selectedType }
            // Preserve the outer shots; remove one interior shot, then restore chronology.
            indices[indices.size / 2] = replacement
            indices.sort()
        }
    }
    val picked = indices.map(ordered::get)
    val durations = picked.map { minOf(it.maxClipMs, if (it.video) 2_000L else 1_500L) }.toMutableList()
    var remaining = targetSeconds * 1000L - durations.sum()
    while (remaining > 0L) {
        var expanded = false
        // Let videos breathe, but stills can earn up to four seconds.
        for (index in picked.indices) {
            val amount = minOf(remaining, 250L, picked[index].maxClipMs - durations[index])
            if (amount > 0L) {
                durations[index] += amount
                remaining -= amount
                expanded = true
            }
        }
        if (!expanded) break
    }
    return VideoMakerPlan(picked.mapIndexed { index, item ->
        val length = durations[index]
        VideoMakerClip(item.key, item.video,
            if (item.video) (item.durationMs - length).coerceAtLeast(0L) / 2L else 0L, length)
    }, targetSeconds)
}
