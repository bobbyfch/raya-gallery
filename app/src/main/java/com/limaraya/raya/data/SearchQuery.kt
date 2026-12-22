package com.limaraya.raya.data

import java.util.Calendar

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
    val fromMs: Long? = null,
    val toMs: Long? = null,
    val minSize: Long? = null,
    val maxSize: Long? = null,
    val extensions: Set<String> = emptySet(),
    val only4k: Boolean = false,
)

private val sizeRegex =
    Regex("""(>=|<=|>|<|lebih besar|lebih kecil|di atas|di bawah)?\s*(\d+(?:[.,]\d+)?)\s*(gb|mb|kb)\b""")
private val yearRegex = Regex("""\b(19|20)\d{2}\b""")
private val whitespaceRegex = Regex("""\s+""")


/** Search menu choices edit only recognized, whitespace-delimited query tokens.
 * Switching an exclusive filter replaces the previous choice instead of adding
 * an impossible photos+videos conjunction. Tapping the same choice removes it. */
internal enum class SearchFilterChoice(vararg aliases: String) {
    Photos("photo", "photos", "picture", "pictures", "foto", "gambar"),
    Videos("video", "videos", "film"),
    Screenshots("screenshot", "screenshots", "ss", "tangkapan layar"),
    Recent("last 7 days", "7 hari terakhir", "this week", "minggu ini"),
    Large(">50mb", ">=50mb", "50mb"),
    FourK("res:4k"),
    Png("format:png");

    private val tokens = Regex(
        "(?<!\\S)(?:" + aliases.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } + ")(?!\\S)",
        RegexOption.IGNORE_CASE,
    )

    fun activeIn(query: String): Boolean = tokens.containsMatchIn(query)
    private fun removeFrom(query: String): String = tokens.replace(query, " ")

    fun toggle(query: String, term: String): String {
        if (activeIn(query)) return removeFrom(query).trim().replace(whitespaceRegex, " ")
        var edited = query
        when (this) {
            Photos, Videos, Screenshots -> {
                for (choice in listOf(Photos, Videos, Screenshots)) edited = choice.removeFrom(edited)
                if (this != Videos) edited = FourK.removeFrom(edited)
                edited = Regex("(?<!\\S)gif(?!\\S)", RegexOption.IGNORE_CASE).replace(edited, " ")
            }
            FourK -> {
                edited = Photos.removeFrom(Screenshots.removeFrom(edited))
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
        return (edited.trim() + " " + term).trim().replace(whitespaceRegex, " ")
    }
}

fun parseQuery(raw: String, nowMs: Long = System.currentTimeMillis()): ParsedQuery {
    var q = " ${raw.lowercase().trim()} "
    var result = ParsedQuery()
    val day = 24L * 60 * 60 * 1000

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
    val fourK = Regex("""(?i)\bres:4k\b""")
    if (fourK.containsMatchIn(q)) { result = result.copy(only4k = true); q = fourK.replace(q, " ") }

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
        result = if (op in listOf("<", "<=", "lebih kecil", "di bawah")) {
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
    return result.copy(terms = terms)
}

/** Skor fuzzy sederhana: substring > awalan kata > subsequence. -1 = tidak cocok. */
fun fuzzyScore(term: String, target: String): Int {
    val t = term.lowercase()
    val s = target.lowercase()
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
    return if (ti == t.length) score else -1
}

internal fun matchesSearchFilters(item: MediaItem, parsed: ParsedQuery): Boolean =
    (!parsed.onlyVideo || item.isVideo) &&
        (!parsed.onlyPhoto || !item.isVideo) &&
        (!parsed.onlyScreenshot || item.isScreenshot) &&
        (!parsed.onlyGif || item.isGif) &&
        (parsed.extensions.isEmpty() || item.formatExt.lowercase() in parsed.extensions) &&
        (!parsed.only4k || item.isVideo &&
            maxOf(item.width, item.height) >= 3840 && minOf(item.width, item.height) >= 2160) &&
        (parsed.fromMs == null || item.sortTimeMs >= parsed.fromMs) &&
        (parsed.toMs == null || item.sortTimeMs <= parsed.toMs) &&
        (parsed.minSize == null || item.sizeBytes >= parsed.minSize) &&
        (parsed.maxSize == null || item.sizeBytes <= parsed.maxSize)

fun searchMedia(
    items: List<MediaItem>, raw: String, fuzzy: Boolean = true, checkCancelled: () -> Unit = {},
): List<MediaItem> {
    if (raw.isBlank()) return emptyList()
    val parsed = parseQuery(raw)
    val filtered = items.filterIndexed { index, item ->
        if (index % 256 == 0) checkCancelled()
        matchesSearchFilters(item, parsed)
    }
    if (parsed.terms.isEmpty()) {
        return filtered.sortedByDescending { it.sortTimeMs }
    }
    val termsLower = parsed.terms.map { it.lowercase() }
    return filtered.mapIndexedNotNull { index, item ->
        if (index % 256 == 0) checkCancelled()
        // Lowercase nama/album sekali per item, bukan per term.
        val nameLower = item.name.lowercase()
        val bucketLower = item.bucketName.lowercase()
        var total = 0
        for (term in termsLower) {
            val score = if (fuzzy) {
                maxOf(
                    fuzzyScore(term, nameLower),
                    fuzzyScore(term, bucketLower),
                )
            } else {
                when {
                    nameLower.contains(term) -> 80
                    bucketLower.contains(term) -> 60
                    else -> -1
                }
            }
            if (score < 0) return@mapIndexedNotNull null
            total += score
        }
        item to total
    }.sortedWith(
        compareByDescending<Pair<MediaItem, Int>> { it.second }
            .thenByDescending { it.first.sortTimeMs },
    ).map { it.first }
}
