package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.ApiException
import software.facts.app.core.Format
import software.facts.app.core.ProgramOptions
import software.facts.app.feature.today.parseAmount
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ChoiceRow
import software.facts.app.ui.DateRow
import software.facts.app.ui.ErrorText
import software.facts.app.ui.FormField
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm
import software.facts.app.ui.SwitchRow
import java.math.BigDecimal
import java.time.LocalDate

/** The current program's switches. Directors edit; leaders see the same screen read-only. */
@Composable
fun ProgramSettingsScreen(isDirector: Boolean, session: SessionViewModel, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var editingRate by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        stringResource(R.string.program),
        onBack = onBack,
        actions = {
            if (isDirector) IconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_program)) }
        },
    ) { padding ->
        Loadable("program", { program().program }, Modifier.padding(padding)) { program, reload ->
            // Every switch writes straight to the server. The screen always shows the server's value,
            // so a failed save snaps back on its own once the reload lands.
            fun save(body: JsonObject) {
                saving = true
                scope.launch {
                    try {
                        api.call { updateProgram(body) }
                        error = null
                        session.reloadUser() // the rest of the app reads status from the user's current program
                    } catch (e: ApiException) {
                        error = e.message
                    }
                    reload()
                    saving = false
                }
            }

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Section {
                    LabeledRow(stringResource(R.string.name), program.name ?: "—")
                    RowDivider()
                    LabeledRow(stringResource(R.string.cycle), listOfNotNull(program.cycle, "${program.year}").joinToString(" · "))
                    RowDivider()
                    LabeledRow(stringResource(R.string.city), program.city ?: "—")
                    RowDivider()
                    LabeledRow(stringResource(R.string.starts), program.firstDay?.let(Format::day) ?: "—")
                    RowDivider()
                    LabeledRow(stringResource(R.string.duration), stringResource(R.string.days, program.duration))
                    RowDivider()
                    LabeledRow(stringResource(R.string.members_2), "${program.members}")
                }

                Section(footer = stringResource(R.string.closing_a_program_stops_new_reports)) {
                    SwitchRow(stringResource(R.string.program_is_open), !program.isFinished, isDirector && !saving) {
                        save(buildJsonObject { put("status", if (it) "active" else "finished") })
                    }
                }

                Section {
                    SwitchRow(stringResource(R.string.students_can_see_their_scholarship), program.showStudentScholarships, isDirector && !saving) {
                        save(buildJsonObject { put("show_student_scholarships", it) })
                    }
                    RowDivider()
                    SwitchRow(stringResource(R.string.stamp_on_reports), program.stamp, isDirector && !saving) { save(buildJsonObject { put("stamp", it) }) }
                    RowDivider()
                    val rate = program.studentHourlyRate
                    if (isDirector) {
                        LabeledRow(stringResource(R.string.student_hourly_rate), rate?.let(Format::money) ?: stringResource(R.string.set)) { editingRate = true }
                    } else {
                        LabeledRow(stringResource(R.string.student_hourly_rate), rate?.let(Format::money) ?: "—")
                    }
                }
                ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }

            if (editingRate) {
                HourlyRateDialog(program.studentHourlyRate, onDismiss = { editingRate = false }) { rate ->
                    editingRate = false
                    save(JsonObject(mapOf("student_hourly_rate" to (rate?.let(::JsonPrimitive) ?: JsonNull))))
                }
            }
        }
    }

    if (creating) NewProgramForm(session) { creating = false }
}

@Composable
private fun HourlyRateDialog(rate: Double?, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var draft by remember { mutableStateOf(rate?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.student_hourly_rate)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text(stringResource(R.string.usd_per_hour)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = parseAmount(draft) != null, onClick = { onSave(if (draft.isBlank()) null else parseAmount(draft)) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NewProgramForm(session: SessionViewModel, onClose: () -> Unit) {
    val api = LocalContainer.current.api
    val options by produceState<ProgramOptions?>(null) { value = runCatching { api.call { programOptions() } }.getOrNull() }
    var name by remember { mutableStateOf("") }
    var cycleId by remember { mutableStateOf<Int?>(null) }
    var cityId by remember { mutableStateOf<Int?>(null) }
    var firstDay by remember { mutableStateOf(LocalDate.now()) }
    var duration by remember { mutableIntStateOf(60) }

    SubmitForm(
        title = stringResource(R.string.new_program),
        canSave = name.isNotBlank() && cycleId != null && cityId != null,
        onClose = { onClose() },
        save = {
            createProgram(buildJsonObject {
                put("name", name.trim())
                put("cycle_id", cycleId)
                put("conference_city_id", cityId)
                put("first_day", Format.apiDay(firstDay))
                put("duration", duration)
            })
            session.reloadUser() // the current program changed: every tab is rebuilt
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField(stringResource(R.string.name), name, { name = it }, capitalization = KeyboardCapitalization.Words)
        }
        val missing = options?.let { it.cycles.isEmpty() || it.cities.isEmpty() } == true
        Section(footer = stringResource(R.string.add_cycles_and_cities_for_your).takeIf { missing }) {
            ChoiceRow(stringResource(R.string.cycle), cycleId, options?.cycles.orEmpty().map { it.id to it.name }, placeholder = stringResource(R.string.choose)) { cycleId = it }
            RowDivider()
            ChoiceRow(stringResource(R.string.city), cityId, options?.cities.orEmpty().map { it.id to it.name }, placeholder = stringResource(R.string.choose)) { cityId = it }
        }
        Section(footer = stringResource(R.string.you_join_the_new_program_and)) {
            DateRow(stringResource(R.string.first_day), firstDay, allowFuture = true) { firstDay = it }
            RowDivider()
            SectionRow(verticalPadding = 8.dp) {
                Text(stringResource(R.string.duration_days, duration), Modifier.weight(1f))
                FilledTonalIconButton(onClick = { duration -= 1 }, enabled = duration > 1) { Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.one_day_less)) }
                FilledTonalIconButton(onClick = { duration += 1 }, enabled = duration < 365) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.one_day_more)) }
            }
        }
    }
}
