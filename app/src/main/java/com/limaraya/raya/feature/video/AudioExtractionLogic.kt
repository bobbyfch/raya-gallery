package com.limaraya.raya.feature.video

internal const val EXTRACTED_AUDIO_MIME = "audio/mp4"
internal const val EXTRACTED_AUDIO_CODEC = "audio/mp4a-latm" // AAC in an MP4/M4A container.

internal enum class AudioInputKind { VideoWithAudio, VideoWithoutAudio, Unsupported }

/** Validate actual media tracks, not the source filename or provider MIME alone. */
internal fun audioInputKind(trackMimes: List<String>): AudioInputKind = when {
    trackMimes.none { it.startsWith("video/") } -> AudioInputKind.Unsupported
    trackMimes.none { it.startsWith("audio/") } -> AudioInputKind.VideoWithoutAudio
    else -> AudioInputKind.VideoWithAudio
}

/** Refuse empty, video-containing, or unexpected audio exports. */
internal fun isValidExtractedAudio(trackMimes: List<String>, sampleBytes: Long): Boolean =
    trackMimes == listOf(EXTRACTED_AUDIO_CODEC) && sampleBytes > 0

internal fun audioCopyName(sourceName: String, suffix: String): String {
    require(suffix.matches(Regex("[a-f0-9]{8,12}")))
    val stem = sourceName.substringBeforeLast('.')
        .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").trim(' ', '.')
        .take(48).trim(' ', '.').ifBlank { "audio" }
    return "${stem}-audio-$suffix.m4a"
}
