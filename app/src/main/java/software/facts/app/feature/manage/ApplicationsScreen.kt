package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.core.Application
import software.facts.app.core.Format
import software.facts.app.ui.ActionRow
import software.facts.app.ui.ErrorText
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.relativeTime

private val filters = listOf("pending" to R.string.pending, "approved" to R.string.approved, "rejected" to R.string.denied)

/** People who applied through the public form on the website. */
@Composable
fun ApplicationsScreen(changed: Boolean, onReloaded: () -> Unit, onOpen: (Application) -> Unit, onBack: () -> Unit) {
    var status by rememberSaveable { mutableStateOf("pending") }

    Screen(stringResource(R.string.applications), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                filters.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = status == value,
                        onClick = { status = value },
                        shape = SegmentedButtonDefaults.itemShape(index, filters.size),
                    ) { Text(stringResource(label)) }
                }
            }

            // Each filter is its own load.
            Loadable("applications-$status", { applications(status) }) { data, reload ->
                LaunchedEffect(changed) {
                    if (changed) {
                        onReloaded()
                        reload()
                    }
                }

                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    Section {
                        if (data.applications.isEmpty()) {
                            SectionRow {
                                Text(stringResource(R.string.no_applications_here), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        data.applications.forEachIndexed { index, application ->
                            if (index > 0) RowDivider()
                            SectionRow(onClick = { onOpen(application) }) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(application.name)
                                    Text(
                                        listOfNotNull(application.program, relativeTime(application.appliedAt)).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (data.total > data.applications.size) {
                        Text(
                            stringResource(R.string.showing_the_latest_of_older_ones, data.applications.size, data.total),
                            Modifier.padding(horizontal = 20.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Label → API key, in reading order. Only answered questions are shown. */
private val sections = listOf(
    R.string.contact to listOf(R.string.email to "email", R.string.cell_phone to "phone", R.string.home_phone to "home_phone", R.string.address to "address", R.string.emergency_contact to "emergency_contact"),
    R.string.about to listOf(
        R.string.applying_to to "program", R.string.available_from to "available_date", R.string.birthdate to "birthdate", R.string.marital_status to "marital_status",
        R.string.school to "school", R.string.degree to "school_degree", R.string.english to "english_level", R.string.spanish to "spanish_level", R.string.baptized to "baptized",
    ),
    R.string.canvassing to listOf(R.string.canvassed_before to "canvassed_before", R.string.where to "previous_canvass", R.string.why to "why_canvass", R.string.referred_by to "referral"),
    R.string.health to listOf(
        R.string.has_health_insurance to "has_health_insurance", R.string.medical_conditions to "medical_conditions", R.string.medication to "medication",
        R.string.food_allergies to "food_allergies", R.string.medicine_allergies to "medicine_allergies",
    ),
)

@Composable
fun ApplicationDetailScreen(applicationId: Int, onDecided: () -> Unit, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    val untitled = stringResource(R.string.application)
    var title by remember { mutableStateOf(untitled) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun decide(action: String) {
        working = true
        scope.launch {
            try {
                api.call { decideApplication(applicationId, action) }
                onDecided()
                onBack()
            } catch (e: ApiException) {
                error = e.message
                working = false
            }
        }
    }

    Screen(title, onBack = onBack) { padding ->
        Loadable("application-$applicationId", { application(applicationId) }, Modifier.padding(padding)) { detail, _ ->
            LaunchedEffect(detail) { detail.text("name")?.let { title = it } }
            val yes = stringResource(R.string.yes)
            val no = stringResource(R.string.no)

            SelectionContainer {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    sections.forEach { (name, rows) ->
                        val filled = rows.mapNotNull { (label, key) -> detail.text(key, yes, no)?.let { label to it } }
                        if (filled.isNotEmpty()) {
                            Section(stringResource(name)) {
                                filled.forEachIndexed { index, (label, value) ->
                                    if (index > 0) RowDivider()
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(value)
                                    }
                                }
                            }
                        }
                    }

                    if (detail.text("status") == "pending") {
                        Section(footer = stringResource(R.string.the_applicant_gets_an_email_with)) {
                            ActionRow(stringResource(R.string.approve), enabled = !working) { decide("approve") }
                            RowDivider()
                            ActionRow(stringResource(R.string.deny), enabled = !working, color = MaterialTheme.colorScheme.error) { decide("deny") }
                        }
                        ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}
