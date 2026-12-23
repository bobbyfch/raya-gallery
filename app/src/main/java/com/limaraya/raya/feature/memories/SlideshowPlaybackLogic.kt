package com.limaraya.raya.feature.memories

internal enum class SlideshowVideoPhase { Loading, Ready, Ended, Failed }

internal fun slideshowCanRun(
    playing: Boolean,
    foreground: Boolean,
    routeActive: Boolean,
    reviewingScope: Boolean,
    touching: Boolean,
    paging: Boolean,
): Boolean = playing && foreground && routeActive && !reviewingScope && !touching && !paging

internal enum class SlideshowPlaybackAction { Wait, PhotoTimer, PlayVideo, AdvanceVideo, SkipFailedVideo, Stop }

internal fun slideshowPlaybackAction(
    video: Boolean,
    phase: SlideshowVideoPhase,
    canRun: Boolean,
    count: Int,
): SlideshowPlaybackAction {
    if (!canRun || count <= 0) return SlideshowPlaybackAction.Wait
    if (!video) return if (count > 1) SlideshowPlaybackAction.PhotoTimer else SlideshowPlaybackAction.Wait
    return when (phase) {
        SlideshowVideoPhase.Loading, SlideshowVideoPhase.Ready -> SlideshowPlaybackAction.PlayVideo
        SlideshowVideoPhase.Ended -> if (count > 1) SlideshowPlaybackAction.AdvanceVideo else SlideshowPlaybackAction.Stop
        SlideshowVideoPhase.Failed -> if (count > 1) SlideshowPlaybackAction.SkipFailedVideo else SlideshowPlaybackAction.Stop
    }
}

internal fun slideshowVideoProgress(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) 0f else (positionMs.toDouble() / durationMs).coerceIn(0.0, 1.0).toFloat()
