package com.limaraya.raya.data

import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

internal data class MemoryInput(
    val key: String,
    val capturedAtMs: Long,
    val addedAtSec: Long,
    val placeLabel: String = "",
    val tags: Set<String> = emptySet(),
    val isVideo: Boolean = false,
)

internal enum class MemoryKind { YearAgo, MonthAgo, ThreeMonthsAgo, ThisMonth, LastMonth, DateStory, Place }
internal enum class MemoryMatch { Exact, Nearby, Month, Recap, NamedPlace }
internal enum class MemoryDateBasis { Captured, Added }

internal data class MemoryEntry(
    val key: String,
    val localDate: LocalDate,
    val timestamp: Long,
    val basis: MemoryDateBasis,
    val placeLabel: String = "",
    val tags: Set<String> = emptySet(),
    val isVideo: Boolean = false,
)

/** The dates describe the actual members, not a guessed scene/location. */
internal data class MemoryGroupSpec(
    val key: String,
    val kind: MemoryKind,
    val match: MemoryMatch,
    val anchor: LocalDate,
    val members: List<MemoryEntry>,
    val placeLabel: String? = null,
    val stableSuffix: String = "",
) {
    // A group's visibility identity must not change if new files turn
    // a nearby group into an exact match. It contains no media identifiers.
    val visibilityKey: String get() = "${kind.name}:$anchor$stableSuffix"
    val firstDate: LocalDate get() = members.first().localDate
    val lastDate: LocalDate get() = members.last().localDate
    val capturedCount: Int = members.count { it.basis == MemoryDateBasis.Captured }
    val addedCount: Int = members.size - capturedCount
    // Compute off the UI thread during group creation. Once a common tag
    // disappears, stop comparing it (and finish early if none remain).
    val commonTags: Set<String> = run {
        val common = members.firstOrNull()?.tags.orEmpty().associateBy(::normalizedMemoryLabel).toMutableMap()
        for (index in 1 until members.size) {
            if (common.isEmpty()) break
            val labels = members[index].tags.mapTo(HashSet(), ::normalizedMemoryLabel)
            common.keys.retainAll(labels)
        }
        common.values.toSet()
    }
}

private fun normalizedMemoryLabel(value: String): String =
    value.trim().lowercase(Locale.ROOT)

