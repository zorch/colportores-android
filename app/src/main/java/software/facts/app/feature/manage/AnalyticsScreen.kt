package software.facts.app.feature.manage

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
    Screen("Analytics", onBack = onBack) { padding ->
        Loadable("analytics", { analytics() }, Modifier.padding(padding)) { data, _ ->
            if (data.weekly.isEmpty() && data.topStudents.isEmpty()) {
                EmptyState(Icons.Default.BarChart, "Nothing to chart yet", "Charts appear once students file reports.")
                return@Loadable
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                if (data.weekly.isNotEmpty()) {
                    Section("Donations per week") {
                        BarChart(
                            // `label` is the first day of each week.
                            data.weekly.map { Bar(Format.shortDay(it.label), it.value) },
                            description = "Bar chart of donations per week, ${data.weekly.size} weeks",
                            modifier = Modifier.padding(16.dp),
                            labelStride = ceil(data.weekly.size / 5.0).toInt().coerceAtLeast(1),
                        )
                    }
                }
                Bars("Top canvassers", data.topStudents, money = true)
                Bars("Programs in ${data.year}", data.programs, money = true)
                Bars("Books delivered", data.booksDelivered, money = false)
                Bars("Spending by category", data.spending, money = true)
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
