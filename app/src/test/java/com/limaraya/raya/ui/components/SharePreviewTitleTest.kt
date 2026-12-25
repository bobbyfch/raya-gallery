package com.limaraya.raya.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SharePreviewTitleTest {
    @Test fun genericCountTitleBothLanguages() {
        assertEquals("1 media file", sharePreviewTitle(1, indonesia = false))
        assertEquals("55 media files", sharePreviewTitle(55, indonesia = false))
        assertEquals("1 berkas media", sharePreviewTitle(1, indonesia = true))
        assertEquals("55 berkas media", sharePreviewTitle(55, indonesia = true))
    }
}
