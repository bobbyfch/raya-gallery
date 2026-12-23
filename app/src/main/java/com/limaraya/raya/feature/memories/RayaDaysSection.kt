package com.limaraya.raya.feature.memories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MAX_RAYA_DAYS
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaDay
import com.limaraya.raya.data.decodeRayaDays
import com.limaraya.raya.data.encodeRayaDay
import com.limaraya.raya.data.newRayaDay
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import java.time.LocalDate
import java.time.MonthDay
import java.time.Month
import java.time.format.TextStyle
import java.time.format.DateTimeFormatter

private fun dayLabel(day: MonthDay): String =
    day.atYear(2000).format(DateTimeFormatter.ofPattern("d MMMM", I18n.locale))

/** Recurring date bookmarks, not time capsules. Match captures on exactly the
 * chosen month/day in the current visible, privacy-filtered Memories index. */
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
    var records by remember(prefs) { mutableStateOf(decodeRayaDays(prefs.getStringSet("days", emptySet()).orEmpty())) }
    var open by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(MonthDay.from(today)) }
    var chooseMonth by remember { mutableStateOf(false) }
    var chooseDay by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<RayaDay?>(null) }
    fun store(days: List<RayaDay>) {
        if (records != null && days.size <= MAX_RAYA_DAYS && days.all(RayaDay::isValid)) {
            prefs.edit().putStringSet("days", days.mapTo(HashSet(), ::encodeRayaDay)).apply()
            records = days.sortedWith(compareBy<RayaDay> { it.date }.thenBy { it.title })
        }
    }
    val due = records.orEmpty().count { it.date == MonthDay.from(today) }
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .clickable(role = Role.Button) { open = true; editing = false }
        .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RayaIcon(R.drawable.ic_native_calendar, null, Modifier.size(25.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text("Raya Day", style = MaterialTheme.typography.titleMedium)
            Text(when {
                due > 0 -> t("$due special days today", "$due hari istimewa hari ini")
                records.orEmpty().isNotEmpty() -> I18n.count(records!!.size, "special day", "special days", "hari istimewa")
                else -> t("Remember the same day every year", "Kenang tanggal yang sama setiap tahun")
            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RayaIcon(R.drawable.ic_native_chevron_right, null, Modifier.size(20.dp))
    }

    if (open) RayaAlertDialog(
        onDismissRequest = { open = false; editing = false },
        title = { Text(if (editing) t("Add a special day", "Tambah hari istimewa") else "Raya Day") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editing) {
                    Text(t("Repeats every year. Only captures on this exact date appear.",
                        "Berulang setiap tahun. Hanya jepretan pada tanggal persis ini yang ditampilkan."))
                    OutlinedTextField(title, { title = it.take(64) }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(t("Name", "Nama")) })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            TextButton(onClick = { chooseMonth = true }) {
                                Text(date.month.getDisplayName(TextStyle.FULL, I18n.locale))
                            }
                            RayaDropdownMenu(expanded = chooseMonth, onDismissRequest = { chooseMonth = false }) {
                                Month.values().forEach { month ->
                                    RayaDropdownMenuItem(text = { Text(month.getDisplayName(TextStyle.FULL, I18n.locale)) },
                                        onClick = {
                                            date = MonthDay.of(month, date.dayOfMonth.coerceAtMost(month.maxLength()))
                                            chooseMonth = false
                                        })
                                }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            TextButton(onClick = { chooseDay = true }) { Text(date.dayOfMonth.toString()) }
                            RayaDropdownMenu(expanded = chooseDay, onDismissRequest = { chooseDay = false }) {
                                (1..date.month.maxLength()).forEach { day ->
                                    RayaDropdownMenuItem(text = { Text(day.toString()) }, onClick = {
                                        date = MonthDay.of(date.month, day); chooseDay = false
                                    })
                                }
                            }
                        }
                    }
                    Text(dayLabel(date), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(t("Special dates shown in Memories. No reminder or locked media.",
                        "Tanggal istimewa dalam Kenangan. Tidak ada pengingat atau media yang dikunci."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (records == null) Text(t("Could not read saved dates.", "Tanggal tersimpan tidak dapat dibaca."),
                        color = MaterialTheme.colorScheme.error)
                    else if (records.orEmpty().isEmpty()) Text(t("No special dates yet.", "Belum ada hari istimewa."))
                    records.orEmpty().forEach { day ->
                        val captures = captureDays[day.date].orEmpty()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(day.title, style = MaterialTheme.typography.titleSmall)
                                Text(dayLabel(day.date) + if (day.date == MonthDay.from(today)) " · " + t("Today", "Hari ini") else "",
                                    style = MaterialTheme.typography.bodySmall)
                                Text(I18n.count(captures.size, "capture", "captures", "jepretan"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { removing = day }) {
                                RayaIcon(R.drawable.ic_raya_trash_regular, t("Remove ${day.title}", "Hapus ${day.title}"))
                            }
                        }
                        if (captures.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { open = false; onOpen(captures, captures.first()) }) {
                                Text(t("View", "Lihat"))
                            }
                            TextButton(onClick = { open = false; onPlay(captures) }) { Text(t("Play", "Putar")) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (editing) TextButton(onClick = {
                newRayaDay(title, date)?.let { day -> store(records.orEmpty() + day); editing = false }
            }, enabled = title.isNotBlank() && title.none(Char::isISOControl) && records != null &&
                records.orEmpty().size < MAX_RAYA_DAYS) { Text(t("Save", "Simpan")) }
            else TextButton(onClick = { editing = true; title = ""; date = MonthDay.from(today) },
                enabled = records != null && records.orEmpty().size < MAX_RAYA_DAYS) { Text(t("Add day", "Tambah hari")) }
        },
        dismissButton = { TextButton(onClick = { if (editing) editing = false else open = false }) {
            Text(if (editing) t("Cancel", "Batal") else t("Close", "Tutup"))
        } },
    )
    removing?.let { day ->
        RayaAlertDialog(onDismissRequest = { removing = null },
            title = { Text(t("Remove this day?", "Hapus hari ini?")) },
            text = { Text(t("Only the saved recurring date is removed. Original media stays.",
                "Hanya tanggal berulang yang dihapus. Media asli tetap utuh.")) },
            confirmButton = { TextButton(onClick = {
                store(records.orEmpty().filterNot { it.id == day.id }); removing = null
            }) { Text(t("Remove", "Hapus")) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(t("Cancel", "Batal")) } })
    }
}
