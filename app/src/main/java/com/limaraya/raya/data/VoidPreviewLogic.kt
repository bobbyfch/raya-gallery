package com.limaraya.raya.data

/** Only observations of detected input traces, never guesses based on a missing source tag. */
internal enum class VoidTraceCategory {
    Gps, DeviceExif, CaptureDetails, Xmp, Iptc, AiCredentials,
}

internal data class VoidSourceObservation(
    val readableHeader: Boolean,
    val categories: Set<VoidTraceCategory>,
)

internal data class VoidPreviewSummary(
    val selected: Int,
    val verified: Int,
    val unsupported: Int,
    val notVerified: Int,
    val limitReached: Int,
    val unknownSources: Int,
    val detected: Map<VoidTraceCategory, Int>,
    val formats: Set<String>,
    val bytes: Long,
)

internal fun summarizeVoidPreview(
    selected: Int,
    observations: List<VoidSourceObservation>,
    formats: Set<String>,
    bytes: Long,
    unsupported: Int,
    notVerified: Int,
    limitReached: Int,
): VoidPreviewSummary {
    require(selected == observations.size + unsupported + notVerified + limitReached)
    val counts = linkedMapOf<VoidTraceCategory, Int>()
    for (category in VoidTraceCategory.entries) {
        val count = observations.count { it.readableHeader && category in it.categories }
        if (count > 0) counts[category] = count
    }
    return VoidPreviewSummary(
        selected = selected, verified = observations.size, unsupported = unsupported,
        notVerified = notVerified, limitReached = limitReached,
        unknownSources = observations.count { !it.readableHeader },
        detected = counts, formats = formats, bytes = bytes,
    )
}
