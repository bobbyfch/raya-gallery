package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {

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
}
