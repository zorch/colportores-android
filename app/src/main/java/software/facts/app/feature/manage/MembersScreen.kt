package software.facts.app.feature.manage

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
import software.facts.app.ui.ErrorText
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm

/**
 * [changed] turns true when the detail screen removed or promoted someone; the list reloads and
 * calls [onReloaded] to lower the flag.
 */
@Composable
fun MembersScreen(changed: Boolean, onReloaded: () -> Unit, onOpen: (Member) -> Unit, onBack: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }

    Screen(
        "Members",
        onBack = onBack,
        actions = { IconButton(onClick = { adding = true }) { Icon(Icons.Default.PersonAdd, contentDescription = "Add people") } },
    ) { padding ->
        Loadable("members", { members().members }, Modifier.padding(padding)) { members, reload ->
            LaunchedEffect(changed) {
                if (changed) {
                    onReloaded()
                    reload()
                }
            }

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                SearchField(search, { search = it }, "Search members")
                listOf("director", "leader", "student").forEach { role ->
                    val group = members.filter { it.role == role && matches(search, it.name, it.email) }
                    if (group.isNotEmpty()) {
                        Section("${role.replaceFirstChar { it.uppercase() }}s · ${group.size}") {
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
                    "${member.reports ?: 0} reports",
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
        title = if (selected.isEmpty()) "Add people" else "Add ${selected.size}",
        canSave = selected.isNotEmpty(),
        onClose = onClose,
        save = { addMembers(buildJsonObject { putJsonArray("user_ids") { selected.forEach { add(it) } } }) },
    ) {
        val candidates = people
        when {
            candidates == null -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            candidates.isEmpty() -> Column(
                Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Everyone is in", style = MaterialTheme.typography.titleLarge)
                Text(
                    "All the people in your conference already belong to this program. Invite someone new from Invitations.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            else -> Section {
                candidates.forEachIndexed { index, person ->
                    if (index > 0) RowDivider()
                    val isSelected = person.id in selected
                    MemberRow(
                        person,
                        trailing = {
                            Text(person.roleLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(
                                if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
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
    var title by remember { mutableStateOf("Member") }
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
                    LabeledRow("Role", member.roleLabel)
                    RowDivider()
                    LabeledRow("Email", member.email)
                    val phone = member.phone.orEmpty()
                    if (phone.isNotEmpty()) {
                        RowDivider()
                        // ACTION_DIAL opens the dialer with the number filled in: no CALL_PHONE permission needed.
                        LabeledRow("Phone", phone) {
                            val number = phone.filter { it.isDigit() || it == '+' }
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                        }
                    }
                    RowDivider()
                    LabeledRow("Donations", Format.money(member.total ?: 0.0))
                    RowDivider()
                    LabeledRow(
                        "Location",
                        if (member.sharing) "Sharing · ${Format.relative(member.lastSeenAt) ?: "no fix yet"}" else "Not sharing",
                    )
                }

                detail.scholarship?.let { pay -> Section("Scholarship") { PayBreakdown(pay) } }

                if (detail.dailies.isNotEmpty()) {
                    Section("Recent reports") {
                        detail.dailies.forEachIndexed { index, daily ->
                            if (index > 0) RowDivider()
                            DailyRow(daily)
                        }
                    }
                }

                Section {
                    if (isDirector && member.isStudent) {
                        ActionRow("Promote to leader", enabled = !working) { act(then = reload) { api.call { promoteMember(memberId) } } }
                        RowDivider()
                    }
                    ActionRow("Remove from program", enabled = !working, color = MaterialTheme.colorScheme.error) { confirmingRemoval = true }
                }
                ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
        }
    }

    if (confirmingRemoval) {
        AlertDialog(
            onDismissRequest = { confirmingRemoval = false },
            title = { Text("Remove $title from this program?") },
            text = { Text("Their reports stay in the program. They keep their FACTS account and can be added again.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingRemoval = false
                    act(then = onBack) { api.call { removeMember(memberId) } }
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmingRemoval = false }) { Text("Cancel") } },
        )
    }
}
