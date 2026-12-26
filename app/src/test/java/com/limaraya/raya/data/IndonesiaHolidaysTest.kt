package com.limaraya.raya.data

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class IndonesiaHolidaysTest {
    private fun row(
        date: String = "2026-08-17",
        localName: String = "Hari Ulang Tahun Kemerdekaan Republik Indonesia",
        name: String = "Independence Day",
        country: String = "ID",
        global: Boolean = true,
        types: String = "[\"Public\"]",
    ): String =
        """{"date":"$date","localName":"$localName","name":"$name","countryCode":"$country","fixed":true,"global":$global,"counties":null,"launchYear":null,"types":$types}"""

    @Test fun parsesValidNagerPayloadSortedAndDeduped() {
        val parsed = parseNagerHolidays(
            "[${row()},${row(date = "2026-01-01", localName = "Tahun Baru Masehi", name = "New Year's Day")},${row()}]",
            2026,
        )
        assertEquals(2, parsed.size)
        assertEquals(LocalDate.of(2026, 1, 1), parsed[0].date)
        assertEquals("Hari Ulang Tahun Kemerdekaan Republik Indonesia", parsed[1].localName)
    }

    @Test fun rejectsWrongCountryYearNonPublicMalformedAndOversized() {
        assertThrows(Exception::class.java) { parseNagerHolidays("[${row(country = "US")}]", 2026) }
        assertThrows(Exception::class.java) { parseNagerHolidays("[${row(date = "2027-08-17")}]", 2026) }
        assertThrows(Exception::class.java) { parseNagerHolidays("[${row(types = "[\"Bank\"]")}]", 2026) }
        assertThrows(Exception::class.java) { parseNagerHolidays("[${row(global = false)}]", 2026) }
        assertThrows(Exception::class.java) { parseNagerHolidays("not-json", 2026) }
        assertThrows(Exception::class.java) { parseNagerHolidays("[" + " ".repeat(128 * 1024) + "]", 2026) }
        assertThrows(Exception::class.java) { parseNagerHolidays("[]", 2026) }
    }

    @Test fun cacheRoundTripsAndCorruptCacheFailsClosed() {
        val holidays = bundledIndonesiaHolidays(2026).take(3)
        val raw = encodeHolidayCache(2026, 1_700_000_000_000L, holidays)
        val decoded = decodeHolidayCache(raw, 2026)
        assertEquals(HolidaySource.Cache, decoded?.source)
        assertEquals(1_700_000_000_000L, decoded?.fetchedAtMs)
        assertEquals(holidays, decoded?.holidays)
        assertNull(decodeHolidayCache(raw, 2027))
        assertNull(decodeHolidayCache("{broken", 2026))
        assertNull(decodeHolidayCache(null, 2026))
        assertNull(decodeHolidayCache("", 2026))
    }

    @Test fun cacheFreshnessUsesThirtyDayTtl() {
        val fetched = 1_700_000_000_000L
        assertTrue(holidayCacheFresh(fetched, fetched))
        assertTrue(holidayCacheFresh(fetched, fetched + HOLIDAY_CACHE_TTL_MS))
        assertFalse(holidayCacheFresh(fetched, fetched + HOLIDAY_CACHE_TTL_MS + 1))
        assertFalse(holidayCacheFresh(fetched, fetched - 1))
        assertFalse(holidayCacheFresh(0L, fetched))
    }

    @Test fun bundledFallbackCoversCurrentAndNextYearOnly() {
        assertEquals(17, bundledIndonesiaHolidays(2026).size)
        assertEquals(18, bundledIndonesiaHolidays(2027).size)
        assertTrue(bundledIndonesiaHolidays(2026).any { it.date == LocalDate.of(2026, 8, 17) })
        assertTrue(bundledIndonesiaHolidays(2027).any { it.date == LocalDate.of(2027, 12, 26) })
        assertTrue(bundledIndonesiaHolidays(2028).isEmpty())
        assertEquals(
            HolidaySource.Bundled,
            fallbackHolidayYear(2026, null).source,
        )
    }

    @Test fun apiUrlContainsOnlyYearAndCountry() {
        assertEquals(
            "https://date.nager.at/api/v3/PublicHolidays/2026/ID",
            holidayApiUrl(2026),
        )
        assertThrows(IllegalArgumentException::class.java) { holidayApiUrl(1999) }
    }

    @Test fun automaticOffNeverFetchesAndReturnsBundled() = runBlocking {
        var calls = 0
        val loaded = loadIndonesiaHolidaysWithCache(
            today = LocalDate.of(2026, 12, 26),
            automatic = false,
            nowMs = 1_800_000_000_000L,
            readCache = { null },
            writeCache = { _, _ -> error("must not write") },
            fetcher = { calls++; error("must not fetch") },
        )
        assertEquals(0, calls)
        assertEquals(listOf(2026, 2027), loaded.map { it.year })
        assertEquals(listOf(17, 18), loaded.map { it.holidays.size })
        assertTrue(loaded.all { it.source == HolidaySource.Bundled })
    }

    @Test fun freshCacheWinsWithoutNetwork() = runBlocking {
        val now = 1_800_000_000_000L
        val cache = mutableMapOf(
            2026 to encodeHolidayCache(2026, now, bundledIndonesiaHolidays(2026).take(2)),
            2027 to encodeHolidayCache(2027, now, bundledIndonesiaHolidays(2027).take(2)),
        )
        var calls = 0
        val loaded = loadIndonesiaHolidaysWithCache(
            today = LocalDate.of(2026, 6, 1),
            automatic = true,
            nowMs = now,
            readCache = { cache[it] },
            writeCache = { _, _ -> error("must not write") },
            fetcher = { calls++; error("must not fetch") },
        )
        assertEquals(0, calls)
        assertTrue(loaded.all { it.source == HolidaySource.Cache })
        assertEquals(listOf(2, 2), loaded.map { it.holidays.size })
    }

    @Test fun staleCacheFetchesCurrentAndNextYearAndWritesCache() = runBlocking {
        val now = 1_800_000_000_000L
        val cache = mutableMapOf<Int, String?>(
            2026 to encodeHolidayCache(2026, now - HOLIDAY_CACHE_TTL_MS - 1, bundledIndonesiaHolidays(2026).take(1)),
        )
        val fetchedYears = mutableListOf<Int>()
        val loaded = loadIndonesiaHolidaysWithCache(
            today = LocalDate.of(2026, 6, 1),
            automatic = true,
            nowMs = now,
            readCache = { cache[it] },
            writeCache = { year, raw -> cache[year] = raw },
            fetcher = { year ->
                fetchedYears += year
                bundledIndonesiaHolidays(year).take(3)
            },
        )
        assertEquals(listOf(2026, 2027), fetchedYears)
        assertTrue(loaded.all { it.source == HolidaySource.Network && it.fetchedAtMs == now })
        assertEquals(3, decodeHolidayCache(cache[2026], 2026)?.holidays?.size)
        assertEquals(3, decodeHolidayCache(cache[2027], 2027)?.holidays?.size)
    }

    @Test fun fetchFailureReturnsStaleCacheThenBundled() = runBlocking {
        val now = 1_800_000_000_000L
        val stale = encodeHolidayCache(
            2026,
            now - HOLIDAY_CACHE_TTL_MS - 1,
            bundledIndonesiaHolidays(2026).take(2),
        )
        val loaded = loadIndonesiaHolidaysWithCache(
            today = LocalDate.of(2026, 6, 1),
            automatic = true,
            nowMs = now,
            readCache = { year -> if (year == 2026) stale else "{corrupt" },
            writeCache = { _, _ -> error("must not write on failure") },
            fetcher = { error("offline") },
        )
        assertEquals(HolidaySource.Cache, loaded[0].source)
        assertEquals(2, loaded[0].holidays.size)
        assertEquals(HolidaySource.Bundled, loaded[1].source)
        assertEquals(18, loaded[1].holidays.size)
    }
}
