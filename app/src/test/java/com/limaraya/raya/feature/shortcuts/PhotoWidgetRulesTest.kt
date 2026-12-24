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
    @Test fun widgetShapesStayBoundedAndKeepTheirSilhouette() {
        assertEquals(384 to 192, photoWidgetRenderSize(PhotoWidgetStyle.Rounded, 400, 100))
        assertEquals(192 to 384, photoWidgetRenderSize(PhotoWidgetStyle.Rounded, 100, 400))
        assertEquals(384 to 384, photoWidgetRenderSize(PhotoWidgetStyle.Rounded, 0, 0))
        assertEquals(384 to 384, photoWidgetRenderSize(PhotoWidgetStyle.Bloom, 400, 100))
        assertEquals(384 to 384, photoWidgetRenderSize(PhotoWidgetStyle.Circle, 100, 400))
        assertEquals(307 to 384, photoWidgetRenderSize(PhotoWidgetStyle.Print, 400, 100))
        val peak = -kotlin.math.PI / 2.0
        for (petal in 0 until 5) {
            val angle = peak + 2.0 * kotlin.math.PI * petal / 5.0
            assertEquals(1.0, bloomWidgetRadius(angle), 0.00001)
            assertEquals(0.58, bloomWidgetRadius(angle + kotlin.math.PI / 5.0), 0.00001)
        }
        assertEquals(PhotoWidgetStyle.entries.size, PhotoWidgetStyle.entries.map { it.storageKey }.distinct().size)
    }
    @Test fun pinRequiresCorrectLiveTokenAndBoundWidgetId() {
        assertTrue(acceptPhotoWidgetPin("t", "t", 100L, 101L, 7, true))
        assertFalse(acceptPhotoWidgetPin("t", null, 100L, 101L, 7, true))
        assertFalse(acceptPhotoWidgetPin("t", "x", 100L, 101L, 7, true))
        assertFalse(acceptPhotoWidgetPin("t", "t", 102L, 101L, 7, true))
        assertFalse(acceptPhotoWidgetPin("t", "t", 100L, 101L, 0, true))
        assertFalse(acceptPhotoWidgetPin("t", "t", 100L, 101L, 7, false))
    }
}
