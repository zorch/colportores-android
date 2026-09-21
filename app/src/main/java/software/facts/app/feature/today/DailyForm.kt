package software.facts.app.feature.today

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import software.facts.app.ui.DateRow
import software.facts.app.ui.ErrorText
import software.facts.app.ui.FormDialog
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Section
import java.math.BigDecimal
import java.time.LocalDate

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

    val parsed = parsedAmounts(amounts)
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
        title = if (editing == null) stringResource(R.string.new_report) else stringResource(R.string.edit_report),
        canSave = !saving && leaderId != null && parsed.values.none { it == null },
        onCancel = { onClose(false) },
        onSave = ::save,
        // Pinned above the keyboard so the running total stays in view while typing.
        bottomBar = { TotalBar(total, stringResource(R.string.saving_sends_this_report_back_for).takeIf { editing?.status == DailyStatus.ACCEPTED }) },
    ) {
        Section {
            if (editing == null) {
                DateRow(stringResource(R.string.date), date) { date = it }
                RowDivider()
            }
            LeaderRow(leaders, editing?.leader, leaderId) { leaderId = it }
        }

        PaymentAmounts(stringResource(R.string.donations_by_payment_method), amounts)

        ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@Composable
private fun LeaderRow(leaders: List<Person>, current: Person?, selected: Int?, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // A report can point at a leader who has since left the program's list.
    val name = (leaders + listOfNotNull(current)).firstOrNull { it.id == selected }?.name ?: stringResource(R.string.choose)

    Box {
        LabeledRow(stringResource(R.string.leader_van), name) { open = true }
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
