package com.limaraya.raya.data

import java.util.Calendar
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Parser query alami lokal (tanpa AI): "video minggu lalu",
 * "screenshot kemarin", ">50mb", "foto 2024", sisanya fuzzy nama/album.
 */
data class ParsedQuery(
    val terms: List<String> = emptyList(),
    val onlyVideo: Boolean = false,
    val onlyPhoto: Boolean = false,
    val onlyScreenshot: Boolean = false,
    val onlyGif: Boolean = false,
    val onlyRaw: Boolean = false,
    val onlyScreenRecording: Boolean = false,
    val fromMs: Long? = null,
    val toMs: Long? = null,
    val minSize: Long? = null,
    val maxSize: Long? = null,
    val extensions: Set<String> = emptySet(),
    val only4k: Boolean = false,
    val source: SearchMediaSource? = null,
    val requiredTags: Set<String> = emptySet(),
    val requiredPeople: Set<String> = emptySet(),
    val requiredPlace: String? = null,
    val estimatedCapture: CaptureDateEstimate? = null,
    val ratings: List<Pair<String, Int>> = emptyList(),
    val addedRangeSec: LongRange? = null,
    val changedRangeSec: LongRange? = null,
    val exactMatch: Boolean = false,
    val colors: Set<PhotoColor> = emptySet(),
    val camera: String? = null,
    val hasLocation: Boolean? = null,
    val orientation: String? = null,
    val ratio: String? = null,
    val night: Boolean? = null,
    val hdr: Boolean? = null,
    val longVideo: Boolean = false,
    val blurry: Boolean = false,
    val valid: Boolean = true,
)

private val sizeRegex =
    Regex("""(>=|<=|>|<|lebih besar|lebih kecil|di atas|di bawah|over|under)?\s*(\d+(?:[.,]\d+)?)\s*(gb|mb|kb)\b""")
private val yearRegex = Regex("""\b(19|20)\d{2}\b""")
private val whitespaceRegex = Regex("""\s+""")


/** Search menu choices edit only recognized, whitespace-delimited query tokens.
 * Switching an exclusive filter replaces the previous choice instead of adding
 * an impossible photos+videos conjunction. Tapping the same choice removes it. */
internal enum class SearchFilterChoice(vararg aliases: String) {
    Photos("photo", "photos", "picture", "pictures", "foto", "gambar"),
    Videos("video", "videos", "film"),
    Screenshots("screenshot", "screenshots", "ss", "tangkapan layar"),
    ScreenRecordings("screen recording", "screen recordings", "screenrecording", "rekaman layar"),
    Raw("raw"),
    Recent("last 7 days", "7 hari terakhir", "this week", "minggu ini"),
    Large(">50mb", ">=50mb", "50mb", "over 50 MB", "di atas 50 MB"),
    FourK("res:4k", "4k"),
    Png("format:png");

    private val tokens = Regex(
        "(?<!\\S)(?:" + aliases.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } + ")(?!\\S)",
        RegexOption.IGNORE_CASE,
    )

    fun activeIn(query: String): Boolean = tokens.containsMatchIn(facetRegex.replace(query, " "))
    internal fun removeFrom(query: String): String = tokens.replace(query, " ")

    fun toggle(query: String, term: String): String {
        val preserved = facetRegex.findAll(query).filterNot {
            this == Recent && it.groupValues[1].lowercase() in setOf("date", "after", "before")
        }.map { it.value }.toList()
        var edited = facetRegex.replace(query, " ")
        fun finish(free: String): String = (listOf(free.trim().replace(whitespaceRegex, " ")) + preserved)
            .filter { it.isNotEmpty() }.joinToString(" ")
        if (tokens.containsMatchIn(edited)) return finish(removeFrom(edited))
        when (this) {
            Photos, Videos, Screenshots, ScreenRecordings, Raw -> {
                for (choice in listOf(Photos, Videos, Screenshots, ScreenRecordings, Raw)) edited = choice.removeFrom(edited)
                if (this != Videos && this != ScreenRecordings) edited = FourK.removeFrom(edited)
                edited = Regex("(?<!\\S)gif(?!\\S)", RegexOption.IGNORE_CASE).replace(edited, " ")
            }
            FourK -> {
                edited = Raw.removeFrom(Photos.removeFrom(Screenshots.removeFrom(edited)))
                edited = Regex("(?<!\\S)gif(?!\\S)", RegexOption.IGNORE_CASE).replace(edited, " ")
            }
            Recent -> {
                val dateWords = listOf("last 7 days", "7 hari terakhir", "last week", "this week",
                    "yesterday", "today", "hari ini", "kemarin", "minggu ini", "minggu lalu",
                    "bulan ini", "bulan lalu", "tahun ini", "tahun lalu")
                val dates = Regex("(?<!\\S)(?:" + dateWords.joinToString("|") { Regex.escape(it) } +
                    "|(?:19|20)\\d{2})(?!\\S)", RegexOption.IGNORE_CASE)
                edited = dates.replace(edited, " ")
            }
            Large -> edited = Regex(sizeRegex.pattern, RegexOption.IGNORE_CASE).replace(edited, " ")
            Png -> Unit
        }
        return finish(edited.trim() + " " + term)
    }
}


