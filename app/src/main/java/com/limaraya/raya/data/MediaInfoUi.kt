package com.limaraya.raya.data

/** Compact source label. A metadata label does not prove how a file was made. */
internal fun mediaAiSourceLabel(
    source: String?,
    confidence: AiConfidence?,
    field: String?,
): String? {
    val name = source?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val uncertain = confidence == null || confidence == AiConfidence.Rendah ||
        mediaAiFilenameHint(field)
    val prefix = if (uncertain) t("Possible AI", "Mungkin AI") else t("AI label", "Label AI")
    return if (name.equals("AI", ignoreCase = true)) prefix else "$prefix · $name"
}

internal fun mediaAiFilenameHint(field: String?): Boolean =
    field?.filterNot(Char::isWhitespace).equals("filename", ignoreCase = true)

internal fun mediaInfoSummary(
    size: String?,
    width: Int,
    height: Int,
    type: String?,
    duration: String?,
): String = listOfNotNull(
    size?.trim()?.takeIf(String::isNotEmpty),
    if (width > 0 && height > 0) "$width × $height" else null,
    type?.trim()?.takeIf(String::isNotEmpty),
    duration?.trim()?.takeIf(String::isNotEmpty),
).joinToString(" · ")

internal data class MediaInfoEdits(val tags: Set<String>, val rating: Int, val caption: String)

internal fun mediaInfoEdits(tagsText: String, rating: Int, caption: String): MediaInfoEdits = MediaInfoEdits(
    tags = tagsText.splitToSequence(',').map { it.trim().take(64) }
        .filter(String::isNotEmpty).distinct().take(32).toSet(),
    rating = rating.coerceIn(0, 5),
    caption = caption.trim().take(2000),
)
