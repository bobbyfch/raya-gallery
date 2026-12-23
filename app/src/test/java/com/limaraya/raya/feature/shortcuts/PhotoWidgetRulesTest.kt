package com.limaraya.raya.feature.shortcuts

import org.junit.Assert.*
import org.junit.Test

class PhotoWidgetRulesTest {
    private fun allowed(id: Long = 1, key: String = "content://media/external/images/media/1",
                        added: Long = 10, mime: String = "image/jpeg", trashed: Boolean = false,
                        video: Boolean = false, animated: Boolean = false, external: Boolean = false, raw: Boolean = false) =
        canExportWidgetPhoto(id,key,added,mime,trashed,video,animated,external,raw)

    @Test fun onlyStableLocalStills() {
        assertTrue(allowed())
        assertFalse(allowed(id=-1))
        assertFalse(allowed(key="content://com.example.vault/1"))
        assertFalse(allowed(added=0))
        assertFalse(allowed(mime="video/mp4"))
        assertFalse(allowed(trashed=true))
        assertFalse(allowed(video=true))
        assertFalse(allowed(animated=true))
        assertFalse(allowed(external=true))
        assertFalse(allowed(raw=true))
    }

    @Test fun boundedAspectPreservingDecode() {
        assertEquals(384 to 288, photoWidgetDecodeSize(4000,3000))
        assertEquals(288 to 384, photoWidgetDecodeSize(3000,4000))
        assertEquals(384 to 1, photoWidgetDecodeSize(Int.MAX_VALUE,1))
        assertEquals(64 to 32, photoWidgetDecodeSize(64,32))
        assertNull(photoWidgetDecodeSize(0,100))
        assertTrue(PHOTO_WIDGET_MAX_EDGE*PHOTO_WIDGET_MAX_EDGE*4 < 1024*1024)
    }
}
