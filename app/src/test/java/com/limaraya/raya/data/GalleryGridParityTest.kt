package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryGridParityTest {
    @Test fun responsivePreviewUsesGalleryPaneNotSettingsWindow() {
        assertEquals(320, galleryContentWidthDp(320, 640))
        assertEquals(756, galleryContentWidthDp(840, 390))
        assertEquals(484, galleryContentWidthDp(568, 320))
        assertEquals(400, galleryContentWidthDp(400, 320))
        assertEquals(568, galleryContentWidthDp(568, 720))
        assertEquals(756, galleryContentWidthDp(840, 600))
        assertEquals(1160, galleryContentWidthDp(1244, 800))
        assertEquals(6, adaptiveGridColumns(4, galleryContentWidthDp(840, 600)))
        assertEquals(5, adaptiveGridColumns(6, galleryContentWidthDp(320, 640)))
        assertEquals(4, adaptiveAlbumColumns(5, 320))
        assertEquals(5, adaptiveAlbumColumns(5, 390))
        assertEquals(1, adaptiveAlbumColumns(5, 60))
    }

    @Test fun albumDensityUsesAvailableWindowAndKeepsCaptionVisible() {
        assertEquals(2, adaptiveAlbumColumns(1, 320, 568))
        assertEquals(2, adaptiveAlbumColumns(2, 390, 840))
        assertEquals(3, adaptiveAlbumColumns(2, 484, 288))
        assertEquals(5, adaptiveAlbumColumns(2, 1196, 840))
        assertTrue(adaptiveAlbumColumns(2, 484, 288, 2f) >= adaptiveAlbumColumns(2, 484, 288))
        assertEquals(1, adaptiveAlbumColumns(2, 60, 200))
    }

    @Test fun dateHeadersRespectSortExplicitGroupingAndEverySetting() {
        assertEquals(TimelineGrouping.None, galleryDateGrouping(false, TimelineGrouping.Year, DateHeaderStyle.Lengkap, 4, false))
        assertEquals(TimelineGrouping.None, galleryDateGrouping(true, TimelineGrouping.Year, DateHeaderStyle.Sembunyi, 4, false))
        assertEquals(TimelineGrouping.None, galleryDateGrouping(true, TimelineGrouping.None, DateHeaderStyle.Ringkas, 4, false))
        assertEquals(TimelineGrouping.Year, galleryDateGrouping(true, TimelineGrouping.Year, DateHeaderStyle.Lengkap, 4, false))
        assertEquals(TimelineGrouping.Month, galleryDateGrouping(true, null, DateHeaderStyle.Ringkas, 4, false))
        assertEquals(TimelineGrouping.Month, galleryDateGrouping(true, null, DateHeaderStyle.Lengkap, 2, true))
        assertEquals(TimelineGrouping.Day, galleryDateGrouping(true, null, DateHeaderStyle.Lengkap, 4, true))
    }

    @Test fun galleryAndPreviewShareMosaicAndBadgeDensityRules() {
        assertEquals(1f, galleryThumbnailAspectRatio(10L, GridLayoutMode.Grid))
        assertEquals(0.75f, galleryThumbnailAspectRatio(10L, GridLayoutMode.Mosaic))
        assertEquals(1.25f, galleryThumbnailAspectRatio(11L, GridLayoutMode.Mosaic))
        assertEquals(1.25f, galleryThumbnailAspectRatio(9_000_000_001L, GridLayoutMode.Mosaic))
        assertEquals(79f, galleryTileWidthDp(329f, 4f, 3, 4))
        assertTrue(compactGridBadges(79f, 1f))
        assertTrue(compactGridBadges(110f, 1.4f))
        assertFalse(compactGridBadges(110f, 1f))
    }
}
