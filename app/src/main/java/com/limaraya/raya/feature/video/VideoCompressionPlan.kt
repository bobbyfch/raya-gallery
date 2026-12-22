package com.limaraya.raya.feature.video

import kotlin.math.roundToLong

internal const val VIDEO_AUDIO_BITRATE = 128_000
internal const val MIN_VIDEO_BITRATE = 150_000

internal enum class VideoCompressionCodec(val mimeType: String, val label: String) {
    Avc("video/avc", "H.264"),
    Hevc("video/hevc", "H.265"),
}

internal data class VideoCompressionPlan(
    val shortSide: Int,
    val videoBitrate: Int,
    val estimatedBytes: Long,
)

/** A size proposal, not a strict quota: device codecs and MP4 overhead vary. */
internal fun estimatedVideoBytes(durationMs: Long, videoBitrate: Int, hasAudio: Boolean): Long =
    (durationMs.coerceAtLeast(0L).toDouble() / 1000 *
        (videoBitrate.coerceAtLeast(0).toDouble() + if (hasAudio) VIDEO_AUDIO_BITRATE else 0) / 8 * 1.04)
        .roundToLong().coerceAtLeast(0L)

internal fun planVideoCompression(
    width: Int,
    height: Int,
    durationMs: Long,
    sourceBytes: Long?,
    requestedShortSide: Int,
    codec: VideoCompressionCodec,
    targetBytes: Long?,
    requireSmaller: Boolean,
    hasAudio: Boolean,
): VideoCompressionPlan? {
    if (width < 2 || height < 2 || durationMs <= 0 ||
        requestedShortSide !in listOf(480, 720, 1080) ||
        (targetBytes != null && targetBytes <= 0)) return null
    val inputShort = minOf(width, height)
    val inputLong = maxOf(width, height)
    // Preserve portrait/landscape aspect; cap the long side too for panoramas.
    val targetShort = minOf(inputShort, requestedShortSide, (1920L * inputShort / inputLong).toInt())
        .let { it / 2 * 2 }
    if (targetShort < 2) return null
    val audio = if (hasAudio) VIDEO_AUDIO_BITRATE else 0
    val base = 4_000_000.0 * targetShort * targetShort / (1080.0 * 1080.0) *
        if (codec == VideoCompressionCodec.Hevc) 0.75 else 1.0
    fun targetVideoRate(bytes: Long, ratio: Double): Double =
        bytes.toDouble() * ratio * 8 * 1000 / durationMs / 1.04 - audio
    val sourceCap = if (requireSmaller && sourceBytes != null && sourceBytes > 0)
        targetVideoRate(sourceBytes, 0.82) else Double.POSITIVE_INFINITY
    val requestedCap = if (targetBytes != null) targetVideoRate(targetBytes, 0.95) else Double.POSITIVE_INFINITY
    val bitrate = minOf(base, sourceCap, requestedCap).coerceAtLeast(MIN_VIDEO_BITRATE.toDouble()).toInt()
    return VideoCompressionPlan(targetShort, bitrate, estimatedVideoBytes(durationMs, bitrate, hasAudio))
}