/** These are folder-derived origins, not claims about the camera EXIF model or author. */
enum class SearchMediaSource {
    Camera, Screenshot, Download, Received, Other;
    val token: String get() = name.lowercase()
}

internal fun searchMediaSource(item: MediaItem): SearchMediaSource {
    return when (galleryInboxKind(item.isScreenshot, item.relativePath, item.bucketName)) {
        GalleryInboxKind.Screenshot -> SearchMediaSource.Screenshot
        GalleryInboxKind.Download -> SearchMediaSource.Download
        GalleryInboxKind.Received -> SearchMediaSource.Received
        null -> {
            val pieces = item.relativePath.trim('/').split('/')
            if (pieces.firstOrNull().equals("DCIM", true) &&
                (pieces.getOrNull(1).equals("Camera", true) || item.bucketName.equals("Camera", true)))
                SearchMediaSource.Camera
            else SearchMediaSource.Other
        }
    }
}

/** Folder/name evidence only; never infer that a video is a screen recording
 * from resolution or content. Handles common Android stock, Xiaomi and
 * Samsung conventions without a decoder or filesystem access. */
internal fun isLikelyScreenRecording(isVideo: Boolean, relativePath: String, bucket: String, name: String): Boolean {
    if (!isVideo) return false
    fun isFolder(value: String): Boolean = value.trim().lowercase(java.util.Locale.ROOT)
        .filterNot { it == ' ' || it == '-' || it == '_' } in screenRecordingFolders
    if (isFolder(bucket) || relativePath.split('/').any(::isFolder)) return true
    return screenRecordingFilename.containsMatchIn(name.substringBeforeLast('.'))
}

private val screenRecordingFolders = setOf("screenrecord", "screenrecords", "screenrecording", "screenrecordings", "screenrecorder")
private val screenRecordingFilename = Regex(
    """^screen[ _-]?(?:recordings?|records?|recorder)(?:[ _-]|[0-9]|$)""",
    RegexOption.IGNORE_CASE,
)

/** Only these facets need the potentially large persisted smart snapshot. */
internal val ParsedQuery.requiresSmartInsights: Boolean
    get() = colors.isNotEmpty() || camera != null || hasLocation != null || hdr != null || blurry

private val facetRegex = Regex("""(?<!\S)(tag|person|place|estimate|rating|source|date|after|before|added|changed|match|color|camera|location|orientation|ratio|time|hdr|duration|quality):("[^"]*"|[^\s]+)""",
    RegexOption.IGNORE_CASE)

private val naturalDateFilters = Regex(
    "(?<!\\S)(?:" + listOf("last 7 days", "7 hari terakhir", "last week", "this week",
        "yesterday", "today", "hari ini", "kemarin", "minggu ini", "minggu lalu",
        "bulan ini", "bulan lalu", "tahun ini", "tahun lalu").joinToString("|") { Regex.escape(it) } +
        "|(?:19|20)\\d{2})(?!\\S)",
    RegexOption.IGNORE_CASE,
)

/** Replace the capture date group without modifying phrases inside tags. */
internal fun toggleSearchMonth(query: String, month: String): String {
    if (runCatching { YearMonth.parse(month) }.isFailure) return query
    val dateKeys = setOf("date", "after", "before")
    val fields = facetRegex.findAll(query).toList()
    val already = fields.any { it.groupValues[1].equals("date", true) &&
        it.groupValues[2].trim('"') == month }
    val preserved = fields.filterNot { it.groupValues[1].lowercase() in dateKeys }.map { it.value }
    val freeText = naturalDateFilters.replace(facetRegex.replace(query, " "), " ")
        .trim().replace(whitespaceRegex, " ")
    return (listOf(freeText) + preserved + (if (already) emptyList() else listOf("date:$month")))
        .filter(String::isNotBlank).joinToString(" ")
}

