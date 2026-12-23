package com.limaraya.raya.feature.memories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import java.time.LocalDate

internal fun compactCapsuleDate(day: String, month: String, year: String, today: LocalDate): LocalDate? =
    runCatching { LocalDate.of(year.toInt(), month.toInt(), day.toInt()) }.getOrNull()
        ?.takeIf { it > today && it.year <= maxOf(today.year, 2100) }

/** The standard Material calendar has a minimum width that exceeds a 320dp
 * window. Use accessible numeric date fields rather than clipping the calendar. */
@Composable
internal fun CompactCapsuleDateDialog(
    initial: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onChoose: (LocalDate) -> Unit,
) {
    var day by remember(initial) { mutableStateOf(initial.dayOfMonth.toString()) }
    var month by remember(initial) { mutableStateOf(initial.monthValue.toString()) }
    var year by remember(initial) { mutableStateOf(initial.year.toString()) }
    val selected = compactCapsuleDate(day, month, year, today)
    RayaDialog(
        title = t("Select date", "Pilih tanggal"),
        onDismissRequest = onDismiss,
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
                OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(),
                    label = { Text(t("Day", "Tanggal")) }, singleLine = true, keyboardOptions = keyboard)
                OutlinedTextField(month, { month = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(),
                    label = { Text(t("Month (1–12)", "Bulan (1–12)")) }, singleLine = true, keyboardOptions = keyboard)
                OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(),
                    label = { Text(t("Year", "Tahun")) }, singleLine = true, keyboardOptions = keyboard)
                if (selected == null) Text(t("Choose a valid date after today.", "Pilih tanggal yang valid setelah hari ini."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        actions = {
            RayaDialogPrimary(t("Choose", "Pilih"), enabled = selected != null,
                onClick = { selected?.let(onChoose) })
            RayaDialogSecondary(t("Cancel", "Batal"), onDismiss)
        },
    )
}
