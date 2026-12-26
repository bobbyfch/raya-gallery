package com.limaraya.raya.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RayaActionSheetTest {
    @Test fun shortPathBecomesBreadcrumbWithoutTrailingSlash() {
        assertEquals("DCIM › Camera", rayaDisplayPath("DCIM/Camera/"))
        assertEquals("Pictures", rayaDisplayPath("Pictures/"))
        assertEquals("Pictures › Raya › 2026", rayaDisplayPath("Pictures/Raya/2026/"))
    }

    @Test fun deepPathKeepsOnlyLastTwoFolders() {
        assertEquals(
            "… › Media › WhatsApp Images",
            rayaDisplayPath("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/"),
        )
    }

    @Test fun absoluteStoragePrefixIsDropped() {
        assertEquals("DCIM › Camera", rayaDisplayPath("/storage/emulated/0/DCIM/Camera"))
        assertEquals("DCIM", rayaDisplayPath("sdcard/DCIM/"))
    }

    @Test fun blankPathStaysBlank() {
        assertEquals("", rayaDisplayPath(""))
        assertEquals("", rayaDisplayPath("/"))
    }

    @Test fun storageJargonIsHumanizedButCardIdPassesThrough() {
        assertNotEquals("primary", rayaStorageLabel("primary"))
        assertNotEquals("external_primary", rayaStorageLabel("external_primary"))
        assertEquals("1234-ABCD", rayaStorageLabel("1234-ABCD"))
    }
}
