package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {
    @Test fun addedAndChangedUseExplicitProviderDates() {
        val parsed = parseQuery("source:download added:7d changed:1d", now)
        assertTrue(parsed.valid)
        assertEquals((now - 7 * 86_400_000L) / 1000L..now / 1000L, parsed.addedRangeSec)
        assertEquals((now - 86_400_000L) / 1000L..now / 1000L, parsed.changedRangeSec)
        assertTrue(parsed.terms.isEmpty())
        assertFalse(parseQuery("added:0d", now).valid)
        assertFalse(parseQuery("changed:999d", now).valid)
        assertEquals(parsed.addedRangeSec, parseQuery(SearchFilterChoice.Photos.toggle("added:7d", "foto"), now).addedRangeSec)
    }

    @Test fun quickSearchChipsWriteNaturalPhrasesNotSyntaxTokens() {
        // Chip menulis kata biasa ke kolom pencarian; hasilnya sama dengan token lama.
        assertEquals(parseQuery("added:7d", now).addedRangeSec,
            parseQuery("baru disimpan", now).addedRangeSec)
        assertEquals(parseQuery("changed:7d", now).changedRangeSec,
            parseQuery("recently changed", now).changedRangeSec)
        assertEquals(SearchMediaSource.Download, parseQuery("unduhan", now).source)
        assertTrue(parseQuery("video 4K", now).only4k)
        assertTrue(parseQuery("video di atas 50 MB", now).minSize == 50_000_000L)
        assertTrue(parseQuery("video over 50 MB", now).minSize == 50_000_000L)
        assertTrue(parseQuery("baru disimpan", now).terms.isEmpty())
        assertEquals("", clearSearchFilters("baru disimpan unduhan 4K"))
        assertTrue(SearchFilterChoice.FourK.activeIn("4K"))
        assertTrue(SearchFilterChoice.Large.activeIn("di atas 50 MB"))
    }


    // 19 Des 2026 12:00 waktu lokal perangkat uji; rentang relatif dihitung
    // dari nilai ini, bukan jam dinding.
    private val now: Long = java.util.Calendar.getInstance().apply {
        set(2026, java.util.Calendar.DECEMBER, 19, 12, 0, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `jenis media dikenali dan dikeluarkan dari istilah`() {
        val video = parseQuery("video pantai", now)
        assertTrue(video.onlyVideo)
        assertEquals(listOf("pantai"), video.terms)

        val foto = parseQuery("foto kucing", now)
        assertTrue(foto.onlyPhoto)
        assertFalse(foto.onlyVideo)

        assertTrue(parseQuery("screenshot kemarin", now).onlyScreenshot)
        assertTrue(parseQuery("gif lucu", now).onlyGif)
    }

    @Test
    fun `frasa tanggal menjadi rentang`() {
        val kemarin = parseQuery("kemarin", now)
        assertTrue(kemarin.fromMs != null && kemarin.toMs != null)
        // Akhir rentang inklusif: 23:59:59.999 kemarin.
        assertEquals(24L * 60 * 60 * 1000 - 1, kemarin.toMs!! - kemarin.fromMs!!)
        assertTrue(kemarin.toMs!! < now)

        val hariIni = parseQuery("hari ini", now)
        assertEquals(now, hariIni.toMs)
        assertTrue(hariIni.fromMs!! < now)
    }

    @Test
    fun `tahun eksplisit menjadi rentang satu tahun`() {
        val q = parseQuery("foto 2024", now)
        assertTrue(q.onlyPhoto)
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = q.fromMs!!
        assertEquals(2024, cal.get(java.util.Calendar.YEAR))
        cal.timeInMillis = q.toMs!!
        assertEquals(2024, cal.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.DECEMBER, cal.get(java.util.Calendar.MONTH))
        assertTrue(q.terms.isEmpty())
    }

    @Test
    fun `ukuran dengan operator`() {
        assertEquals(50_000_000L, parseQuery(">50mb", now).minSize)
        assertEquals(10_000_000L, parseQuery("<10 mb", now).maxSize)
        assertEquals(1_000_000_000L, parseQuery("di atas 1gb", now).minSize)
        assertEquals(500_000L, parseQuery("lebih kecil 500kb", now).maxSize)
        // Tanpa operator dianggap batas bawah.
        assertEquals(50_000_000L, parseQuery("50mb", now).minSize)
    }

    @Test
    fun `stopword dibuang istilah dipertahankan`() {
        val q = parseQuery("foto yang di pantai", now)
        assertEquals(listOf("pantai"), q.terms)
    }

    @Test
    fun `fuzzy substring awalan dan subsequence`() {
        assertEquals(100, fuzzyScore("pan", "pantai.jpg"))
        assertTrue(fuzzyScore("antai", "pantai.jpg") in 1..99)
        assertTrue(fuzzyScore("pnt", "pantai.jpg") > 0)
        assertEquals(-1, fuzzyScore("xyz", "pantai.jpg"))
        assertEquals(0, fuzzyScore("", "pantai.jpg"))
    }

    @Test
    fun menuFiltersReplaceConflictingTokensAndKeepFileNames() {
        val switched = SearchFilterChoice.Videos.toggle("foto myphoto.jpg kemarin", "video")
        val parsed = parseQuery(switched, now)
        assertTrue(parsed.onlyVideo)
        assertFalse(parsed.onlyPhoto)
        assertEquals(listOf("myphoto.jpg"), parsed.terms)
        assertEquals("myphoto.jpg kemarin", SearchFilterChoice.Videos.toggle(switched, "video"))
        val recent = SearchFilterChoice.Recent.toggle("video kemarin concert", "last 7 days")
        assertEquals(listOf("concert"), parseQuery(recent, now).terms)
        assertEquals(parseQuery("last 7 days", now).fromMs, parseQuery(recent, now).fromMs)
        val screenshot = SearchFilterChoice.Screenshots.toggle("res:4k video birthday", "screenshot")
        val screenQuery = parseQuery(screenshot, now)
        assertTrue(screenQuery.onlyScreenshot)
        assertFalse(screenQuery.only4k)
        assertFalse(screenQuery.onlyVideo)
        assertEquals(listOf("birthday"), screenQuery.terms)
    }

    @Test
    fun menuFilterMatchesWholeTokenAndReplacesSizeRule() {
        assertFalse(SearchFilterChoice.Photos.activeIn("myphoto.jpg"))
        assertTrue(SearchFilterChoice.Screenshots.activeIn("TANGKAPAN LAYAR"))
        val result = SearchFilterChoice.Large.toggle("video <10mb music", ">=50mb")
        assertEquals(50_000_000L, parseQuery(result, now).minSize)
        assertEquals(null, parseQuery(result, now).maxSize)
        assertEquals(listOf("music"), parseQuery(result, now).terms)
    }

    @Test
    fun bilingualMediaTemplatesAndExplicitMetadataTokens() {
        val english = parseQuery("screenshots last 7 days", now)
        val indonesia = parseQuery("tangkapan layar 7 hari terakhir", now)
        assertEquals(english, indonesia)
        assertTrue(english.onlyScreenshot)
        val mixed = parseQuery("video res:4k format:mp4 band", now)
        assertTrue(mixed.only4k)
        assertEquals(setOf("mp4"), mixed.extensions)
        assertEquals(listOf("band"), mixed.terms)
    }

    @Test fun facetsParseCalendarTagsAndSourceWithoutBecomingFreeText() {
        val query = parseQuery("source:camera date:2026-12 tag:\"Family Trip\" rating:>=4 format:jpg", now)
        assertTrue(query.valid)
        assertEquals(SearchMediaSource.Camera, query.source)
        assertEquals(setOf("family trip"), query.requiredTags)
        assertEquals(listOf(">=" to 4), query.ratings)
        assertEquals(setOf("jpg"), query.extensions)
        assertTrue(query.terms.isEmpty())
        val start = java.util.Calendar.getInstance().apply { timeInMillis = query.fromMs!! }
        val end = java.util.Calendar.getInstance().apply { timeInMillis = query.toMs!! }
        assertEquals(1, start.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(31, end.get(java.util.Calendar.DAY_OF_MONTH))
        assertFalse(parseQuery("date:2026-02-30", now).valid)
        assertFalse(parseQuery("source:madeup", now).valid)
        assertFalse(parseQuery("rating:>=9", now).valid)
        assertFalse(parseQuery("tag:\"unterminated", now).valid)
        assertTrue(parseQuery("match:exact", now).exactMatch)
    }

    @Test fun togglingFacetsPreservesOtherQuotedTags() {
        val initial = "tag:\"Family  video source:camera\""
        val updated = toggleSearchFacet(initial, "source", "download")
        assertEquals(setOf("family  video source:camera"), parseQuery(updated, now).requiredTags)
        assertEquals(SearchMediaSource.Download, parseQuery(updated, now).source)
        val photo = SearchFilterChoice.Photos.toggle(updated, "photo")
        assertEquals(setOf("family  video source:camera"), parseQuery(photo, now).requiredTags)
        assertTrue(parseQuery(photo, now).onlyPhoto)
        val tag = toggleSearchFacet("photo", "tag", "Family Trip")
        assertEquals(setOf("family trip"), parseQuery(tag, now).requiredTags)
        assertTrue(parseQuery(toggleSearchFacet(tag, "tag", "Family Trip"), now).requiredTags.isEmpty())
    }

    @Test fun resetFiltersKeepsNameAndRemovesOnlyRecognizedFilters() {
        val raw = "Holiday DSC_2026.jpg photo tag:\"Family video source:camera\" >50mb source:download res:4k date:2026-12 format:jpg"
        assertEquals("Holiday DSC_2026.jpg", clearSearchFilters(raw))
        assertTrue(hasSearchFilters(raw))
        assertFalse(hasSearchFilters("  Holiday   DSC_2026.jpg "))
        assertEquals("myphoto.jpg", clearSearchFilters("last 7 days myphoto.jpg screenshot"))
    }

    @Test fun monthSelectionReplacesNaturalDateButPreservesQuotedLabels() {
        val changed = toggleSearchMonth("Sunset last 7 days tag:\"Family 2024\"", "2025-04")
        val parsed = parseQuery(changed, now)
        val expected = parseQuery("date:2025-04", now)
        assertTrue(parsed.valid)
        assertEquals(expected.fromMs, parsed.fromMs)
        assertEquals(expected.toMs, parsed.toMs)
        assertEquals(setOf("family 2024"), parsed.requiredTags)
        assertEquals(listOf("sunset"), parsed.terms)
        assertEquals("Sunset tag:\"Family 2024\"", toggleSearchMonth(changed, "2025-04"))
    }

    @Test fun rawAndScreenRecordingRulesPreserveExplicitExtensions() {
        assertTrue(parseQuery("RAW pantai", now).onlyRaw)
        assertEquals(listOf("pantai"), parseQuery("RAW pantai", now).terms)
        val legacy = parseQuery("format:dng", now)
        assertFalse(legacy.onlyRaw)
        assertEquals(setOf("dng"), legacy.extensions)
        assertEquals(parseQuery("screen recordings", now), parseQuery("rekaman layar", now))
        assertTrue(parseQuery("screen recordings", now).onlyScreenRecording)
        assertTrue(parseQuery("screen recordings", now).terms.isEmpty())
        val recording = SearchFilterChoice.ScreenRecordings.toggle("video 4K tag:\"Family Trip\" sunset", "screen recordings")
        val parsed = parseQuery(recording, now)
        assertTrue(parsed.onlyScreenRecording)
        assertTrue(parsed.only4k)
        assertEquals(setOf("family trip"), parsed.requiredTags)
        assertEquals(listOf("sunset"), parsed.terms)
        val raw = parseQuery(SearchFilterChoice.Raw.toggle(recording, "RAW"), now)
        assertTrue(raw.onlyRaw)
        assertFalse(raw.onlyScreenRecording)
        assertFalse(raw.only4k)
        assertEquals(setOf("family trip"), raw.requiredTags)
        assertEquals("sunset", clearSearchFilters("screen recordings sunset"))
    }

    @Test fun screenRecordingClassifierRequiresVideoAndStrongNamingHint() {
        assertTrue(isLikelyScreenRecording(true, "DCIM/Screen recordings/", "", "video.mp4"))
        assertTrue(isLikelyScreenRecording(true, "MIUI/screenrecorder/", "", "video.mp4"))
        assertTrue(isLikelyScreenRecording(true, "Movies/", "", "Screen_Recording_2026.mp4"))
        assertFalse(isLikelyScreenRecording(false, "DCIM/Screen recordings/", "", "image.jpg"))
        assertFalse(isLikelyScreenRecording(true, "Movies/", "", "my screen recording party.mp4"))
        assertFalse(isLikelyScreenRecording(true, "DCIM/Camera/", "", "ScreenRecorderparty.mp4"))
    }

    @Test fun longerWordsTolerateOneTypoButNeverNumericOrShortNoise() {
        assertTrue(fuzzyScore("pamtai", "pantai.jpg") > 0)
        assertTrue(fuzzyScore("patnai", "pantai.jpg") > 0)
        assertTrue(fuzzyScore("pantaai", "pantai.jpg") > 0)
        assertTrue(fuzzyScore("panai", "pantai.jpg") > 0)
        assertEquals(-1, fuzzyScore("pamxai", "pantai.jpg"))
        assertEquals(-1, fuzzyScore("pxn", "pan.jpg"))
        assertEquals(-1, fuzzyScore("123456", "123956.jpg"))
        assertTrue(fuzzyScore("pantai", "pantai.jpg") > fuzzyScore("patnai", "pantai.jpg"))
    }

    @Test fun onlySmartFacetsRequireInsightSnapshot() {
        assertFalse(parseQuery("pantai video 4k", now).requiresSmartInsights)
        assertFalse(parseQuery("RAW format:arw", now).requiresSmartInsights)
        assertFalse(parseQuery("tag:\"Family Trip\" rating:>=4", now).requiresSmartInsights)
        assertTrue(parseQuery("hdr:yes", now).requiresSmartInsights)
        assertTrue(parseQuery("quality:blurry", now).requiresSmartInsights)
        assertTrue(parseQuery("camera:\"Pixel 9\"", now).requiresSmartInsights)
    }
}
