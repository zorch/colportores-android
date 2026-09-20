package software.facts.app.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import software.facts.app.core.Daily
import software.facts.app.core.Format
import software.facts.app.core.Home
import software.facts.app.ui.ActionRow
import software.facts.app.ui.DailyRow
import software.facts.app.ui.EmptyState
import software.facts.app.ui.Loadable
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatTile

/** The student's day: totals so far, today's report, books taken out. */
@Composable
fun TodayScreen() {
    var editing by remember { mutableStateOf<DailyFormMode?>(null) }
    var addingBooksTo by remember { mutableStateOf<Daily?>(null) }

    Screen("Today") { padding ->
        Loadable("home", { home() }, Modifier.padding(padding)) { home, reload ->
            Content(home, onEdit = { editing = it }, onAddBooks = { addingBooksTo = it })

            editing?.let { mode ->
                DailyForm(mode, home.leaders) { saved ->
                    editing = null
                    if (saved) reload()
                }
            }
            addingBooksTo?.let { daily ->
                BooksForm(daily, home.books) { saved ->
                    addingBooksTo = null
                    if (saved) reload()
                }
            }
        }
    }
}

@Composable
private fun Content(home: Home, onEdit: (DailyFormMode) -> Unit, onAddBooks: (Daily) -> Unit) {
    val program = home.program
    val mine = home.mine
    if (program == null || mine == null) {
        EmptyState(
            Icons.Default.Groups,
            "No program yet",
            "Your director hasn't assigned you to a program. Pull down to refresh once they do.",
        )
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            program.title,
            Modifier.padding(start = 20.dp, top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("My total", Format.money(mine.total), "${mine.reports} reports", Modifier.weight(1f))
            StatTile(
                "Accepted",
                Format.money(mine.acceptedTotal),
                if (mine.pending > 0) "${mine.pending} awaiting review" else "",
                Modifier.weight(1f),
            )
        }

        Section(Format.day(home.today)) {
            val today = mine.todayReport
            when {
                program.isFinished -> SectionRow {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("This program is finished. Nothing else can be registered.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                today != null -> {
                    DailyRow(today)
                    RowDivider()
                    ActionRow("Edit today's report") { onEdit(DailyFormMode.Edit(today)) }
                    RowDivider()
                    ActionRow("Add books delivered", enabled = home.books.isNotEmpty()) { onAddBooks(today) }
                }
                else -> SectionRow(onClick = { onEdit(DailyFormMode.Create(home.today)) }) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Report today's donations", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (home.events.isNotEmpty()) {
            Section("Upcoming") {
                home.events.forEachIndexed { index, event ->
                    if (index > 0) RowDivider()
                    SectionRow {
                        Column {
                            Text(event.title)
                            Text(
                                event.start.replace("T", " · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
