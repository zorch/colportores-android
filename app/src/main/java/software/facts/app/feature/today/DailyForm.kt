package software.facts.app.feature.today

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.ApiException
import software.facts.app.core.Daily
import software.facts.app.core.DailyStatus
import software.facts.app.core.Format
import software.facts.app.core.PaymentMethod
import software.facts.app.core.Person
import software.facts.app.ui.ErrorText
import software.facts.app.ui.FormDialog
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

sealed interface DailyFormMode {
    data class Create(val day: String) : DailyFormMode
    data class Edit(val daily: Daily) : DailyFormMode
}

/** What the user typed for one payment method: blank counts as 0, anything else must be a non-negative amount. */
internal fun parseAmount(text: String): Double? =
    if (text.isBlank()) 0.0 else text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }

@Composable
fun DailyForm(mode: DailyFormMode, leaders: List<Person>, onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    val editing = (mode as? DailyFormMode.Edit)?.daily

    var date by remember { mutableStateOf((mode as? DailyFormMode.Create)?.let { Format.date(it.day) } ?: LocalDate.now()) }
    var leaderId by remember { mutableStateOf(editing?.leader?.id ?: leaders.singleOrNull()?.id) }
    val amounts = remember {
        mutableStateMapOf<PaymentMethod, String>().apply {
            PaymentMethod.entries.forEach { method ->
                val amount = editing?.amount(method) ?: 0.0
                if (amount > 0) put(method, BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString())
            }
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val parsed = PaymentMethod.entries.associateWith { parseAmount(amounts[it].orEmpty()) }
    val total = parsed.values.sumOf { it ?: 0.0 }

    fun save() {
        val leader = leaderId ?: return
        saving = true
        error = null
        val body = buildJsonObject {
            put("leader_id", leader)
            parsed.forEach { (method, amount) -> put(method.key, amount ?: 0.0) }
            if (editing == null) put("date", Format.apiDay(date))
        }
        scope.launch {
            try {
                api.call { if (editing == null) createDaily(body) else updateDaily(editing.id, body) }
                onClose(true)
            } catch (e: ApiException) {
                error = e.message
                saving = false
            }
        }
    }

    FormDialog(
        title = if (editing == null) "New report" else "Edit report",
        canSave = !saving && leaderId != null && parsed.values.none { it == null },
        onCancel = { onClose(false) },
        onSave = ::save,
        // Pinned above the keyboard so the running total stays in view while typing.
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                SectionRow(Modifier.navigationBarsPadding()) {
                    Column(Modifier.weight(1f)) {
                        Text("Total")
                        if (editing?.status == DailyStatus.ACCEPTED) {
                            Text(
                                "Saving sends this report back for review.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(Format.money(total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Section {
            if (editing == null) {
                DateRow(date) { date = it }
                RowDivider()
            }
            LeaderRow(leaders, editing?.leader, leaderId) { leaderId = it }
        }

        Section("Donations by payment method") {
            PaymentMethod.entries.forEachIndexed { index, method ->
                if (index > 0) RowDivider()
                SectionRow(verticalPadding = 6.dp) {
                    Text(method.label, Modifier.weight(1f))
                    OutlinedTextField(
                        value = amounts[method].orEmpty(),
                        onValueChange = { text -> if (text.length <= 10 && text.all { it.isDigit() || it == '.' || it == ',' }) amounts[method] = text },
                        placeholder = { Text("0.00", Modifier.width(96.dp), textAlign = TextAlign.End) },
                        prefix = { Text("$") },
                        isError = parsed[method] == null,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = if (method == PaymentMethod.entries.last()) ImeAction.Done else ImeAction.Next,
                        ),
                        modifier = Modifier.width(150.dp),
                    )
                }
            }
        }

        ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRow(date: LocalDate, onChange: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    LabeledRow("Date", Format.day(Format.apiDay(date))) { picking = true }

    if (picking) {
        // The picker works in UTC millis; API days are plain calendar dates.
        val today = LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = !utcTimeMillis.toUtcDate().isAfter(today)
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(it.toUtcDate()) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

@Composable
private fun LeaderRow(leaders: List<Person>, current: Person?, selected: Int?, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // A report can point at a leader who has since left the program's list.
    val name = (leaders + listOfNotNull(current)).firstOrNull { it.id == selected }?.name ?: "Choose…"

    Box {
        LabeledRow("Leader (van)", name) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            leaders.forEach { leader ->
                DropdownMenuItem(text = { Text(leader.name) }, onClick = {
                    onSelect(leader.id)
                    open = false
                })
            }
        }
    }
}
