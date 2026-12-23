package com.limaraya.raya.feature.memories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
                val dayField: @Composable (Modifier) -> Unit = { modifier ->
                    CapsuleTextField(day, { day = it.filter(Char::isDigit).take(2) }, t("Day", "Tanggal"), modifier,
                        keyboardOptions = keyboard)
                }
                val monthField: @Composable (Modifier) -> Unit = { modifier ->
                    CapsuleTextField(month, { month = it.filter(Char::isDigit).take(2) }, t("Month", "Bulan"), modifier,
                        keyboardOptions = keyboard)
                }
                val yearField: @Composable (Modifier) -> Unit = { modifier ->
                    CapsuleTextField(year, { year = it.filter(Char::isDigit).take(4) }, t("Year", "Tahun"), modifier,
                        keyboardOptions = keyboard)
                }
                if (LocalConfiguration.current.screenWidthDp >= 480 && LocalDensity.current.fontScale <= 1.2f) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dayField(Modifier.weight(1f)); monthField(Modifier.weight(1f)); yearField(Modifier.weight(1.3f))
                    }
                } else {
                    dayField(Modifier.fillMaxWidth()); monthField(Modifier.fillMaxWidth()); yearField(Modifier.fillMaxWidth())
                }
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

/** Shared filled field chrome for capsule draft and compact date entry. */
@Composable
internal fun CapsuleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = MaterialTheme.colorScheme
    TextField(value = value, onValueChange = onValueChange, modifier = modifier,
        enabled = enabled, label = { Text(label) }, singleLine = singleLine,
        minLines = minLines, maxLines = maxLines, keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainerHigh,
            disabledContainerColor = colors.surfaceContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ))
}
