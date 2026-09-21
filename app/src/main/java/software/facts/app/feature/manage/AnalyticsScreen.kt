package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import software.facts.app.core.Analytics
import software.facts.app.core.Format
import software.facts.app.ui.Bar
import software.facts.app.ui.BarChart
import software.facts.app.ui.EmptyState
import software.facts.app.ui.Loadable
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import kotlin.math.ceil

/** The web's /panel, as native charts. */
@Composable
fun AnalyticsScreen(onBack: () -> Unit) {
    Screen(stringResource(R.string.analytics), onBack = onBack) { padding ->
        Loadable("analytics", { analytics() }, Modifier.padding(padding)) { data, _ ->
            if (data.weekly.isEmpty() && data.topStudents.isEmpty()) {
                EmptyState(Icons.Default.BarChart, stringResource(R.string.nothing_to_chart_yet), stringResource(R.string.charts_appear_once_students_file_reports))
                return@Loadable
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                if (data.weekly.isNotEmpty()) {
                    Section(stringResource(R.string.donations_per_week)) {
                        BarChart(
                            // `label` is the first day of each week.
                            data.weekly.map { Bar(Format.shortDay(it.label), it.value) },
                            description = stringResource(R.string.bar_chart_of_donations_per_week, data.weekly.size),
                            modifier = Modifier.padding(16.dp),
                            labelStride = ceil(data.weekly.size / 5.0).toInt().coerceAtLeast(1),
                        )
                    }
                }
                Bars(stringResource(R.string.top_canvassers), data.topStudents, money = true)
                Bars(stringResource(R.string.programs_in, data.year), data.programs, money = true)
                Bars(stringResource(R.string.books_delivered), data.booksDelivered, money = false)
                Bars(stringResource(R.string.spending_by_category), data.spending, money = true)
            }
        }
    }
}

/** Horizontal bars read better than a pie on a phone: every label and amount stays legible. */
@Composable
private fun Bars(title: String, slices: List<Analytics.Slice>, money: Boolean) {
    if (slices.isEmpty()) return
    val top = slices.maxOf { it.value }.coerceAtLeast(1.0)

    Section(title) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            slices.take(10).forEach { slice ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text(slice.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (money) Format.money(slice.value) else "%,.0f".format(slice.value),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)) {
                        Box(
                            Modifier.fillMaxWidth((slice.value / top).toFloat().coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                }
            }
        }
    }
}
