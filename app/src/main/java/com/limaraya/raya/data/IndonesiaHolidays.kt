package com.limaraya.raya.data

import android.content.Context
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Indonesian public holidays for Raya Day.
 *
 * Source: Nager.Date public API, no key and no account:
 * `https://date.nager.at/api/v3/PublicHolidays/{year}/ID`.
 * The request contains only the year and country code in the URL. No photo,
 * file, account, device identifier, or user data is sent. Responses are
 * cached on-device; bundled 2026–2027 data is the offline fallback.
 */
internal data class PublicHoliday(
    val date: LocalDate,
    val localName: String,
    val englishName: String,
) {
    fun title(indonesian: Boolean): String = if (indonesian) localName else englishName
}

internal enum class HolidaySource { Network, Cache, Bundled }

internal data class HolidayYear(
    val year: Int,
    val holidays: List<PublicHoliday>,
    val source: HolidaySource,
    val fetchedAtMs: Long,
)

internal const val HOLIDAY_CACHE_TTL_MS = 30L * 24 * 60 * 60 * 1000
private const val HOLIDAY_PREFS = "raya_public_holidays"
private const val MAX_HOLIDAY_BYTES = 128 * 1024
private const val MAX_HOLIDAYS_PER_YEAR = 40

internal fun holidayApiUrl(year: Int): String {
    require(year in 2000..2100)
    return "https://date.nager.at/api/v3/PublicHolidays/$year/ID"
}

/** Strict parser: a changed or hostile payload fails closed to cache/bundled. */
internal fun parseNagerHolidays(json: String, expectedYear: Int): List<PublicHoliday> {
    require(json.length in 2..MAX_HOLIDAY_BYTES)
    val rows = JSONArray(json)
    require(rows.length() in 1..MAX_HOLIDAYS_PER_YEAR)
    val holidays = ArrayList<PublicHoliday>(rows.length())
    for (index in 0 until rows.length()) {
        val row = rows.getJSONObject(index)
        require(row.optString("countryCode") == "ID")
        require(row.optBoolean("global", false))
        val types = row.optJSONArray("types")
        require(types != null && (0 until types.length()).any { types.optString(it) == "Public" })
        val date = LocalDate.parse(row.getString("date"))
        require(date.year == expectedYear)
        val localName = row.getString("localName").trim()
        val englishName = row.getString("name").trim()
        require(localName.length in 1..80 && englishName.length in 1..80)
        require(localName.none(Char::isISOControl) && englishName.none(Char::isISOControl))
        holidays += PublicHoliday(date, localName, englishName)
    }
    val sorted = holidays.distinctBy { it.date to it.localName }.sortedBy { it.date }
    require(sorted.isNotEmpty())
    return sorted
}

internal fun encodeHolidayCache(year: Int, fetchedAtMs: Long, holidays: List<PublicHoliday>): String {
    require(holidays.all { it.date.year == year })
    val rows = JSONArray()
    holidays.forEach { holiday ->
        rows.put(JSONObject()
            .put("date", holiday.date.toString())
            .put("localName", holiday.localName)
            .put("name", holiday.englishName)
            .put("countryCode", "ID")
            .put("global", true)
            .put("types", JSONArray().put("Public")))
    }
    return JSONObject()
        .put("year", year)
        .put("fetchedAtMs", fetchedAtMs)
        .put("holidays", rows)
        .toString()
}

internal fun decodeHolidayCache(raw: String?, expectedYear: Int): HolidayYear? = runCatching {
    if (raw.isNullOrBlank() || raw.length > MAX_HOLIDAY_BYTES) return null
    val root = JSONObject(raw)
    require(root.getInt("year") == expectedYear)
    val fetchedAtMs = root.getLong("fetchedAtMs")
    require(fetchedAtMs > 0)
    HolidayYear(
        year = expectedYear,
        holidays = parseNagerHolidays(root.getJSONArray("holidays").toString(), expectedYear),
        source = HolidaySource.Cache,
        fetchedAtMs = fetchedAtMs,
    )
}.getOrNull()

internal fun holidayCacheFresh(fetchedAtMs: Long, nowMs: Long): Boolean =
    fetchedAtMs > 0 && nowMs >= fetchedAtMs && nowMs - fetchedAtMs <= HOLIDAY_CACHE_TTL_MS

