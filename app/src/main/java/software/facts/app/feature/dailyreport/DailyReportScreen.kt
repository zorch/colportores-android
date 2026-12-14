package software.facts.app.feature.dailyreport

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import software.facts.app.core.DailyReport
import software.facts.app.core.DailyStatus
import software.facts.app.core.Format
import software.facts.app.ui.DateRow
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatusBadge
import java.time.LocalDate

/** One day's donations grouped by van, plus the director's review queue. */
@Composable
fun DailyReportScreen(onOpenPending: () -> Unit, onOpenMyDay: () -> Unit) {
    var day by rememberSaveable { mutableStateOf(Format.apiDay(LocalDate.now())) }

    Screen(stringResource(R.string.daily_report), actions = {
        // Directors and leaders sell too: their own report, same screen as a student's.
        TextButton(onClick = onOpenMyDay) { Text(stringResource(R.string.my_day)) }
        TextButton(onClick = onOpenPending) { Text(stringResource(R.string.pending)) }
    }) { padding ->
        // A new day is a new load.
        Loadable("daily-report-$day", { dailyReport(day) }, Modifier.padding(padding)) { report, _ ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Section {
                    DateRow(stringResource(R.string.day), Format.date(day) ?: LocalDate.now()) { day = Format.apiDay(it) }
                    RowDivider()
                    LabeledRow(stringResource(R.string.total), Format.money(report.total))
                    RowDivider()
                    LabeledRow(stringResource(R.string.students_reporting), "${report.studentsReporting}")
                }

                if (report.groups.isEmpty()) {
                    Section { SectionRow { Text(stringResource(R.string.no_reports_for_this_day), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                }
                report.groups.forEach { group -> Group(group) }
            }
        }
    }
}

@Composable
private fun Group(group: DailyReport.Group) {
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
            val style = MaterialTheme.typography.labelLarge
            Text(group.leader, Modifier.weight(1f), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Format.money(group.total), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Section {
            group.rows.forEachIndexed { index, row ->
                if (index > 0) RowDivider()
                SectionRow {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(row.student)
                        if (row.minimum > 0) {
                            Text(
                                stringResource(R.string.minimum, Format.money(row.minimum)),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (row.total < row.minimum) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(Format.money(row.total))
                        if (row.status != DailyStatus.ACCEPTED) StatusBadge(row.status)
                    }
                }
            }
        }
    }
}
