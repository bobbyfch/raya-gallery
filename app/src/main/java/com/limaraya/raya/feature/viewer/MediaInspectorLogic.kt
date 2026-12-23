package com.limaraya.raya.feature.viewer

import java.util.Locale

/** The inspector uses the same 32 × 64 limits and comma-list format as Raya's
 * existing metadata editor. The pending input is part of the draft even if its
 * Add action has not yet been pressed. */
internal fun inspectorLabels(value: String, ignoreCase: Boolean = false): List<String> =
    value.splitToSequence(',')
        .map { it.trim().take(64) }
        .filter(String::isNotEmpty)
        .distinctBy { if (ignoreCase) it.lowercase(Locale.ROOT) else it }
        .take(32)
        .toList()

internal fun inspectorLabelText(current: String, pending: String, ignoreCase: Boolean = false): String =
    inspectorLabels("$current,$pending", ignoreCase).joinToString(", ")
