package software.facts.app.ui

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import software.facts.app.core.Format
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** A row that opens a date picker, limited to today and earlier unless [allowFuture]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRow(label: String, date: LocalDate, allowFuture: Boolean = false, onChange: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    LabeledRow(label, Format.day(Format.apiDay(date))) { picking = true }

    if (picking) {
        // The picker works in UTC millis; API days are plain calendar dates.
        val today = LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = allowFuture || !utcTimeMillis.toUtcDate().isAfter(today)
                override fun isSelectableYear(year: Int) = allowFuture || year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(it.toUtcDate()) }
                    picking = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

/** A row that opens a time picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeRow(label: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    LabeledRow(label, time.format(DateTimeFormatter.ofPattern("h:mm a", uiLocale()))) { picking = true }

    if (picking) {
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(LocalTime.of(state.hour, state.minute))
                    picking = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
}
