package software.facts.app.feature.dashboard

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

@Composable
fun DashboardScreen() {
    Screen("Dashboard") { padding ->
        Loadable("dashboard", { dashboard() }, Modifier.padding(padding)) { data, _ -> Content(data) }
    }
}

@Composable
private fun Content(data: Dashboard) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text(
            data.program.title,
            Modifier.padding(start = 20.dp, top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Program total", Format.money(data.total), "${data.members} members", Modifier.weight(1f))
                StatTile("Today", Format.money(data.todayTotal), todayCaption(data), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Average per day", Format.money(data.avgPerDay), "${data.activeDays} active days", Modifier.weight(1f))
                StatTile("Projected", Format.money(data.projected), "${data.program.duration}-day program", Modifier.weight(1f))
            }
        }

        if (data.pendingReports > 0) {
            Section(footer = "Review them from the Reports tab.") {
                SectionRow {
                    Icon(Icons.Default.PendingActions, contentDescription = null, tint = StatusColors.pending)
                    Text("${data.pendingReports} reports awaiting review", color = StatusColors.pending)
                }
            }
        }

        if (data.dailySeries.size > 1) {
            Section("Donations per day") {
                BarChart(
                    data.dailySeries.map { Bar(Format.shortDay(it.date), it.value) },
                    description = "Bar chart of donations per day, ${data.dailySeries.size} days",
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        if (data.topLeaders.isNotEmpty()) {
            Section("Top vans") {
                data.topLeaders.forEachIndexed { index, leader ->
                    if (index > 0) RowDivider()
                    LabeledRow(leader.name, Format.money(leader.value))
                }
            }
        }

        if (data.methodMix.isNotEmpty()) {
            Section("Payment methods") {
                data.methodMix.forEachIndexed { index, mix ->
                    if (index > 0) RowDivider()
                    val share = (mix.value / data.total.coerceAtLeast(1.0) * 100).roundToInt()
                    LabeledRow(mix.label, "${Format.money(mix.value)} · $share%")
                }
            }
        }
    }
}

private fun todayCaption(data: Dashboard): String {
    val reports = "${data.reportsToday} reports"
    // Before anyone reports, "-100% vs yesterday" is noise, not news.
    val delta = data.todayDeltaPct?.takeIf { data.reportsToday > 0 } ?: return reports
    return "$reports · ${if (delta >= 0) "+" else ""}$delta% vs yesterday"
}
