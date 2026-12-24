package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class AlbumAppFolderTest {
    @Test fun exactNamespaceOnly() {
        assertEquals("com.whatsapp", albumAppPackage(listOf("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/")))
        assertEquals("org.telegram.messenger", albumAppPackage(listOf("Android/media/org.telegram.messenger/Telegram")))
        assertNull(albumAppPackage(listOf("Pictures/Instagram/")))
        assertNull(albumAppPackage(listOf("Android/media/com.whatsapp/../other")))
        assertNull(albumAppPackage(listOf("Other/Android/media/com.whatsapp/")))
        assertNull(albumAppPackage(listOf("Android/media/com.whatsapp/A", "Android/media/com.whatsapp/B")))
        assertNull(albumAppPackage(listOf("Android/media/com.whatsapp/A", "Android/media/org.telegram.messenger/A")))
        assertNull(albumAppPackage(emptyList()))
    }
}
