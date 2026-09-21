package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.core.Daily
import software.facts.app.core.Format
import software.facts.app.core.PaymentMethod
import software.facts.app.feature.today.DailyForm
import software.facts.app.feature.today.DailyFormMode
import software.facts.app.ui.ConfirmDialog
import software.facts.app.ui.DailyRow
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.MessageDialog
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow

/** Every report of the program: totals by payment method and by van, then the list to fix or remove entries. */
@Composable
fun DonationsScreen(onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Daily?>(null) }
    var deleting by remember { mutableStateOf<Daily?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(stringResource(R.string.donations), onBack = onBack) { padding ->
        Loadable(
            key = "donations",
            // The edit form is the student's own; it needs the program's leaders, which come with /home.
            load = {
                coroutineScope {
                    val leaders = async { home().leaders }
                    val donations = async { donations() }
                    leaders.await() to donations.await()
                }
            },
            modifier = Modifier.padding(padding),
        ) { (leaders, data), reload ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                item {
                    Section {
                        SectionRow {
                            Text(stringResource(R.string.total), Modifier.weight(1f))
                            Text(Format.money(data.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        PaymentMethod.entries.filter { (data.methods[it.key] ?: 0.0) > 0 }.forEach { method ->
                            RowDivider()
                            LabeledRow(stringResource(method.labelRes), Format.money(data.methods[method.key] ?: 0.0))
                        }
                    }
                }
                if (data.byLeader.isNotEmpty()) {
                    item {
                        Section(stringResource(R.string.by_van)) {
                            data.byLeader.forEachIndexed { index, leader ->
                                if (index > 0) RowDivider()
                                LabeledRow(leader.name, stringResource(R.string.reports_3, Format.money(leader.total), leader.reports))
                            }
                        }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.reports),
                        Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(data.dailies, key = { it.id }) { daily ->
                    Surface(
                        onClick = { editing = daily },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column {
                            SectionRow(verticalPadding = 0.dp, modifier = Modifier.padding(top = 6.dp)) {
                                Text(daily.student?.name ?: stringResource(R.string.deleted_student), Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                IconButton(onClick = { deleting = daily }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.delete_the_report_of_on, daily.student?.name ?: stringResource(R.string.a_deleted_student), Format.day(daily.date)),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            DailyRow(daily, verticalPadding = 8.dp)
                        }
                    }
                }
                item {
                    Text(
                        if (data.hasMore) stringResource(R.string.showing_the_latest_older_reports_are, data.dailies.size) else stringResource(R.string.tap_a_report_to_correct_it),
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            editing?.let { daily ->
                DailyForm(DailyFormMode.Edit(daily), leaders) { saved ->
                    editing = null
                    if (saved) reload()
                }
            }

            deleting?.let { daily ->
                ConfirmDialog(
                    title = stringResource(R.string.delete_this_report),
                    text = "${daily.student?.name ?: stringResource(R.string.deleted_student)} · ${Format.day(daily.date)} · ${Format.money(daily.total)}",
                    confirm = stringResource(R.string.delete_3),
                    onDismiss = { deleting = null },
                    onConfirm = {
                        deleting = null
                        scope.launch {
                            try {
                                api.call { deleteDaily(daily.id) }
                            } catch (e: ApiException) {
                                error = e.message
                            }
                            reload()
                        }
                    },
                )
            }
        }
    }

    MessageDialog(stringResource(R.string.couldnt_delete), error) { error = null }
}