/**
 * Clear recognized media/facet filters while keeping the user's free text
 * (including its original casing). Quoted facet values are discarded whole,
 * so their words cannot leak into the remaining name search.
 */
internal fun clearSearchFilters(query: String): String {
    var text = facetRegex.replace(query, " ")
    text = Regex("""(?i)\bformat:[a-z0-9]{2,8}\b""").replace(text, " ")
    text = Regex(sizeRegex.pattern, RegexOption.IGNORE_CASE).replace(text, " ")
    for (choice in SearchFilterChoice.entries) text = choice.removeFrom(text)
    text = naturalDateFilters.replace(text, " ")
    text = Regex(
        """(?<!\S)(?:recently added|baru disimpan|recently changed|baru diubah|downloads|unduhan)(?!\S)""",
        RegexOption.IGNORE_CASE,
    ).replace(text, " ")
    return Regex("(?<!\\S)gif(?!\\S)", RegexOption.IGNORE_CASE)
        .replace(text, " ").trim().replace(whitespaceRegex, " ")
}

internal fun hasSearchFilters(query: String): Boolean =
    clearSearchFilters(query) != query.trim().replace(whitespaceRegex, " ")

/** Quote values with spaces; selecting the same exact token removes it. */
internal fun toggleSearchFacet(query: String, key: String, value: String): String {
    if (value.isBlank() || value.any { it == '"' || it.isISOControl() }) return query
    if (key !in setOf("tag", "person", "place", "estimate", "format", "source", "date", "color", "camera", "location", "orientation", "ratio", "time", "hdr", "duration", "quality")) return query
    val marker = Regex("""(?<!\S)(tag|person|place|estimate|rating|source|date|after|before|added|changed|match|format|res|color|camera|location|orientation|ratio|time|hdr|duration|quality):("[^"]*"|[^\s]+)""", RegexOption.IGNORE_CASE)
    var already = false
    val result = marker.replace(query) { match ->
        val field = match.groupValues[1].lowercase()
        if (field != key && !(key == "date" && field in setOf("after", "before"))) return@replace match.value
        val same = field == key && match.groupValues[2].trim('"').equals(value, true)
        if (same) already = true
        if (same || key !in listOf("tag", "person", "format")) " " else match.value
    }
    val token = key + ":" + if (value.any(Char::isWhitespace)) "\"$value\"" else value
    return (if (already) result else "$result $token").trim()
}

private fun calendarRange(token: String): Pair<Long, Long>? = runCatching {
    val start = when {
        Regex("""\d{4}""").matches(token) -> LocalDate.of(token.toInt(), 1, 1)
        Regex("""\d{4}-\d{2}""").matches(token) -> YearMonth.parse(token).atDay(1)
        else -> LocalDate.parse(token)
    }
    val end = when (token.length) {
        4 -> start.plusYears(1)
        7 -> start.plusMonths(1)
        else -> start.plusDays(1)
    }
    val zone = ZoneId.systemDefault()
    start.atStartOfDay(zone).toInstant().toEpochMilli() to end.atStartOfDay(zone).toInstant().toEpochMilli() - 1L
}.getOrNull()

private fun ratingMatches(rating: Int, check: Pair<String, Int>): Boolean = when (check.first) {
    ">" -> rating > check.second
    "<" -> rating < check.second
    "<=" -> rating <= check.second
    "=" -> rating == check.second
    else -> rating >= check.second
}

