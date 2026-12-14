package software.facts.app.feature.today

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
import software.facts.app.ui.displayTitle

/**
 * The student's day: totals so far, today's report, books taken out.
 * Directors and leaders report their own donations too: they reach it as "My day",
 * pushed from the Reports tab (with [onBack] and [onOpenMyReports]), like iOS.
 */
@Composable
fun TodayScreen(onBack: (() -> Unit)? = null, onOpenMyReports: (() -> Unit)? = null) {
    var editing by remember { mutableStateOf<DailyFormMode?>(null) }
    var addingBooksTo by remember { mutableStateOf<Daily?>(null) }

    Screen(stringResource(if (onBack != null) R.string.my_day else R.string.today), onBack = onBack) { padding ->
        Loadable("home", { home() }, Modifier.padding(padding)) { home, reload ->
            Content(home, onEdit = { editing = it }, onAddBooks = { addingBooksTo = it }, onOpenMyReports = onOpenMyReports)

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
private fun Content(home: Home, onEdit: (DailyFormMode) -> Unit, onAddBooks: (Daily) -> Unit, onOpenMyReports: (() -> Unit)?) {
    val program = home.program
    val mine = home.mine
    if (program == null || mine == null) {
        EmptyState(
            Icons.Default.Groups,
            stringResource(R.string.no_program_yet),
            stringResource(R.string.your_director_hasnt_assigned_you_to),
        )
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            program.displayTitle(),
            Modifier.padding(start = 20.dp, top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.my_total), Format.money(mine.total), stringResource(R.string.reports_2, mine.reports), Modifier.weight(1f))
            StatTile(
                stringResource(R.string.accepted),
                Format.money(mine.acceptedTotal),
                if (mine.pending > 0) stringResource(R.string.awaiting_review_2, mine.pending) else "",
                Modifier.weight(1f),
            )
        }

        Section(Format.day(home.today)) {
            val today = mine.todayReport
            when {
                program.isFinished -> SectionRow {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.this_program_is_finished_nothing_else), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                today != null -> {
                    DailyRow(today)
                    RowDivider()
                    ActionRow(stringResource(R.string.edit_todays_report)) { onEdit(DailyFormMode.Edit(today)) }
                    RowDivider()
                    ActionRow(stringResource(R.string.add_books_delivered), enabled = home.books.isNotEmpty()) { onAddBooks(today) }
                }
                else -> SectionRow(onClick = { onEdit(DailyFormMode.Create(home.today)) }) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.report_todays_donations), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (onOpenMyReports != null) {
            Section { ActionRow(stringResource(R.string.my_reports), onClick = onOpenMyReports) }
        }

        if (home.events.isNotEmpty()) {
            Section(stringResource(R.string.upcoming)) {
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
