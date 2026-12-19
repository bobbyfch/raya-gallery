package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorFilmDateTest {
    @Test fun validDatesStayLiteral() {
        assertEquals("1996-02-29", editorFilmDate("1996-02-29"))
        assertEquals("2026-12-19", editorFilmDate("2026-12-19"))
    }

    @Test fun emptyPartialOrImpossibleDatesDoNotBecomeTodaysDate() {
        listOf("", "2026-12", "2025-02-29", "2000-13-01", "0000-01-01", "2026-1-3", "yesterday")
            .forEach { assertNull(editorFilmDate(it)) }
    }
}