fun parseQuery(raw: String, nowMs: Long = System.currentTimeMillis()): ParsedQuery {
    var q = " ${raw.lowercase().trim()} "
    var result = ParsedQuery()
    val day = 24L * 60 * 60 * 1000

    var explicitFrom: Long? = null
    var explicitTo: Long? = null
    for (match in facetRegex.findAll(q)) {
        val key = match.groupValues[1].lowercase()
        val rawValue = match.groupValues[2]
        val value = rawValue.trim('"')
        if (value.isBlank() || value.contains('"') || rawValue.startsWith('"') != rawValue.endsWith('"')) {
            result = result.copy(valid = false)
            continue
        }
        when (key) {
            "tag" -> result = result.copy(requiredTags = result.requiredTags + value)
            "person" -> if (value.length <= 64 && value.none(Char::isISOControl)) {
                result = result.copy(requiredPeople = result.requiredPeople + value)
            } else result = result.copy(valid = false)
            "place" -> if (value.length <= 120 && value.none(Char::isISOControl) &&
                (result.requiredPlace == null || result.requiredPlace == value)
            ) result = result.copy(requiredPlace = value)
            else result = result.copy(valid = false)
            "estimate" -> {
                val estimate = parseCaptureDateEstimate(value)
                val existing = result.estimatedCapture
                if (estimate == null || existing != null && (existing.year != estimate.year ||
                    existing.month != null && estimate.month != null && existing.month != estimate.month)
                ) result = result.copy(valid = false)
                else result = result.copy(estimatedCapture = if (existing?.month != null) existing else estimate)
            }
            "rating" -> {
                val op = listOf(">=", "<=", ">", "<", "=").firstOrNull { value.startsWith(it) }.orEmpty()
                val score = value.removePrefix(op).toIntOrNull()
                if (score == null || score !in 0..5) result = result.copy(valid = false)
                else result = result.copy(ratings = result.ratings + ((op.ifBlank { ">=" }) to score))
            }
            "source" -> {
                val source = SearchMediaSource.entries.firstOrNull { it.token == value }
                if (source == null || (result.source != null && result.source != source)) result = result.copy(valid = false)
                else result = result.copy(source = source)
            }
            "added", "changed" -> {
                val days = value.takeIf { it.endsWith("d") }?.dropLast(1)?.toIntOrNull()
                if (days == null || days !in 1..366) result = result.copy(valid = false)
                else {
                    val range = (nowMs - days * day) / 1000L..nowMs / 1000L
                    result = if (key == "added") result.copy(addedRangeSec = range)
                    else result.copy(changedRangeSec = range)
                }
            }
            "match" -> if (value == "exact") result = result.copy(exactMatch = true) else result = result.copy(valid = false)
            "color" -> {
                val color = PhotoColor.fromToken(value)
                if (color == null) result = result.copy(valid = false)
                else result = result.copy(colors = result.colors + color)
            }
            "camera" -> if (value.length <= 80 && value.none(Char::isISOControl)) {
                result = result.copy(camera = value)
            } else result = result.copy(valid = false)
            "location" -> when (value) {
                "yes", "ada" -> result = result.copy(hasLocation = true)
                "no", "tidak" -> result = result.copy(hasLocation = false)
                else -> result = result.copy(valid = false)
            }
            "orientation" -> if (value in setOf("portrait", "landscape", "square", "potret", "mendatar", "kotak")) {
                result = result.copy(orientation = when (value) {
                    "potret" -> "portrait"; "mendatar" -> "landscape"; "kotak" -> "square"; else -> value
                })
            } else result = result.copy(valid = false)
            "ratio" -> if (value in setOf("wide", "portrait", "square", "pano", "tall")) {
                result = result.copy(ratio = value)
            } else result = result.copy(valid = false)
            "time" -> when (value) {
                "night", "malam" -> result = result.copy(night = true)
                "day", "siang" -> result = result.copy(night = false)
                else -> result = result.copy(valid = false)
            }
            "hdr" -> when (value) {
                "yes", "ada" -> result = result.copy(hdr = true)
                "no", "tidak" -> result = result.copy(hdr = false)
                else -> result = result.copy(valid = false)
            }
            "duration" -> if (value == "long" || value == "panjang") {
                result = result.copy(longVideo = true)
            } else result = result.copy(valid = false)
            "quality" -> if (value == "blurry" || value == "buram") {
                result = result.copy(blurry = true)
            } else result = result.copy(valid = false)
            else -> {
                val range = calendarRange(value)
                if (range == null) result = result.copy(valid = false)
                else {
                    if (key != "before") explicitFrom = maxOf(explicitFrom ?: Long.MIN_VALUE, range.first)
                    if (key != "after") explicitTo = minOf(explicitTo ?: Long.MAX_VALUE, range.second)
                }
            }
        }
    }
    q = facetRegex.replace(q, " ")

    fun startOfDay(offsetDays: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return cal.timeInMillis
    }

    // Explicit tokens do not match random filenames or silently change a free-text query.
    val format = Regex("""(?i)\bformat:([a-z0-9]{2,8})\b""")
    val extensions = format.findAll(q).map { it.groupValues[1] }.toSet()
    if (extensions.isNotEmpty()) { result = result.copy(extensions = extensions); q = format.replace(q, " ") }
    val fourK = Regex("""(?i)\b(?:res:)?4k\b""")
    if (fourK.containsMatchIn(q)) { result = result.copy(only4k = true); q = fourK.replace(q, " ") }

    // Frasa alami yang ditulis chip pencarian cepat: pengguna melihat
    // kata-kata biasa di kolom pencarian, bukan token sintaks internal.
    // Token eksplisit (added:7d, source:download) tetap dipahami untuk
    // aturan tersimpan lama.
    for ((phrases, added) in listOf(
        listOf("recently added", "baru disimpan") to true,
        listOf("recently changed", "baru diubah") to false,
    )) {
        val phrase = phrases.firstOrNull { " $it " in q } ?: continue
        val range = (nowMs - 7 * day) / 1000L..nowMs / 1000L
        result = if (added) result.copy(addedRangeSec = range)
            else result.copy(changedRangeSec = range)
        q = q.replace(" $phrase ", " ")
    }
    if (result.source == null) {
        val download = Regex("""(?<!\S)(?:downloads|unduhan)(?!\S)""")
        if (download.containsMatchIn(q)) {
            result = result.copy(source = SearchMediaSource.Download)
            q = download.replace(q, " ")
        }
    }

    // Ukuran: >50mb, <10 mb, lebih besar 50mb, di atas 1gb, 50mb (dianggap >)
    sizeRegex.find(q)?.let { m ->
        val op = m.groupValues[1]
        val value = m.groupValues[2].replace(',', '.').toDoubleOrNull() ?: 0.0
        val mult = when (m.groupValues[3]) {
            "gb" -> 1_000_000_000L
            "mb" -> 1_000_000L
            else -> 1_000L
        }
        val bytes = (value * mult).toLong()
        result = if (op in listOf("<", "<=", "lebih kecil", "di bawah", "under")) {
            result.copy(maxSize = bytes)
        } else {
            result.copy(minSize = bytes)
        }
        q = q.replace(m.value, " ")
    }

    // Frasa tanggal (yang lebih spesifik dulu).
    val datePhrases: List<Pair<String, Pair<Long, Long>>> = listOf(
        "last 7 days" to (nowMs - 7 * day to nowMs),
        "7 hari terakhir" to (nowMs - 7 * day to nowMs),
        "last week" to (nowMs - 14 * day to nowMs - 7 * day - 1),
        "this week" to (nowMs - 7 * day to nowMs),
        "yesterday" to (startOfDay(-1) to startOfDay(0) - 1),
        "today" to (startOfDay(0) to nowMs),
        "hari ini" to (startOfDay(0) to nowMs),
        "kemarin" to (startOfDay(-1) to startOfDay(0) - 1),
        "minggu ini" to (nowMs - 7 * day to nowMs),
        "minggu lalu" to (nowMs - 14 * day to nowMs - 7 * day - 1),
        "bulan ini" to (Calendar.getInstance().apply {
            timeInMillis = nowMs; set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis to nowMs),
        "bulan lalu" to (Calendar.getInstance().apply {
            timeInMillis = nowMs; set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -1)
        }.timeInMillis to Calendar.getInstance().apply {
            timeInMillis = nowMs; set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis - 1),
        "tahun ini" to (Calendar.getInstance().apply {
            timeInMillis = nowMs; set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis to nowMs),
        "tahun lalu" to (Calendar.getInstance().apply {
            timeInMillis = nowMs; set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.YEAR, -1)
        }.timeInMillis to Calendar.getInstance().apply {
            timeInMillis = nowMs; set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis - 1),
    )
    for ((phrase, range) in datePhrases) {
        if (phrase in q) {
            result = result.copy(fromMs = range.first, toMs = range.second)
            q = q.replace(phrase, " ")
            break
        }
    }
    // Tahun eksplisit, mis. 2024.
    if (result.fromMs == null) {
        yearRegex.find(q)?.let { m ->
            val year = m.value.toInt()
            val cal = Calendar.getInstance().apply {
                clear(); set(Calendar.YEAR, year)
            }
            val from = cal.timeInMillis
            cal.add(Calendar.YEAR, 1)
            result = result.copy(fromMs = from, toMs = cal.timeInMillis - 1)
            q = q.replace(m.value, " ")
        }
    }

    q = q.replace(Regex("""\b(?:photos?|pictures?)\b"""), "foto")
        .replace(Regex("""\bvideos\b"""), "video")
        .replace(Regex("""\b(?:screenshots|tangkapan layar)\b"""), "screenshot")
    // Jenis media.
    if (SearchFilterChoice.ScreenRecordings.activeIn(q)) {
        result = result.copy(onlyScreenRecording = true)
        q = SearchFilterChoice.ScreenRecordings.removeFrom(q)
    }
    if (SearchFilterChoice.Raw.activeIn(q)) {
        result = result.copy(onlyRaw = true)
        q = SearchFilterChoice.Raw.removeFrom(q)
    }
    if (" screenshot " in q || " ss " in q) {
        result = result.copy(onlyScreenshot = true)
        q = q.replace(" screenshot ", " ").replace(" ss ", " ")
    }
    if (" video " in q || " film " in q) {
        result = result.copy(onlyVideo = true)
        q = q.replace(" video ", " ").replace(" film ", " ")
    }
    if (" foto " in q || " gambar " in q) {
        result = result.copy(onlyPhoto = true)
        q = q.replace(" foto ", " ").replace(" gambar ", " ")
    }
    if (" gif " in q) {
        result = result.copy(onlyGif = true)
        q = q.replace(" gif ", " ")
    }

    val stopwords = setOf("yang", "di", "dari", "ke", "dan", "atau", "pada", "ada")
    val terms = q.split(whitespaceRegex)
        .map { it.trim().trim(',', '.', '!', '?', ':', ';', '(', ')', '[', ']', '"', '\'') }
        .filter { it.isNotEmpty() && it !in stopwords }
    val from = listOfNotNull(result.fromMs, explicitFrom).maxOrNull()
    val to = listOfNotNull(result.toMs, explicitTo).minOrNull()
    return result.copy(terms = terms, fromMs = from, toMs = to,
        valid = result.valid && (from == null || to == null || from <= to))
}

/** Skor fuzzy sederhana: substring > awalan kata > subsequence. -1 = tidak cocok. */
fun fuzzyScore(term: String, target: String): Int {
    return fuzzyScoreLowercase(term.lowercase(), target.lowercase())
}

/** The search loop normalizes each term/field once, then reuses it. */
private fun fuzzyScoreLowercase(t: String, s: String): Int {
    if (t.isEmpty()) return 0
    val idx = s.indexOf(t)
    if (idx == 0) return 100
    if (idx > 0) return 80 - minOf(idx, 30)
    // Term 1-2 huruf sebagai subsequence cocok dengan hampir semua
    // nama berkas; wajib substring untuk term sependek itu.
    if (t.length <= 2) return -1
    var ti = 0
    var score = 40
    var lastMatch = -2
    for (i in s.indices) {
        if (ti < t.length && s[i] == t[ti]) {
            if (i == lastMatch + 1) score += 2
            lastMatch = i
            ti++
        }
    }
    if (ti == t.length) return score
    // A wrong/extra/missing letter or adjacent transposition should not make
    // a longer filename search fail. Only compare whole letter-words; skip
    // numbers, extensions and short terms to avoid broad false positives.
    return if (t.length in 4..48 && t.all(Char::isLetter) && hasSingleWordTypo(t, s)) 34 else -1
}

/** Linear, bounded one-edit check; no word list or Levenshtein matrix. */
private fun hasSingleWordTypo(term: String, field: String): Boolean {
    var start = 0
    while (start < field.length) {
        if (!field[start].isLetter()) { start++; continue }
        var end = start + 1
        while (end < field.length && field[end].isLetter()) end++
        if (kotlin.math.abs(end - start - term.length) <= 1 && oneWordEdit(term, field, start, end)) return true
        start = end
    }
    return false
}

private fun oneWordEdit(term: String, field: String, start: Int, end: Int): Boolean {
    val wordLength = end - start
    val delta = wordLength - term.length
    var i = 0
    var j = start
    while (i < term.length && j < end && term[i] == field[j]) { i++; j++ }
    if (i == term.length || j == end) return term.length - i + end - j <= 1
    // First mismatch: substitution, deletion/insertion, or adjacent swap.
    if (delta == 0 && i + 1 < term.length && j + 1 < end &&
        term[i] == field[j + 1] && term[i + 1] == field[j]) {
        i += 2; j += 2
    } else when (delta) {
        0 -> { i++; j++ }
        1 -> j++
        -1 -> i++
        else -> return false
    }
    while (i < term.length && j < end) {
        if (term[i++] != field[j++]) return false
    }
    return i == term.length && j == end
}

/** Manual context facets do not use MediaStore dates, GPS, or recognition. */
internal fun matchesAnnotationFilters(parsed: ParsedQuery, meta: ItemMeta?): Boolean {
    val required = parsed.estimatedCapture
    return parsed.requiredPeople.all { name -> meta?.people?.any { it.equals(name, true) } == true } &&
        (parsed.requiredPlace == null || meta?.placeLabel.equals(parsed.requiredPlace, true)) &&
        (required == null || meta?.captureEstimate?.let { saved ->
            saved.year == required.year && (required.month == null || saved.month == required.month)
        } == true)
}

internal fun annotationSearchFields(meta: ItemMeta): List<String> = buildList {
    if (meta.caption.isNotBlank()) add(meta.caption.lowercase())
    meta.tags.forEach { add(it.lowercase()) }
    meta.people.forEach { add(it.lowercase()) }
    if (meta.placeLabel.isNotBlank()) add(meta.placeLabel.lowercase())
}

internal fun matchesSearchFilters(
    item: MediaItem, parsed: ParsedQuery, meta: ItemMeta? = null,
    insight: SmartInsight? = null,
): Boolean =
    matchesSearchFiltersPrepared(item, parsed, meta?.forMedia(item), insight)

private fun matchesSearchFiltersPrepared(
    item: MediaItem, parsed: ParsedQuery, meta: ItemMeta?, insight: SmartInsight?,
): Boolean =
    parsed.valid && matchesAnnotationFilters(parsed, meta) &&
        (parsed.source == null || searchMediaSource(item) == parsed.source) &&
        parsed.requiredTags.all { required -> meta?.tags?.any { it.equals(required, true) } == true } &&
        parsed.ratings.all { check -> ratingMatches(meta?.rating ?: 0, check) } &&
        (!parsed.onlyVideo || item.isVideo) &&
        (!parsed.onlyPhoto || !item.isVideo) &&
        (!parsed.onlyScreenshot || !item.isVideo && item.isScreenshot) &&
        (!parsed.onlyGif || item.isGif) &&
        (!parsed.onlyRaw || item.rawFormat != null) &&
        (!parsed.onlyScreenRecording || isLikelyScreenRecording(item.isVideo, item.relativePath, item.bucketName, item.name)) &&
        (parsed.extensions.isEmpty() || item.formatExt.lowercase() in parsed.extensions) &&
        (!parsed.only4k || videoQuality(item.isVideo, item.width, item.height)?.is4kOrGreater == true) &&
        (parsed.fromMs == null || item.sortTimeMs >= parsed.fromMs) &&
        (parsed.toMs == null || item.sortTimeMs <= parsed.toMs) &&
        (parsed.addedRangeSec == null || item.dateAddedSec > 0L && item.dateAddedSec in parsed.addedRangeSec) &&
        (parsed.changedRangeSec == null || item.dateModifiedSec > 0L && item.dateModifiedSec in parsed.changedRangeSec) &&
        (parsed.minSize == null || item.sizeBytes >= parsed.minSize) &&
        (parsed.maxSize == null || item.sizeBytes <= parsed.maxSize) &&
        matchesSmartFilters(item, parsed, insight)

internal fun matchesSmartFilters(item: MediaItem, parsed: ParsedQuery, insight: SmartInsight?): Boolean {
    if (parsed.colors.isNotEmpty() && (insight == null || parsed.colors.any {
        insight.colorMask and (1 shl it.ordinal) == 0
    })) return false
    parsed.camera?.let { wanted ->
        val camera = insight?.camera
        val ok = when (wanted) {
            "any", "ada" -> camera != null
            "none", "tidak" -> insight != null && camera == null
            else -> camera?.contains(wanted, ignoreCase = true) == true
        }
        if (!ok) return false
    }
    if (parsed.hasLocation != null && insight?.hasLocation != parsed.hasLocation) return false
    parsed.orientation?.let { wanted ->
        val actual = when {
            item.width <= 0 || item.height <= 0 -> null
            item.width == item.height -> "square"
            item.height > item.width -> "portrait"
            else -> "landscape"
        }
        if (actual != wanted) return false
    }
    if (parsed.ratio != null && aspectKind(item.width, item.height) != parsed.ratio) return false
    parsed.night?.let { wanted ->
        if (item.sortTimeMs <= 0) return false
        val hour = java.util.Calendar.getInstance().apply { timeInMillis = item.sortTimeMs }
            .get(java.util.Calendar.HOUR_OF_DAY)
        if (isNightHour(hour) != wanted) return false
    }
    if (parsed.hdr != null && insight?.hdr != parsed.hdr) return false
    if (parsed.longVideo && !(item.isVideo && item.durationMs >= 5 * 60_000L)) return false
    if (parsed.blurry && (item.isVideo || item.isScreenshot || insight?.possiblyBlurry != true)) return false
    return true
}

fun searchMedia(
    items: List<MediaItem>, raw: String, fuzzy: Boolean = true, checkCancelled: () -> Unit = {},
    meta: Map<String, ItemMeta> = emptyMap(),
    insights: Map<String, SmartInsight> = emptyMap(),
    include: (MediaItem) -> Boolean = { true },
): List<MediaItem> {
    if (raw.isBlank()) return emptyList()
    val parsed = parseQuery(raw)
    if (!parsed.valid) return emptyList()
    val needMeta = parsed.terms.isNotEmpty() || parsed.requiredTags.isNotEmpty() || parsed.requiredPeople.isNotEmpty() ||
        parsed.ratings.isNotEmpty() || parsed.requiredPlace != null || parsed.estimatedCapture != null
    val needInsight = parsed.requiresSmartInsights
    if (parsed.terms.isEmpty()) {
        val filtered = ArrayList<MediaItem>()
        var descending = true
        var previous = Long.MAX_VALUE
        for ((index, item) in items.withIndex()) {
            if (index % 256 == 0) checkCancelled()
            if (!include(item)) continue
            val metadata = if (needMeta) meta[item.key]?.forMedia(item) else null
            val insight = if (needInsight) insights[item.key] else null
            if (!matchesSearchFiltersPrepared(item, parsed, metadata, insight)) continue
            if (item.sortTimeMs > previous) descending = false
            previous = item.sortTimeMs
            filtered.add(item)
        }
        // MediaRepository delivers newest first; avoid re-sorting a monotonic result.
        if (!descending) filtered.sortByDescending { it.sortTimeMs }
        return filtered
    }
    val termsLower = parsed.terms
    val useFuzzy = fuzzy && !parsed.exactMatch
    val scored = ArrayList<Pair<MediaItem, Int>>()
    itemLoop@ for ((index, item) in items.withIndex()) {
        if (index % 256 == 0) checkCancelled()
        if (!include(item)) continue
        val metadata = if (needMeta) meta[item.key]?.forMedia(item) else null
        val insight = if (needInsight) insights[item.key] else null
        if (!matchesSearchFiltersPrepared(item, parsed, metadata, insight)) continue
        val nameLower = item.name.lowercase()
        val bucketLower = item.bucketName.lowercase()
        // Don't allocate normalized tag/caption lists unless a query actually needs them.
        var metadataFields: List<String>? = null
        var total = 0
        for (term in termsLower) {
            // A very long subsequence can score above a prefix (40 + 2*len).
            val maximumScore = maxOf(100, 40 + 2 * term.length)
            var score = if (useFuzzy) {
                val nameScore = fuzzyScoreLowercase(term, nameLower)
                if (nameScore == maximumScore) nameScore else maxOf(nameScore, fuzzyScoreLowercase(term, bucketLower))
            } else when {
                nameLower.contains(term) -> 80
                bucketLower.contains(term) -> 60
                else -> -1
            }
            if (metadata != null && if (useFuzzy) score < maximumScore else score < 0) {
                val fields = metadataFields ?: annotationSearchFields(metadata).also { metadataFields = it }
                if (useFuzzy) {
                    for (field in fields) {
                        score = maxOf(score, fuzzyScoreLowercase(term, field))
                        if (score == maximumScore) break
                    }
                } else if (fields.any { it.contains(term) }) score = 50
            }
            if (score < 0) continue@itemLoop
            total += score
        }
        scored.add(item to total)
    }
    checkCancelled()
    scored.sortWith(compareByDescending<Pair<MediaItem, Int>> { it.second }
        .thenByDescending { it.first.sortTimeMs })
    checkCancelled()
    return scored.map { it.first }
}
