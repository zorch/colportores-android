package software.facts.app.feature.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import software.facts.app.core.Format
import software.facts.app.core.ScholarshipRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatTile
import java.math.BigDecimal

/**
 * What each student takes home. Every number comes from the server (the same calculator as the
 * web's Scholarships page): this screen only displays them and never recalculates anything.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScholarshipsScreen(onBack: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var showing by remember { mutableStateOf<ScholarshipRow?>(null) }

    Screen("Scholarships & pay", onBack = onBack) { padding ->
        Loadable("scholarships", { scholarships() }, Modifier.padding(padding)) { report, _ ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Gross pay", Format.money(report.totals.grossPay), "${report.rows.size} people", Modifier.weight(1f))
                    StatTile(
                        "Net after deductions",
                        Format.money(report.totals.netPay),
                        "−${Format.money(report.totals.deductions)} deductions",
                        Modifier.weight(1f),
                    )
                }
                if (report.hourlyRate > 0) {
                    Text(
                        "Hourly rate for this program: ${Format.money(report.hourlyRate)}",
                        Modifier.padding(horizontal = 20.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SearchField(search, { search = it }, "Search students")
                Section {
                    report.rows.filter { matches(search, it.name) }.forEachIndexed { index, row ->
                        if (index > 0) RowDivider()
                        SectionRow(onClick = { showing = row }) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(row.name)
                                Text(
                                    "Gross ${Format.money(row.grossPay)} · deductions ${Format.money(row.deductions)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(Format.money(row.netPay), fontWeight = FontWeight.SemiBold, color = amountColor(row.netPay))
                        }
                    }
                }
            }
        }
    }

    showing?.let { row ->
        ModalBottomSheet(onDismissRequest = { showing = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                Text(
                    row.name,
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Section { PayBreakdown(row) }
            }
        }
    }
}

@Composable
private fun amountColor(value: Double): Color = if (value < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

/** The lines of one person's pay, as the server sent them. Deductions are shown as negative amounts. */
@Composable
fun PayBreakdown(row: ScholarshipRow) {
    val lines = buildList {
        add(Triple("50% of donations", Format.money(row.donationsHalf), row.donationsHalf))
        if (row.leadership != 0.0) add(Triple("Leadership scholarship", Format.money(row.leadership), row.leadership))
        if (row.leadershipBonus != 0.0) add(Triple("Leader bonus", Format.money(row.leadershipBonus), row.leadershipBonus))
        add(Triple("Gross pay*", Format.money(row.grossPay), row.grossPay))
        row.workedHours?.let { hours ->
            val shown = BigDecimal.valueOf(hours).stripTrailingZeros().toPlainString()
            add(Triple("Hours worked", "$shown h · ${Format.money(row.workedPay)}", 0.0))
            add(Triple("Bonus over hourly pay", Format.money(row.monthBonus), row.monthBonus))
        }
        if (row.flight != 0.0) add(Triple("Airfare advance", Format.money(-row.flight), -row.flight))
        if (row.themePark != 0.0) add(Triple("Theme park", Format.money(-row.themePark), -row.themePark))
        if (row.advances != 0.0) add(Triple("Advances", Format.money(-row.advances), -row.advances))
        if (row.deductions != 0.0) add(Triple("Total deductions", Format.money(-row.deductions), -row.deductions))
        add(Triple("Net pay*", Format.money(row.netPay), row.netPay))
    }

    lines.forEachIndexed { index, (label, text, value) ->
        if (index > 0) RowDivider()
        val bold = label.endsWith("*")
        SectionRow {
            Text(label.removeSuffix("*"), Modifier.weight(1f), fontWeight = if (bold) FontWeight.SemiBold else null)
            Text(text, fontWeight = if (bold) FontWeight.SemiBold else null, color = amountColor(value))
        }
    }
}