/** Persist opaque keys, never the person's place label or tag text. */
internal fun memoryLabelKey(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(normalizedMemoryLabel(value).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

internal data class MemoryExclusions(
    val dateRanges: List<ClosedRange<LocalDate>> = emptyList(),
    val placeKeys: Set<String> = emptySet(),
    val tagKeys: Set<String> = emptySet(),
)

internal fun memoryExclusions(values: Set<String>): MemoryExclusions {
    val ranges = ArrayList<ClosedRange<LocalDate>>()
    val places = HashSet<String>()
    val tags = HashSet<String>()
    values.forEach { value ->
        when {
            value.startsWith("date:") -> {
                val parts = value.removePrefix("date:").split('/')
                if (parts.size == 2) runCatching {
                    val first = LocalDate.parse(parts[0])
                    val last = LocalDate.parse(parts[1])
                    if (first <= last) ranges += first..last
                }
            }
            value.startsWith("place:") -> places += value.removePrefix("place:")
            value.startsWith("tag:") -> tags += value.removePrefix("tag:")
        }
    }
    return MemoryExclusions(ranges, places, tags)
}

/**
 * Use the MediaStore date taken when available; otherwise use the recorded
 * import/add date, retaining that distinction in every group. Future or
 * invalid dates are never treated as memories. No decode or EXIF I/O.
 */
internal fun buildMemoryGroups(
    inputs: List<MemoryInput>,
    today: LocalDate,
    zone: ZoneId,
    exclusions: MemoryExclusions = MemoryExclusions(),
    checkActive: () -> Unit = {},
): List<MemoryGroupSpec> = buildMemoryTimeline(inputs, today, zone, exclusions, checkActive).groups

internal data class YearMemoryRecap(
    val year: Int,
    val members: List<MemoryEntry>,
    val monthPicks: Map<Int, MemoryEntry>,
    val captureDays: Int,
) {
    val videoCount: Int = members.count(MemoryEntry::isVideo)
    val photoCount: Int = members.size - videoCount
}

internal data class MemoryTimeline(
    val groups: List<MemoryGroupSpec>,
    val yearly: List<YearMemoryRecap>,
    val captureDays: Map<MonthDay, List<MemoryEntry>>,
)

/** One captured item per represented month, deterministic midpoint with
 * preference for photos. The picks are not rankings, and the full year
 * remains accessible. Added/import dates are deliberately excluded. */
internal fun yearMemoryRecaps(entries: List<MemoryEntry>, checkActive: () -> Unit = {}): List<YearMemoryRecap> =
    entries.asSequence().filter { it.basis == MemoryDateBasis.Captured }
        .groupBy { it.localDate.year }.entries.sortedByDescending { it.key }.map { (year, rows) ->
            checkActive()
            val ordered = rows.sortedWith(compareBy<MemoryEntry> { it.localDate }.thenBy { it.timestamp }.thenBy { it.key })
            val picks = ordered.groupBy { it.localDate.monthValue }.mapValues { (_, month) ->
                val photos = month.filterNot(MemoryEntry::isVideo)
                val candidates = photos.ifEmpty { month }
                candidates[(candidates.size - 1) / 2]
            }
            YearMemoryRecap(year, ordered, picks, ordered.mapTo(HashSet(), MemoryEntry::localDate).size)
        }

internal fun buildMemoryTimeline(
    inputs: List<MemoryInput>,
    today: LocalDate,
    zone: ZoneId,
    exclusions: MemoryExclusions = MemoryExclusions(),
    checkActive: () -> Unit = {},
): MemoryTimeline {
    fun validDate(ms: Long): LocalDate? = if (ms <= 0L) null else
        runCatching { Instant.ofEpochMilli(ms).atZone(zone).toLocalDate() }
            .getOrNull()?.takeUnless { it > today }
    val seen = HashSet<String>()
    val dated = ArrayList<MemoryEntry>()
    val labelHashes = HashMap<String, String>()
    fun digest(label: String): String = labelHashes.getOrPut(normalizedMemoryLabel(label)) { memoryLabelKey(label) }
    inputs.forEachIndexed { index, input ->
        if (index % 256 == 0) checkActive()
        if (input.key.isBlank() || !seen.add(input.key)) return@forEachIndexed
        val captured = validDate(input.capturedAtMs)
        val addedMs = input.addedAtSec.takeIf { it in 1L..(Long.MAX_VALUE / 1000L) }?.times(1000L)
        val added = addedMs?.let(::validDate)
        val date = captured ?: added ?: return@forEachIndexed
        val place = input.placeLabel.trim()
        if (exclusions.dateRanges.any { date in it } ||
            place.isNotEmpty() && exclusions.placeKeys.isNotEmpty() && digest(place) in exclusions.placeKeys ||
            exclusions.tagKeys.isNotEmpty() && input.tags.any { digest(it) in exclusions.tagKeys }) return@forEachIndexed
        val entry = if (captured != null) MemoryEntry(input.key, captured, input.capturedAtMs, MemoryDateBasis.Captured, place, input.tags, input.isVideo)
            else MemoryEntry(input.key, date, requireNotNull(addedMs), MemoryDateBasis.Added, place, input.tags, input.isVideo)
        dated += entry
    }
    fun group(kind: MemoryKind, anchor: LocalDate, match: MemoryMatch, entries: List<MemoryEntry>,
        placeLabel: String? = null, suffix: String = ""): MemoryGroupSpec {
        checkActive()
        val ordered = entries.sortedWith(compareBy<MemoryEntry> { it.localDate }.thenBy { it.timestamp }.thenBy { it.key })
        return MemoryGroupSpec("${kind.name}:$anchor:${match.name}$suffix", kind, match, anchor, ordered, placeLabel, suffix)
    }
    val byDate = dated.groupBy(MemoryEntry::localDate)
    val priorYears = dated.filter { it.localDate.year < today.year }.groupBy { it.localDate.year }
    fun annual(year: Int): MemoryGroupSpec? {
        val anchor = today.withYear(year) // leap-day clamp is NOT exact.
        val exactDate = anchor.takeIf { MonthDay.from(it) == MonthDay.from(today) }
        val nearby = (-3L..3L).flatMap { offset -> byDate[anchor.plusDays(offset)].orEmpty() }
        val month = priorYears[year].orEmpty().filter { it.localDate.month == today.month }
        fun matchFor(basis: MemoryDateBasis): Pair<MemoryMatch, List<MemoryEntry>>? {
            val exact = exactDate?.let { byDate[it] }.orEmpty().filter { it.basis == basis }
            if (exact.isNotEmpty()) return MemoryMatch.Exact to exact
            val nearbyMatch = nearby.filter { it.basis == basis }
            if (nearbyMatch.isNotEmpty()) return MemoryMatch.Nearby to nearbyMatch
            val monthMatch = month.filter { it.basis == basis }
            return monthMatch.takeIf { it.isNotEmpty() }?.let { MemoryMatch.Month to it }
        }
        val (match, members) = matchFor(MemoryDateBasis.Captured) ?: matchFor(MemoryDateBasis.Added) ?: return null
        return group(MemoryKind.YearAgo, anchor, match, members)
    }
    fun monthly(kind: MemoryKind, months: Long): MemoryGroupSpec? {
        val anchor = today.minusMonths(months)
        fun matchFor(basis: MemoryDateBasis): Pair<MemoryMatch, List<MemoryEntry>>? {
            val exact = dated.filter { it.basis == basis && it.localDate == anchor }
            if (exact.isNotEmpty()) return MemoryMatch.Exact to exact
            val nearby = dated.filter { it.basis == basis && it.localDate in anchor.minusDays(3)..anchor.plusDays(3) }
            return nearby.takeIf { it.isNotEmpty() }?.let { MemoryMatch.Nearby to it }
        }
        val (match, members) = matchFor(MemoryDateBasis.Captured) ?: matchFor(MemoryDateBasis.Added) ?: return null
        return group(kind, anchor, match, members)
    }

    val groups = mutableListOf<MemoryGroupSpec>()
    // Include a neighboring year only when its actual +/-3-day window
    // can cross New Year. Never match December and January of one year
    // as if they were consecutive anniversaries.
    val years = priorYears.keys.toMutableSet()
    if (today.monthValue == 1 && today.dayOfMonth <= 3) {
        dated.filter { it.localDate.monthValue == 12 && it.localDate.dayOfMonth >= 29 }
            .forEach { if (it.localDate.year + 1 < today.year) years += it.localDate.year + 1 }
    } else if (today.monthValue == 12 && today.dayOfMonth >= 29) {
        dated.filter { it.localDate.monthValue == 1 && it.localDate.dayOfMonth <= 3 }
            .forEach { if (it.localDate.year - 1 < today.year) years += it.localDate.year - 1 }
    }
    years.sortedDescending().forEach { year ->
        checkActive()
        annual(year)?.let(groups::add)
    }
    monthly(MemoryKind.MonthAgo, 1)?.let(groups::add)
    monthly(MemoryKind.ThreeMonthsAgo, 3)?.let(groups::add)
    val currentMonth = YearMonth.from(today)
    for ((kind, month) in listOf(MemoryKind.ThisMonth to currentMonth, MemoryKind.LastMonth to currentMonth.minusMonths(1))) {
        checkActive()
        val entries = dated.filter { YearMonth.from(it.localDate) == month }
        if (entries.isNotEmpty()) groups += group(kind, month.atDay(1), MemoryMatch.Recap, entries)
    }
    // A date-only story is the actual captured media in a recent calendar
    // week. It is not called a journey, trip or inferred event.
    dated.asSequence().filter { it.basis == MemoryDateBasis.Captured && it.localDate >= today.minusDays(90) }
        .groupBy { it.localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .entries.sortedByDescending { it.key }
        .filter { (_, entries) -> entries.size >= 4 && entries.map { it.localDate }.distinct().size >= 2 }
        .take(6).forEach { (week, entries) ->
            groups += group(MemoryKind.DateStory, week, MemoryMatch.Recap, entries)
        }

    // Labels are explicit user annotations, not location detection. Separate
    // different names and date bases; never merge across a >3 day gap or
    // call an imported timestamp the date of a trip. Added-only groups use
    // their actual calendar month and are labelled accordingly in the UI.
    val namedGroups = ArrayList<MemoryGroupSpec>()
    dated.asSequence().filter { it.placeLabel.isNotBlank() }
        .groupBy { normalizedMemoryLabel(it.placeLabel) to it.basis }
        .forEach { (_, entries) ->
            checkActive()
            val sorted = entries.sortedWith(compareBy<MemoryEntry> { it.localDate }.thenBy { it.timestamp })
            var cluster = ArrayList<MemoryEntry>()
            fun flush() {
                if (cluster.size >= 3) {
                    val first = cluster.first()
                    val anchor = if (first.basis == MemoryDateBasis.Added) YearMonth.from(first.localDate).atDay(1)
                        else first.localDate
                    val suffix = ":${digest(first.placeLabel)}:${first.basis.name}"
                    namedGroups += group(MemoryKind.Place, anchor, MemoryMatch.NamedPlace, cluster,
                        placeLabel = first.placeLabel, suffix = suffix)
                }
                cluster = ArrayList()
            }
            sorted.forEachIndexed { i, entry ->
                if (i % 256 == 0) checkActive()
                if (cluster.isNotEmpty()) {
                    val first = cluster.first()
                    val last = cluster.last()
                    val split = if (entry.basis == MemoryDateBasis.Added)
                        YearMonth.from(first.localDate) != YearMonth.from(entry.localDate)
                    else ChronoUnit.DAYS.between(last.localDate, entry.localDate) > 3 ||
                        ChronoUnit.DAYS.between(first.localDate, entry.localDate) > 14
                    if (split) flush()
                }
                cluster += entry
            }
            flush()
        }
    groups += namedGroups.sortedByDescending { it.lastDate }
    checkActive()
    val yearly = yearMemoryRecaps(dated, checkActive)
    val captureDays = dated.asSequence().filter { it.basis == MemoryDateBasis.Captured }
        .groupBy { MonthDay.from(it.localDate) }
    return MemoryTimeline(groups, yearly, captureDays)
}

/** Groups overlap intentionally (anniversary and a monthly recap). Play all
 * must show every actual member exactly once, in the displayed group order. */
internal fun memoryPlaybackKeys(groups: List<MemoryGroupSpec>): List<String> {
    val keys = LinkedHashSet<String>()
    groups.forEach { group -> group.members.forEach { keys += it.key } }
    return keys.toList()
}
