package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoPickerLogicTest {
    @Test fun orderedPicksAcrossTabsUseWholeScopeAndRespectCap() {
        val available = setOf("album-a:1", "album-b:2", "all:3")
        val first = togglePickerSelection(emptyList(), "album-b:2", available, 2)
        val second = togglePickerSelection(first, "album-a:1", available, 2)
        assertEquals(listOf("album-b:2", "album-a:1"), second)
        assertEquals(second, togglePickerSelection(second, "all:3", available, 2))
        assertEquals(listOf("album-a:1"), togglePickerSelection(second, "album-b:2", available, 2))
    }

    @Test fun revokedOrReusedRowsCannotApplyAndOldDraftCannotBeResurrected() {
        val old = "content://photo/12\u001fexternal\u001f100"
        val replacement = "content://photo/12\u001fexternal\u001f200"
        val kept = "content://photo/24\u001fexternal\u001f100"
        val latest = setOf(replacement, kept)
        val cleaned = pickerSelection(listOf(old, kept, old), latest, 9)
        assertEquals(listOf(kept), cleaned)
        assertEquals(cleaned, togglePickerSelection(cleaned, old, latest, 9))
        assertEquals(cleaned, pickerSelection(cleaned, latest + old, 9))
        assertEquals(listOf(kept, replacement), togglePickerSelection(cleaned, replacement, latest, 9))
    }

    @Test fun selectedRowRevisionChangesIdentity() {
        val baseline = photoPickerRevisionIdentity("key", "volume", 1, 2, 3, 4)
        val changed = photoPickerRevisionIdentity("key", "volume", 1, 5, 3, 4)
        assertEquals(emptyList<String>(), pickerSelection(listOf(baseline), setOf(changed), 9))
    }

    @Test fun restoredOversizedOrDuplicateSelectionIsBounded() {
        assertEquals(listOf("b", "a"), pickerSelection(listOf("b", "b", "a", "c"), setOf("a", "b", "c"), 2))
        assertEquals(emptyList<String>(), pickerSelection(listOf("a"), setOf("a"), 0))
    }
}
