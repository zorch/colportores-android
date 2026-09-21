package software.facts.app.feature.account

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import software.facts.app.core.AgendaEvent
import software.facts.app.core.ApiException
import software.facts.app.core.Member
import software.facts.app.ui.ConfirmDialog
import software.facts.app.ui.DateRow
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FormField
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.MessageDialog
import software.facts.app.ui.PeoplePicker
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm
import software.facts.app.ui.TimeRow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val dayTitle get() = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
private val clock get() = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val shortDay get() = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

/** "9:00 AM – 10:30 AM", with the end date only when the event spills into another day. */
internal fun timeRange(start: LocalDateTime, end: LocalDateTime): String {
    val ending = if (start.toLocalDate() == end.toLocalDate()) end.format(clock) else "${end.format(shortDay)}, ${end.format(clock)}"
    return "${start.format(clock)} – $ending"
}

/** Personal agenda for the next two months. Managers can put an event on their team's calendars too. */
@Composable
fun CalendarScreen(canInvite: Boolean, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<AgendaEvent?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        stringResource(R.string.calendar),
        onBack = onBack,
        actions = { IconButton(onClick = { adding = true }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_event)) } },
    ) { padding ->
        Loadable("calendar", { calendar().events }, Modifier.padding(padding)) { events, reload ->
            if (events.isEmpty()) {
                EmptyState(Icons.Default.CalendarMonth, stringResource(R.string.nothing_scheduled), stringResource(R.string.events_for_the_next_60_days))
            } else {
                val days = events.groupBy { it.startsAt?.toLocalDate() ?: LocalDate.now() }.toSortedMap()
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    days.forEach { (day, dayEvents) ->
                        Section(day.format(dayTitle)) {
                            dayEvents.forEachIndexed { index, event ->
                                if (index > 0) RowDivider()
                                SectionRow(verticalPadding = 8.dp) {
                                    Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(event.title)
                                        val start = event.startsAt
                                        val end = event.endsAt
                                        if (start != null && end != null) {
                                            Text(
                                                timeRange(start, end),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (event.mine) {
                                        IconButton(onClick = { deleting = event }) {
                                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete, event.title), tint = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        Icon(
                                            Icons.Default.Group,
                                            contentDescription = stringResource(R.string.added_by_someone_else),
                                            Modifier.padding(end = 12.dp).size(18.dp),
                                            tint = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (adding) {
                NewEventForm(canInvite) { saved ->
                    adding = false
                    if (saved) reload()
                }
            }

            deleting?.let { event ->
                ConfirmDialog(
                    title = stringResource(R.string.delete_2, event.title),
                    text = stringResource(R.string.it_is_also_removed_from_the).takeIf { canInvite },
                    confirm = stringResource(R.string.delete_3),
                    onDismiss = { deleting = null },
                    onConfirm = {
                        deleting = null
                        scope.launch {
                            try {
                                api.call { deleteEvent(event.id) }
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

    MessageDialog(stringResource(R.string.couldnt_delete_the_event), error) { error = null }
}

@Composable
private fun NewEventForm(canInvite: Boolean, onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val members by produceState(emptyList<Member>()) {
        if (canInvite) value = runCatching { api.call { members() }.members }.getOrDefault(emptyList())
    }
    val invited = remember { mutableStateListOf<Int>() }
    var title by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1)) }
    var end by remember { mutableStateOf(start.plusHours(1)) }

    fun moveStart(value: LocalDateTime) {
        start = value
        if (!end.isAfter(value)) end = value.plusHours(1)
    }

    SubmitForm(
        title = stringResource(R.string.new_event),
        canSave = title.isNotBlank() && end.isAfter(start),
        onClose = onClose,
        save = {
            createEvent(buildJsonObject {
                put("title", title.trim())
                put("start", AgendaEvent.apiString(start))
                put("end", AgendaEvent.apiString(end))
                if (canInvite && invited.isNotEmpty()) putJsonArray("attendee_ids") { invited.forEach { add(it) } }
            })
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) { FormField(stringResource(R.string.title), title, { title = it }, imeAction = ImeAction.Done) }
        Section(stringResource(R.string.starts)) {
            DateRow(stringResource(R.string.date), start.toLocalDate(), allowFuture = true) { moveStart(LocalDateTime.of(it, start.toLocalTime())) }
            RowDivider()
            TimeRow(stringResource(R.string.time), start.toLocalTime()) { moveStart(LocalDateTime.of(start.toLocalDate(), it)) }
        }
        Section(stringResource(R.string.ends), footer = stringResource(R.string.the_end_has_to_be_after).takeIf { !end.isAfter(start) }) {
            DateRow(stringResource(R.string.date), end.toLocalDate(), allowFuture = true) { end = LocalDateTime.of(it, end.toLocalTime()) }
            RowDivider()
            TimeRow(stringResource(R.string.time), end.toLocalTime()) { end = LocalDateTime.of(end.toLocalDate(), it) }
        }
        if (canInvite && members.isNotEmpty()) {
            PeoplePicker(
                stringResource(R.string.also_add_to_the_calendar_of),
                members.map { it.id to it.name },
                invited,
                allLabel = stringResource(R.string.everyone_in_the_program),
                noneLabel = stringResource(R.string.only_me),
            )
        }
    }
}
