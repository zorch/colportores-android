package software.facts.app.feature.dashboard

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import software.facts.app.core.Dashboard
import software.facts.app.core.Format
import software.facts.app.ui.Bar
import software.facts.app.ui.BarChart
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatTile
import software.facts.app.ui.StatusColors
import kotlin.math.roundToInt
import software.facts.app.ui.displayTitle
import software.facts.app.ui.paymentMethodLabel

@Composable
fun DashboardScreen() {
    Screen(stringResource(R.string.dashboard)) { padding ->
        Loadable("dashboard", { dashboard() }, Modifier.padding(padding)) { data, _ -> Content(data) }
    }
}

@Composable
private fun Content(data: Dashboard) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text(
            data.program.displayTitle(),
            Modifier.padding(start = 20.dp, top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(stringResource(R.string.program_total), Format.money(data.total), stringResource(R.string.members, data.members), Modifier.weight(1f))
                StatTile(stringResource(R.string.today), Format.money(data.todayTotal), todayCaption(data), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(stringResource(R.string.average_per_day), Format.money(data.avgPerDay), stringResource(R.string.active_days, data.activeDays), Modifier.weight(1f))
                StatTile(stringResource(R.string.projected), Format.money(data.projected), stringResource(R.string.day_program, data.program.duration), Modifier.weight(1f))
            }
        }

        if (data.pendingReports > 0) {
            Section(footer = stringResource(R.string.review_them_from_the_reports_tab)) {
                SectionRow {
                    Icon(Icons.Default.PendingActions, contentDescription = null, tint = StatusColors.pending)
                    Text(stringResource(R.string.reports_awaiting_review, data.pendingReports), color = StatusColors.pending)
                }
            }
        }

        if (data.dailySeries.size > 1) {
            Section(stringResource(R.string.donations_per_day)) {
                BarChart(
                    data.dailySeries.map { Bar(Format.shortDay(it.date), it.value) },
                    description = stringResource(R.string.bar_chart_of_donations_per_day, data.dailySeries.size),
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        if (data.topLeaders.isNotEmpty()) {
            Section(stringResource(R.string.top_vans)) {
                data.topLeaders.forEachIndexed { index, leader ->
                    if (index > 0) RowDivider()
                    LabeledRow(leader.name, Format.money(leader.value))
                }
            }
        }

        if (data.methodMix.isNotEmpty()) {
            Section(stringResource(R.string.payment_methods)) {
                data.methodMix.forEachIndexed { index, mix ->
                    if (index > 0) RowDivider()
                    val share = (mix.value / data.total.coerceAtLeast(1.0) * 100).roundToInt()
                    LabeledRow(paymentMethodLabel(mix.method), "${Format.money(mix.value)} · $share%")
                }
            }
        }
    }
}

@Composable
private fun todayCaption(data: Dashboard): String {
    val reports = stringResource(R.string.reports_2, data.reportsToday)
    // Before anyone reports, "-100% vs yesterday" is noise, not news.
    val delta = data.todayDeltaPct?.takeIf { data.reportsToday > 0 } ?: return reports
    val signed = (if (delta >= 0) "+" else "") + delta
    return stringResource(R.string.vs_yesterday, reports, signed)
}
