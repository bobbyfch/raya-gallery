package com.limaraya.raya.data
import org.junit.Assert.*
import org.junit.Test
class MomentClutterTest {
    @Test fun filtersAreViewOnlyAndIndependent() {
        assertTrue(momentClutterVisible(true,"Pictures/Screenshots/","Screenshots",false,false))
        assertFalse(momentClutterVisible(true,"Pictures/Screenshots/","Screenshots",true,false))
        assertTrue(momentClutterVisible(true,"Pictures/Screenshots/","Screenshots",false,true))
        assertFalse(momentClutterVisible(false,"Download/sub/","sub",false,true))
        assertFalse(momentClutterVisible(false,"","Downloads",false,true))
        assertTrue(momentClutterVisible(false,"DCIM/Camera/","Camera",true,true))
        assertTrue(momentClutterVisible(false,"Pictures/DownloadedArt/","DownloadedArt",true,true))
        assertTrue(momentClutterVisible(false,"Pictures/WhatsApp Images/","WhatsApp Images",true,true))
    }
}
