package com.limaraya.raya.feature.editor

import java.time.LocalDate
import java.time.format.DateTimeParseException

private val filmDateShape = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

internal fun editorFilmDate(input: String): String? {
    if (!filmDateShape.matches(input)) return null
    return try {
        LocalDate.parse(input).takeIf { it.year > 0 }?.toString()
    } catch (_: DateTimeParseException) {
        null
    }
}
