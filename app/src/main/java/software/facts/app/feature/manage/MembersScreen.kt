package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import software.facts.app.core.ApiException
import software.facts.app.core.Format
import software.facts.app.core.Member
import software.facts.app.ui.ActionRow
import software.facts.app.ui.DailyRow
import software.facts.app.ui.EmptyMessage
import software.facts.app.ui.ErrorText
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm
import software.facts.app.ui.roleLabel
import software.facts.app.ui.relativeTime

/**
 * [changed] turns true when the detail screen removed or promoted someone; the list reloads and
 * calls [onReloaded] to lower the flag.
 */
@Composable
fun MembersScreen(changed: Boolean, onReloaded: () -> Unit, onOpen: (Member) -> Unit, onBack: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }

    Screen(
        stringResource(R.string.members_2),
        onBack = onBack,
        actions = { IconButton(onClick = { adding = true }) { Icon(Icons.Default.PersonAdd, contentDescription = stringResource(R.string.add_people)) } },
    ) { padding ->
        Loadable("members", { members().members }, Modifier.padding(padding)) { members, reload ->
            LaunchedEffect(changed) {
                if (changed) {
                    onReloaded()
                    reload()
                }
            }

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                SearchField(search, { search = it }, stringResource(R.string.search_members))
                listOf("director" to R.string.directors_count, "leader" to R.string.leaders_count, "student" to R.string.students_count).forEach { (role, heading) ->
                    val group = members.filter { it.role == role && matches(search, it.name, it.email) }
                    if (group.isNotEmpty()) {
                        Section(stringResource(heading, group.size)) {
                            group.forEachIndexed { index, member ->
                                if (index > 0) RowDivider()
                                MemberRow(member) { onOpen(member) }
                            }
                        }
                    }
                }
            }

            if (adding) {
                AddPeopleForm { saved ->
                    adding = false
                    if (saved) reload()
                }
            }
        }
    }
}

@Composable
private fun MemberRow(member: Member, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    SectionRow(onClick = onClick) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(member.name)
            Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val total = member.total ?: 0.0
        if (total > 0) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(Format.money(total))
                Text(
                    stringResource(R.string.reports_2, member.reports ?: 0),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

/** People already in the conference who are not in this program yet. */
@Composable
private fun AddPeopleForm(onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val selected = remember { mutableStateListOf<Int>() }
    val people by produceState<List<Member>?>(null) {
        value = try {
            api.call { memberCandidates() }.people
        } catch (e: ApiException) {
            emptyList()
        }
    }

    SubmitForm(
        title = if (selected.isEmpty()) stringResource(R.string.add_people) else stringResource(R.string.add, selected.size),
        canSave = selected.isNotEmpty(),
        onClose = onClose,
        save = { addMembers(buildJsonObject { putJsonArray("user_ids") { selected.forEach { add(it) } } }) },
    ) {
        val candidates = people
        when {
            candidates == null -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            candidates.isEmpty() -> EmptyMessage(
                Icons.Default.CheckCircle,
                stringResource(R.string.everyone_is_in),
                stringResource(R.string.all_the_people_in_your_conference),
            )
            else -> Section {
                candidates.forEachIndexed { index, person ->
                    if (index > 0) RowDivider()
                    val isSelected = person.id in selected
                    MemberRow(
                        person,
                        trailing = {
                            Text(roleLabel(person.role), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(
                                if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (isSelected) stringResource(R.string.selected) else stringResource(R.string.not_selected),
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            )
                        },
                    ) { if (isSelected) selected.remove(person.id) else selected.add(person.id) }
                }
            }
        }
    }
}

@Composable
fun MemberDetailScreen(memberId: Int, isDirector: Boolean, onChanged: () -> Unit, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val untitled = stringResource(R.string.member)
    var title by remember { mutableStateOf(untitled) }
    var confirmingRemoval by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun act(then: () -> Unit, work: suspend () -> Unit) {
        working = true
        error = null
        scope.launch {
            try {
                work()
                onChanged()
                then()
            } catch (e: ApiException) {
                error = e.message
            }
            working = false
        }
    }

    Screen(title, onBack = onBack) { padding ->
        Loadable("member-$memberId", { member(memberId) }, Modifier.padding(padding)) { detail, reload ->
            val member = detail.member
            LaunchedEffect(member.name) { title = member.name }

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Section {
                    LabeledRow(stringResource(R.string.role), roleLabel(member.role))
                    RowDivider()
                    LabeledRow(stringResource(R.string.email), member.email)
                    val phone = member.phone.orEmpty()
                    if (phone.isNotEmpty()) {
                        RowDivider()
                        // ACTION_DIAL opens the dialer with the number filled in: no CALL_PHONE permission needed.
                        LabeledRow(stringResource(R.string.phone), phone) {
                            val number = phone.filter { it.isDigit() || it == '+' }
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                        }
                    }
                    RowDivider()
                    LabeledRow(stringResource(R.string.donations), Format.money(member.total ?: 0.0))
                    RowDivider()
                    LabeledRow(
                        stringResource(R.string.location),
                        if (member.sharing) stringResource(R.string.sharing, relativeTime(member.lastSeenAt) ?: stringResource(R.string.no_fix_yet)) else stringResource(R.string.not_sharing),
                    )
                }

                detail.scholarship?.let { pay -> Section(stringResource(R.string.scholarship)) { PayBreakdown(pay) } }

                if (detail.dailies.isNotEmpty()) {
                    Section(stringResource(R.string.recent_reports)) {
                        detail.dailies.forEachIndexed { index, daily ->
                            if (index > 0) RowDivider()
                            DailyRow(daily)
                        }
                    }
                }

                Section {
                    if (isDirector && member.isStudent) {
                        ActionRow(stringResource(R.string.promote_to_leader), enabled = !working) { act(then = reload) { api.call { promoteMember(memberId) } } }
                        RowDivider()
                    }
                    ActionRow(stringResource(R.string.remove_from_program), enabled = !working, color = MaterialTheme.colorScheme.error) { confirmingRemoval = true }
                }
                ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
        }
    }

    if (confirmingRemoval) {
        AlertDialog(
            onDismissRequest = { confirmingRemoval = false },
            title = { Text(stringResource(R.string.remove_from_this_program, title)) },
            text = { Text(stringResource(R.string.their_reports_stay_in_the_program)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingRemoval = false
                    act(then = onBack) { api.call { removeMember(memberId) } }
                }) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmingRemoval = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
