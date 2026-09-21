package software.facts.app.feature.manage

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

private val filters = listOf("pending" to "Pending", "approved" to "Approved", "rejected" to "Denied")

/** People who applied through the public form on the website. */
@Composable
fun ApplicationsScreen(changed: Boolean, onReloaded: () -> Unit, onOpen: (Application) -> Unit, onBack: () -> Unit) {
    var status by rememberSaveable { mutableStateOf("pending") }

    Screen("Applications", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                filters.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = status == value,
                        onClick = { status = value },
                        shape = SegmentedButtonDefaults.itemShape(index, filters.size),
                    ) { Text(label) }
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
                                Text(
                                    "No ${filters.first { it.first == status }.second.lowercase()} applications.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        data.applications.forEachIndexed { index, application ->
                            if (index > 0) RowDivider()
                            SectionRow(onClick = { onOpen(application) }) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(application.name)
                                    Text(
                                        listOfNotNull(application.program, Format.relative(application.appliedAt)).joinToString(" · "),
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
                            "Showing the latest ${data.applications.size} of ${data.total}. Older ones are on the web.",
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
    "Contact" to listOf("Email" to "email", "Cell phone" to "phone", "Home phone" to "home_phone", "Address" to "address", "Emergency contact" to "emergency_contact"),
    "About" to listOf(
        "Applying to" to "program", "Available from" to "available_date", "Birthdate" to "birthdate", "Marital status" to "marital_status",
        "School" to "school", "Degree" to "school_degree", "English" to "english_level", "Spanish" to "spanish_level", "Baptized" to "baptized",
    ),
    "Canvassing" to listOf("Canvassed before" to "canvassed_before", "Where" to "previous_canvass", "Why" to "why_canvass", "Referred by" to "referral"),
    "Health" to listOf(
        "Has health insurance" to "has_health_insurance", "Medical conditions" to "medical_conditions", "Medication" to "medication",
        "Food allergies" to "food_allergies", "Medicine allergies" to "medicine_allergies",
    ),
)

@Composable
fun ApplicationDetailScreen(applicationId: Int, onDecided: () -> Unit, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("Application") }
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

            SelectionContainer {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    sections.forEach { (name, rows) ->
                        val filled = rows.mapNotNull { (label, key) -> detail.text(key)?.let { label to it } }
                        if (filled.isNotEmpty()) {
                            Section(name) {
                                filled.forEachIndexed { index, (label, value) ->
                                    if (index > 0) RowDivider()
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(value)
                                    }
                                }
                            }
                        }
                    }

                    if (detail.text("status") == "pending") {
                        Section(footer = "The applicant gets an email with your decision.") {
                            ActionRow("Approve", enabled = !working) { decide("approve") }
                            RowDivider()
                            ActionRow("Deny", enabled = !working, color = MaterialTheme.colorScheme.error) { decide("deny") }
                        }
                        ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}
