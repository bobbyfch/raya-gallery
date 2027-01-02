package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.safeBoolean

import com.limaraya.raya.data.safeStringSet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.HolidaySource
import com.limaraya.raya.data.HolidayYear
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MAX_RAYA_DAYS
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PublicHoliday
import com.limaraya.raya.data.RayaDay
import com.limaraya.raya.data.decodeRayaDays
import com.limaraya.raya.data.encodeRayaDay
import com.limaraya.raya.data.loadIndonesiaHolidays
import com.limaraya.raya.data.newRayaDay
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSearchPill
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSheetHeader
import com.limaraya.raya.ui.components.RayaUtilityRow
import com.limaraya.raya.ui.theme.Bloom
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private fun monthDayLabel(day: MonthDay): String =
    day.atYear(2000).format(DateTimeFormatter.ofPattern("d MMMM", I18n.locale))

private fun dateLabel(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", I18n.locale))

private fun captureDate(item: MediaItem): LocalDate? {
    val ms = if (item.dateTakenMs > 0) item.dateTakenMs else item.sortTimeMs
    if (ms <= 0) return null
    return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
}

private data class DayCaptures(
    val all: List<MediaItem>,
    val todayCount: Int,
    val previousCount: Int,
)

private fun capturesFor(
    monthDay: MonthDay,
    today: LocalDate,
    captureDays: Map<MonthDay, List<MediaItem>>,
): DayCaptures {
    val all = captureDays[monthDay].orEmpty()
    var todayCount = 0
    var previousCount = 0
    all.forEach { item ->
        val date = captureDate(item)
        when {
            date == today -> todayCount++
            date != null && date.year < today.year -> previousCount++
        }
    }
    return DayCaptures(all, todayCount, previousCount)
}

/**
 * Foto untuk satu kejadian hari besar: tanggal persis saja. Hari besar
 * tahun depan belum terjadi, jadi tidak boleh mewarisi foto tanggal
 * yang sama tahun-tahun sebelumnya (bug vonis Bobby 27 Des 2026).
 */
private fun exactCaptures(
    date: LocalDate,
    captureDays: Map<MonthDay, List<MediaItem>>,
): DayCaptures {
    val all = captureDays[MonthDay.from(date)].orEmpty()
        .filter { captureDate(it) == date }
    return DayCaptures(all, 0, 0)
}

private fun captureSummary(captures: DayCaptures): String = when {
    captures.all.isEmpty() -> t("No photos yet", "Belum ada foto")
    captures.todayCount > 0 && captures.previousCount > 0 -> t(
        "${captures.todayCount} today · ${captures.previousCount} from earlier years",
        "${captures.todayCount} hari ini · ${captures.previousCount} tahun lalu",
    )
    captures.todayCount > 0 -> t(
        "${captures.todayCount} photos today",
        "${captures.todayCount} foto hari ini",
    )
    captures.previousCount > 0 -> t(
        "${captures.previousCount} photos from earlier years",
        "${captures.previousCount} foto tahun lalu",
    )
    else -> I18n.count(captures.all.size, "capture", "captures", "jepretan")
}

/**
 * Raya Day: Indonesian public holidays plus the user's own recurring dates.
 * Public holidays load automatically from Nager.Date, cache on-device, and
 * fall back to bundled data offline. Turning automatic holidays off stops
 * the fetch and hides public holidays; custom dates always stay local.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RayaDaysSection(
    today: LocalDate,
    captureDays: Map<MonthDay, List<MediaItem>>,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onPlay: (List<MediaItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("raya_recurring_days", 0) }
    var records by remember(prefs) {
        mutableStateOf(decodeRayaDays(prefs.safeStringSet("days")))
    }
    var automatic by remember(prefs) {
        mutableStateOf(prefs.safeBoolean("automatic_holidays", true))
    }
    var holidayYears by remember { mutableStateOf<List<HolidayYear>>(emptyList()) }
    var loadingHolidays by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(MonthDay.from(today)) }
    var chooseMonth by remember { mutableStateOf(false) }
    var chooseDay by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<RayaDay?>(null) }

    val photoYears = remember(captureDays) {
        captureDays.values.flatten().mapNotNull { captureDate(it)?.year }.toSet()
    }
    LaunchedEffect(context, today, automatic, photoYears) {
        loadingHolidays = automatic
        holidayYears = loadIndonesiaHolidays(context, today, automatic, photoYears)
        loadingHolidays = false
    }

    fun store(days: List<RayaDay>) {
        if (records != null && days.size <= MAX_RAYA_DAYS && days.all(RayaDay::isValid)) {
            prefs.edit().putStringSet("days", days.mapTo(HashSet(), ::encodeRayaDay)).apply()
            records = days.sortedWith(compareBy<RayaDay> { it.date }.thenBy { it.title })
        }
    }

    val holidays = if (automatic) {
        holidayYears.flatMap { it.holidays }.distinctBy { it.date to it.localName }.sortedBy { it.date }
    } else emptyList()
    val dueHolidays = holidays.filter { it.date == today }
    val dueCustom = records.orEmpty().filter { it.date == MonthDay.from(today) }
    val nextHoliday = holidays.firstOrNull { it.date.isAfter(today) }
    val nextCustom = records.orEmpty()
        .map { day ->
            val thisYear = day.date.atYear(today.year)
            day to if (thisYear.isAfter(today)) thisYear else day.date.atYear(today.year + 1)
        }
        .minByOrNull { it.second }
    val subtitle = when {
        dueHolidays.isNotEmpty() -> dueHolidays.first().title(I18n.isIndonesia) +
            " · " + t("Today", "Hari ini")
        dueCustom.isNotEmpty() -> dueCustom.first().title + " · " + t("Today", "Hari ini")
        nextHoliday != null && (nextCustom == null || !nextHoliday.date.isAfter(nextCustom.second)) ->
            nextHoliday.title(I18n.isIndonesia) + " · " + dateLabel(nextHoliday.date)
        nextCustom != null -> nextCustom.first.title + " · " + dateLabel(nextCustom.second)
        automatic && loadingHolidays -> t("Loading holidays…", "Memuat hari besar…")
        else -> t("Holidays and special dates", "Hari besar dan tanggal istimewa")
    }

    RayaUtilityRow(
        title = "Raya Day",
        subtitle = subtitle,
        icon = R.drawable.ic_raya_calendar_blank_regular,
        onClick = { open = true; editing = false },
        modifier = modifier,
    )

    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false; editing = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = Bloom.gutter, vertical = Bloom.step),
                verticalArrangement = Arrangement.spacedBy(Bloom.step),
            ) {
                RayaSheetHeader(
                    title = if (editing) t("Add special day", "Tambah hari istimewa") else "Raya Day",
                    onClose = { if (editing) editing = false else open = false },
                )
                if (editing) {
                    RayaSearchPill(
                        value = title,
                        onValueChange = { title = it.take(64) },
                        placeholder = t("Name", "Nama"),
                        leadingIcon = R.drawable.ic_raya_calendar_blank_regular,
                        clearContentDescription = t("Clear name", "Hapus nama"),
                        imeAction = ImeAction.Done,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                    ) {
                        Box(Modifier.weight(1f)) {
                            RayaChoiceChip(
                                label = date.month.getDisplayName(TextStyle.FULL, I18n.locale),
                                selected = true,
                                onClick = { chooseMonth = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            RayaDropdownMenu(
                                expanded = chooseMonth,
                                onDismissRequest = { chooseMonth = false },
                            ) {
                                Month.entries.forEach { month ->
                                    RayaDropdownMenuItem(
                                        text = {
                                            Text(month.getDisplayName(TextStyle.FULL, I18n.locale))
                                        },
                                        trailingIcon = if (month == date.month) {
                                            { RayaIcon(R.drawable.ic_raya_check_regular, null) }
                                        } else null,
                                        onClick = {
                                            date = MonthDay.of(
                                                month,
                                                date.dayOfMonth.coerceAtMost(month.maxLength()),
                                            )
                                            chooseMonth = false
                                        },
                                    )
                                }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            RayaChoiceChip(
                                label = date.dayOfMonth.toString(),
                                selected = true,
                                onClick = { chooseDay = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            RayaDropdownMenu(
                                expanded = chooseDay,
                                onDismissRequest = { chooseDay = false },
                            ) {
                                (1..date.month.maxLength()).forEach { day ->
                                    RayaDropdownMenuItem(
                                        text = { Text(day.toString()) },
                                        trailingIcon = if (day == date.dayOfMonth) {
                                            { RayaIcon(R.drawable.ic_raya_check_regular, null) }
                                        } else null,
                                        onClick = {
                                            date = MonthDay.of(date.month, day)
                                            chooseDay = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        monthDayLabel(date) + " · " + t("Every year", "Setiap tahun"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                    ) {
                        RayaSecondaryButton(
                            label = t("Cancel", "Batal"),
                            onClick = { editing = false },
                            modifier = Modifier.weight(1f),
                        )
                        RayaPrimaryButton(
                            label = t("Save", "Simpan"),
                            onClick = {
                                newRayaDay(title, date)?.let { day ->
                                    store(records.orEmpty() + day)
                                    editing = false
                                }
                            },
                            enabled = title.isNotBlank() && title.none(Char::isISOControl) &&
                                records != null && records.orEmpty().size < MAX_RAYA_DAYS,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.size(Bloom.step))
                } else {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Bloom.panelRadius))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = Bloom.compactGutter, vertical = Bloom.step),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                t("Automatic holidays", "Hari besar otomatis"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                t(
                                    "Only the holiday list is loaded. Photos and user data are not sent.",
                                    "Hanya daftar hari besar yang dimuat. Foto dan data pengguna tidak dikirim.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = automatic,
                            onCheckedChange = { enabled ->
                                automatic = enabled
                                prefs.edit().putBoolean("automatic_holidays", enabled).apply()
                            },
                        )
                    }
                    if (automatic) {
                        val source = when {
                            loadingHolidays -> t("Loading…", "Memuat…")
                            holidayYears.any { it.source == HolidaySource.Network } ->
                                t("Nager.Date · saved on device", "Nager.Date · tersimpan di perangkat")
                            holidayYears.any { it.source == HolidaySource.Cache } ->
                                t("Saved on device", "Tersimpan di perangkat")
                            else -> t("Offline list", "Daftar offline")
                        }
                        Text(
                            source,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (automatic && holidays.isNotEmpty()) {
                        HolidayCalendar(
                            today = today,
                            holidayDates = holidays.map { it.date }.toSet(),
                            photoDates = captureDays.values.flatten()
                                .mapNotNull { captureDate(it) }.toSet(),
                        )
                    }
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(Bloom.step),
                    ) {
                        if (automatic && holidays.isNotEmpty()) {
                            // Sudah lewat: foto tanggal persis kejadian itu.
                            val past = holidays.filter { it.date.isBefore(today) }
                                .sortedByDescending { it.date }.take(8)
                            if (past.isNotEmpty()) {
                                item(key = "holidays-past-heading") {
                                    Text(
                                        t("Recent holidays", "Hari besar terakhir"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                items(past, key = { "past:${it.date}:${it.localName}" }) { holiday ->
                                    HolidayRow(
                                        holiday = holiday,
                                        today = today,
                                        captures = exactCaptures(holiday.date, captureDays),
                                        onOpen = { rows, item -> open = false; onOpen(rows, item) },
                                        onPlay = { rows -> open = false; onPlay(rows) },
                                    )
                                }
                            }
                            // Akan datang: belum terjadi, tanpa foto/aksi.
                            val upcoming = holidays.filter { !it.date.isBefore(today) }.take(8)
                            if (upcoming.isNotEmpty()) {
                                item(key = "holidays-upcoming-heading") {
                                    Text(
                                        t("Upcoming", "Akan datang"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                items(upcoming, key = { "holiday:${it.date}:${it.localName}" }) { holiday ->
                                    HolidayRow(
                                        holiday = holiday,
                                        today = today,
                                        captures = if (holiday.date == today) {
                                            exactCaptures(holiday.date, captureDays)
                                        } else DayCaptures(emptyList(), 0, 0),
                                        onOpen = { rows, item -> open = false; onOpen(rows, item) },
                                        onPlay = { rows -> open = false; onPlay(rows) },
                                    )
                                }
                            }
                        }
                        item(key = "custom-heading") {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    t("My dates", "Tanggal saya"),
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton(
                                    onClick = {
                                        editing = true
                                        title = ""
                                        date = MonthDay.from(today)
                                    },
                                    enabled = records != null && records.orEmpty().size < MAX_RAYA_DAYS,
                                ) {
                                    RayaIcon(
                                        R.drawable.ic_raya_plus_regular,
                                        t("Add special day", "Tambah hari istimewa"),
                                    )
                                }
                            }
                        }
                        if (records == null) {
                            item(key = "custom-error") {
                                Text(
                                    t("Saved dates could not be read.", "Tanggal tersimpan tidak dapat dibaca."),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else if (records.orEmpty().isEmpty()) {
                            item(key = "custom-empty") {
                                EmptyState(
                                    title = t("No special dates yet", "Belum ada hari istimewa"),
                                    message = "",
                                    icon = R.drawable.ic_raya_calendar_blank_regular,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
                                    action = {
                                        RayaPrimaryButton(
                                            label = t("Add day", "Tambah hari"),
                                            onClick = {
                                                editing = true
                                                title = ""
                                                date = MonthDay.from(today)
                                            },
                                            icon = R.drawable.ic_raya_plus_regular,
                                        )
                                    },
                                )
                            }
                        }
                        items(records.orEmpty(), key = { "custom:${it.id}" }) { day ->
                            CustomDayRow(
                                day = day,
                                today = today,
                                captures = capturesFor(day.date, today, captureDays),
                                onOpen = { rows, item -> open = false; onOpen(rows, item) },
                                onPlay = { rows -> open = false; onPlay(rows) },
                                onRemove = { removing = day },
                            )
                        }
                    }
                    Spacer(Modifier.size(Bloom.fine))
                }
            }
        }
    }

    removing?.let { day ->
        RayaAlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(t("Remove this day?", "Hapus hari ini?")) },
            text = { Text(day.title + " · " + monthDayLabel(day.date)) },
            confirmButton = {
                RayaPrimaryButton(
                    label = t("Remove", "Hapus"),
                    danger = true,
                    onClick = {
                        store(records.orEmpty().filterNot { it.id == day.id })
                        removing = null
                    },
                )
            },
            dismissButton = {
                RayaSecondaryButton(t("Cancel", "Batal"), onClick = { removing = null })
            },
        )
    }
}


/**
 * Kalender bulan Raya Day: titik biru = hari besar, titik kecil =
 * ada foto hari itu, cincin = hari ini. Geser bulan dengan panah.
 */
@Composable
private fun HolidayCalendar(
    today: LocalDate,
    holidayDates: Set<LocalDate>,
    photoDates: Set<LocalDate>,
) {
    var month by remember(today) {
        mutableStateOf(java.time.YearMonth.from(today))
    }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Bloom.panelRadius))
            .background(colors.surfaceContainer)
            .padding(Bloom.compactGutter),
        verticalArrangement = Arrangement.spacedBy(Bloom.step),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", I18n.locale)),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = { month = month.minusMonths(1) }) {
                RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Previous month", "Bulan sebelumnya"))
            }
            IconButton(onClick = { month = month.plusMonths(1) }) {
                RayaIcon(R.drawable.ic_native_chevron_right, t("Next month", "Bulan berikutnya"))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            (1..7).map { java.time.DayOfWeek.of(it).getDisplayName(TextStyle.NARROW, I18n.locale) }.forEach { label ->
                Text(
                    label, Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1 // Senin = 0
        val cells = lead + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val dayNum = row * 7 + col - lead + 1
                    Box(
                        Modifier.weight(1f).heightIn(min = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (dayNum in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNum)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(30.dp).clip(RoundedCornerShape(percent = 50))
                                        .background(
                                            if (date == today) colors.primary
                                            else if (date in holidayDates) colors.primaryContainer
                                            else androidx.compose.ui.graphics.Color.Transparent,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        dayNum.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (date == today || date in holidayDates) {
                                            FontWeight.SemiBold
                                        } else FontWeight.Normal,
                                        color = when {
                                            date == today -> colors.onPrimary
                                            date in holidayDates -> colors.onPrimaryContainer
                                            else -> colors.onSurface
                                        },
                                    )
                                }
                                Box(
                                    Modifier.size(4.dp).clip(RoundedCornerShape(percent = 50))
                                        .background(
                                            if (date in photoDates) colors.primary
                                            else androidx.compose.ui.graphics.Color.Transparent,
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HolidayRow(
    holiday: PublicHoliday,
    today: LocalDate,
    captures: DayCaptures,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onPlay: (List<MediaItem>) -> Unit,
) {
    val daysAway = java.time.temporal.ChronoUnit.DAYS.between(today, holiday.date)
    DayRow(
        title = holiday.title(I18n.isIndonesia),
        subtitle = dateLabel(holiday.date) + when {
            holiday.date == today -> " · " + t("Today", "Hari ini")
            daysAway > 0 -> " · " + t("in $daysAway days", "$daysAway hari lagi")
            else -> ""
        },
        captures = captures,
        showCaptures = !holiday.date.isAfter(today),
        onOpen = onOpen,
        onPlay = onPlay,
    )
}

@Composable
private fun CustomDayRow(
    day: RayaDay,
    today: LocalDate,
    captures: DayCaptures,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onPlay: (List<MediaItem>) -> Unit,
    onRemove: () -> Unit,
) {
    DayRow(
        title = day.title,
        subtitle = monthDayLabel(day.date) +
            if (day.date == MonthDay.from(today)) " · " + t("Today", "Hari ini") else "",
        captures = captures,
        onOpen = onOpen,
        onPlay = onPlay,
        onRemove = onRemove,
    )
}

@Composable
private fun DayRow(
    title: String,
    subtitle: String,
    captures: DayCaptures,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onPlay: (List<MediaItem>) -> Unit,
    onRemove: (() -> Unit)? = null,
    showCaptures: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clip(RoundedCornerShape(Bloom.panelRadius))
            .background(colors.surfaceContainer)
            .padding(start = Bloom.compactGutter, top = Bloom.step, bottom = Bloom.step, end = Bloom.fine),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(percent = 50))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(
                R.drawable.ic_raya_calendar_blank_regular,
                null,
                Modifier.size(Bloom.icon),
                tint = colors.onPrimaryContainer,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (showCaptures) subtitle + " · " + captureSummary(captures) else subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showCaptures && captures.all.isNotEmpty()) {
            IconButton(onClick = { onOpen(captures.all, captures.all.first()) }) {
                RayaIcon(R.drawable.ic_raya_images_light, t("View photos", "Lihat foto"))
            }
            IconButton(onClick = { onPlay(captures.all) }) {
                RayaIcon(R.drawable.ic_raya_play_regular, t("Play photos", "Putar foto"))
            }
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                RayaIcon(R.drawable.ic_raya_trash_regular, t("Remove $title", "Hapus $title"))
            }
        }
    }
}