/** Bundled offline fallback, fetched from Nager.Date on 26 Dec 2026. */
internal fun bundledIndonesiaHolidays(year: Int): List<PublicHoliday> = when (year) {
    2026 -> listOf(
        holiday("2026-01-01", "Tahun Baru Masehi", "New Year's Day"),
        holiday("2026-01-16", "Isra Mikraj Nabi Muhammad SAW", "Isra and Mi'raj"),
        holiday("2026-02-17", "Tahun Baru Imlek", "Chinese New Year"),
        holiday("2026-03-19", "Hari Suci Nyepi", "Day of Silence"),
        holiday("2026-03-21", "Idulfitri", "Eid al-Fitr"),
        holiday("2026-03-22", "Idulfitri", "Eid al-Fitr"),
        holiday("2026-04-03", "Wafat Yesus Kristus", "Good Friday"),
        holiday("2026-04-05", "Kebangkitan Yesus Kristus (Paskah)", "Easter Sunday"),
        holiday("2026-05-01", "Hari Buruh Internasional", "Labour Day"),
        holiday("2026-05-14", "Kenaikan Yesus Kristus", "Ascension Day"),
        holiday("2026-05-27", "Iduladha", "Eid al-Adha"),
        holiday("2026-05-31", "Hari Raya Waisak", "Vesak Day"),
        holiday("2026-06-01", "Hari Lahir Pancasila", "Pancasila Day"),
        holiday("2026-06-16", "1 Muharam Tahun Baru Islam", "Islamic New Year"),
        holiday("2026-08-17", "Hari Ulang Tahun Kemerdekaan Republik Indonesia", "Independence Day"),
        holiday("2026-08-25", "Maulid Nabi Muhammad SAW", "Prophet Muhammad's Birthday"),
        holiday("2026-12-25", "Kelahiran Yesus Kristus", "Christmas Day"),
    )
    2027 -> listOf(
        holiday("2027-01-01", "Tahun Baru Masehi", "New Year's Day"),
        holiday("2027-01-05", "Isra Mikraj Nabi Muhammad SAW", "Isra and Mi'raj"),
        holiday("2027-02-06", "Tahun Baru Imlek", "Chinese New Year"),
        holiday("2027-03-08", "Hari Suci Nyepi", "Day of Silence"),
        holiday("2027-03-10", "Idulfitri", "Eid al-Fitr"),
        holiday("2027-03-11", "Idulfitri", "Eid al-Fitr"),
        holiday("2027-03-26", "Wafat Yesus Kristus", "Good Friday"),
        holiday("2027-03-28", "Kebangkitan Yesus Kristus (Paskah)", "Easter Sunday"),
        holiday("2027-05-01", "Hari Buruh Internasional", "Labour Day"),
        holiday("2027-05-06", "Kenaikan Yesus Kristus", "Ascension Day"),
        holiday("2027-05-17", "Iduladha", "Eid al-Adha"),
        holiday("2027-05-20", "Hari Raya Waisak", "Vesak Day"),
        holiday("2027-06-01", "Hari Lahir Pancasila", "Pancasila Day"),
        holiday("2027-06-06", "1 Muharam Tahun Baru Islam", "Islamic New Year"),
        holiday("2027-08-15", "Maulid Nabi Muhammad SAW", "Prophet Muhammad's Birthday"),
        holiday("2027-08-17", "Hari Ulang Tahun Kemerdekaan Republik Indonesia", "Independence Day"),
        holiday("2027-12-25", "Kelahiran Yesus Kristus", "Christmas Day"),
        holiday("2027-12-26", "Isra Mikraj Nabi Muhammad SAW", "Isra and Mi'raj"),
    )
    else -> emptyList()
}

private fun holiday(date: String, localName: String, englishName: String): PublicHoliday =
    PublicHoliday(LocalDate.parse(date), localName, englishName)

internal fun fallbackHolidayYear(year: Int, cached: HolidayYear?): HolidayYear =
    cached ?: HolidayYear(year, bundledIndonesiaHolidays(year), HolidaySource.Bundled, 0L)

/**
 * Load photo years + current + next year. Fresh cache wins. Stale or
 * missing years are fetched once, then cached. Any failure returns the
 * stale cache when present, otherwise bundled data for 2026–2027.
 */
internal suspend fun loadIndonesiaHolidays(
    context: Context,
    today: LocalDate,
    automatic: Boolean,
    photoYears: Set<Int> = emptySet(),
    nowMs: Long = System.currentTimeMillis(),
    fetcher: suspend (Int) -> List<PublicHoliday> = { year -> fetchIndonesiaHolidays(year) },
): List<HolidayYear> = withContext(Dispatchers.IO) {
    val prefs = context.applicationContext.getSharedPreferences(HOLIDAY_PREFS, Context.MODE_PRIVATE)
    loadIndonesiaHolidaysWithCache(
        today = today,
        years = (photoYears + today.year + (today.year + 1))
            .filter { it in 2000..(today.year + 1) }.distinct().sorted(),
        automatic = automatic,
        nowMs = nowMs,
        readCache = { year -> prefs.getString("year_$year", null) },
        writeCache = { year, raw -> prefs.edit().putString("year_$year", raw).apply() },
        fetcher = fetcher,
    )
}

internal suspend fun loadIndonesiaHolidaysWithCache(
    today: LocalDate,
    automatic: Boolean,
    years: List<Int> = listOf(today.year, today.year + 1),
    nowMs: Long,
    readCache: (Int) -> String?,
    writeCache: (Int, String) -> Unit,
    fetcher: suspend (Int) -> List<PublicHoliday>,
): List<HolidayYear> =
    years.map { year ->
        val cached = decodeHolidayCache(readCache(year), year)
        if (!automatic || (cached != null && holidayCacheFresh(cached.fetchedAtMs, nowMs))) {
            fallbackHolidayYear(year, cached)
        } else {
            try {
                val fetched = fetcher(year)
                require(fetched.isNotEmpty() && fetched.all { it.date.year == year })
                writeCache(year, encodeHolidayCache(year, nowMs, fetched))
                HolidayYear(year, fetched, HolidaySource.Network, nowMs)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                fallbackHolidayYear(year, cached)
            }
        }
    }

internal suspend fun fetchIndonesiaHolidays(year: Int): List<PublicHoliday> =
    withContext(Dispatchers.IO) {
        val url = URL(holidayApiUrl(year))
        require(url.protocol == "https" && url.host == "date.nager.at")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "Raya Gallery")
            require(connection.responseCode == HttpURLConnection.HTTP_OK)
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    require(output.size() + read <= MAX_HOLIDAY_BYTES)
                    output.write(buffer, 0, read)
                }
            }
            parseNagerHolidays(output.toString(Charsets.UTF_8.name()), year)
        } finally {
            connection.disconnect()
        }
    }
