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

    @Test fun swipeRangePreservesOtherAlbumSelectionAndReversesCleanly() {
        val shown = listOf("a", "b", "c", "d")
        val available = (shown + "other").toSet()
        val baseline = listOf("other", "d")
        assertEquals(listOf("other", "d", "b", "c"), pickerRangeSelection(baseline, shown, 1, 3, available, 9))
        assertEquals(listOf("other", "d", "b"), pickerRangeSelection(baseline, shown, 1, 1, available, 9))
        assertEquals(listOf("other", "d", "c"), pickerRangeSelection(baseline, shown, 2, 0, available, 3))
    }

    @Test fun selectShownKeepsExistingOrderAndRejectsRevokedOrOverflowingRows() {
        assertEquals(
            listOf("outside", "b", "a"),
            pickerAddSelection(listOf("outside", "b"), listOf("gone", "a", "b", "c"), setOf("outside", "a", "b", "c"), 3),
        )
    }

    @Test fun pickerSearchIsCaseInsensitiveAndIncludesAlbumOrPath() {
        assertEquals(true, pickerMatches("IMG_1.JPG", "Camera", "DCIM/Camera", " img_1 "))
        assertEquals(true, pickerMatches("IMG_1.JPG", "Camera", "DCIM/Camera", "camera"))
        assertEquals(true, pickerMatches("IMG_1.JPG", "Camera", "DCIM/Camera", "dcim"))
        assertEquals(false, pickerMatches("IMG_1.JPG", "Camera", "DCIM/Camera", "video"))
    }

    @Test fun mediaTypeKeepsToolInputContractAndAlwaysExcludesTrash() {
        assertEquals(true, PickerMediaType.Photos.accepts(isVideo = false, trashed = false))
        assertEquals(false, PickerMediaType.Photos.accepts(isVideo = true, trashed = false))
        assertEquals(true, PickerMediaType.Videos.accepts(isVideo = true, trashed = false))
        assertEquals(false, PickerMediaType.Videos.accepts(isVideo = false, trashed = false))
        assertEquals(true, PickerMediaType.All.accepts(isVideo = true, trashed = false))
        assertEquals(false, PickerMediaType.All.accepts(isVideo = true, trashed = true))
    }

    @Test fun localReferenceRetainsOriginalRowRevisionAcrossPickerReopening() {
        val before = photoPickerRevisionIdentity("content://media/12", "external", 1, 2, 3, 4)
        val replaced = photoPickerRevisionIdentity("content://media/12", "external", 1, 9, 3, 4)
        val stored = "12\u001f$before"
        assertEquals(before, pickerLocalReferenceIdentity(stored))
        assertEquals(emptyList<String>(), pickerSelection(listOfNotNull(pickerLocalReferenceIdentity(stored)), setOf(replaced), 1))
        assertEquals(null, pickerLocalReferenceIdentity(""))
        assertEquals(null, pickerLocalReferenceIdentity("-1\u001f$before"))
        assertEquals(null, pickerLocalReferenceIdentity("12"))
        assertEquals(null, pickerLocalReferenceIdentity("not-an-id\u001f$before"))
    }
}
