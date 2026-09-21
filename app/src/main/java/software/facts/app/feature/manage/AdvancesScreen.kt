package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import software.facts.app.core.Advance
import software.facts.app.core.ApiException
import software.facts.app.core.DailyStatus
import software.facts.app.core.FactsApi
import software.facts.app.core.Format
import software.facts.app.core.Member
import software.facts.app.feature.today.parseAmount
import software.facts.app.ui.ConfirmDialog
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FormField
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.MessageDialog
import software.facts.app.ui.PeoplePicker
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatusBadge
import software.facts.app.ui.StatusColors
import software.facts.app.ui.SubmitForm

/** Cash handed to students ahead of their scholarship; it shows up as a deduction in Scholarships & pay. */
@Composable
fun AdvancesScreen(isDirector: Boolean, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Advance?>(null) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        stringResource(R.string.advances),
        onBack = onBack,
        actions = { IconButton(onClick = { adding = true }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_advance)) } },
    ) { padding ->
        Loadable("advances", { advances() }, Modifier.padding(padding)) { data, reload ->
            fun act(work: suspend FactsApi.() -> Unit) {
                working = true
                scope.launch {
                    try {
                        api.call(work)
                    } catch (e: ApiException) {
                        error = e.message
                    }
                    reload()
                    working = false
                }
            }

            if (data.advances.isEmpty()) {
                EmptyState(Icons.Default.Payments, stringResource(R.string.no_advances), stringResource(R.string.record_money_handed_to_students_before))
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    Section {
                        LabeledRow(stringResource(R.string.total_advanced), Format.money(data.total))
                        if (data.pending > 0) {
                            RowDivider()
                            SectionRow {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = StatusColors.pending)
                                Text(stringResource(R.string.waiting_for_a_director, data.pending), color = StatusColors.pending)
                            }
                        }
                    }
                    Section {
                        data.advances.forEachIndexed { index, advance ->
                            if (index > 0) RowDivider()
                            Column {
                                SectionRow(verticalPadding = 10.dp) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(advance.student)
                                        Text(
                                            "${advance.description} · ${Format.day(advance.date)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(Format.money(advance.total))
                                        if (advance.isPending) StatusBadge(DailyStatus.PENDING)
                                    }
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { removing = advance }, enabled = !working) {
                                        Text(if (advance.isPending) stringResource(R.string.deny) else stringResource(R.string.delete_3), color = MaterialTheme.colorScheme.error)
                                    }
                                    // Only a director turns a leader's request into a real deduction.
                                    if (isDirector && advance.isPending) {
                                        TextButton(onClick = { act { acceptAdvance(advance.id) } }, enabled = !working) { Text(stringResource(R.string.accept)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (adding) {
                NewAdvanceForm(isDirector) { saved ->
                    adding = false
                    if (saved) reload()
                }
            }

            removing?.let { advance ->
                ConfirmDialog(
                    title = if (advance.isPending) stringResource(R.string.deny_this_advance) else stringResource(R.string.delete_this_advance),
                    text = "${advance.student} · ${Format.money(advance.total)} · ${advance.description}",
                    confirm = if (advance.isPending) stringResource(R.string.deny) else stringResource(R.string.delete_3),
                    onDismiss = { removing = null },
                    onConfirm = {
                        removing = null
                        act { deleteAdvance(advance.id) }
                    },
                )
            }
        }
    }

    MessageDialog(stringResource(R.string.couldnt_update_the_advance), error) { error = null }
}

@Composable
private fun NewAdvanceForm(isDirector: Boolean, onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val members by produceState(emptyList<Member>()) { value = runCatching { api.call { members() }.members }.getOrDefault(emptyList()) }
    val selected = remember { mutableStateListOf<Int>() }
    var total by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val amount = parseAmount(total)

    SubmitForm(
        title = stringResource(R.string.new_advance),
        canSave = amount != null && amount > 0 && description.isNotBlank() && selected.isNotEmpty(),
        onClose = onClose,
        save = {
            createAdvance(buildJsonObject {
                putJsonArray("student_ids") { selected.forEach { add(it) } }
                put("total", amount ?: 0.0)
                put("description", description.trim())
            })
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField(stringResource(R.string.amount_per_person_usd), total, { total = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
            FormField(stringResource(R.string.what_is_it_for), description, { description = it }, imeAction = ImeAction.Done)
        }
        Text(
            if (isDirector) stringResource(R.string.recorded_as_accepted) else stringResource(R.string.a_director_has_to_accept_it),
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PeoplePicker(stringResource(R.string.who_receives_it), members.map { it.id to it.name }, selected, allLabel = stringResource(R.string.select_everyone), noneLabel = stringResource(R.string.select_none))
    }
}
