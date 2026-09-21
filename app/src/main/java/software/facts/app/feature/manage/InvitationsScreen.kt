package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.ApiException
import software.facts.app.core.Invitation
import software.facts.app.ui.ChoiceRow
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FormField
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm
import software.facts.app.ui.SwitchRow
import software.facts.app.ui.roleLabel

@Composable
fun InvitationsScreen(isDirector: Boolean, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var inviting by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf<Invitation?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        stringResource(R.string.invitations),
        onBack = onBack,
        actions = { IconButton(onClick = { inviting = true }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.invite)) } },
    ) { padding ->
        Loadable("invitations", { invitations().invitations }, Modifier.padding(padding)) { invitations, reload ->
            if (invitations.isEmpty()) {
                EmptyState(
                    Icons.Default.Drafts,
                    stringResource(R.string.no_pending_invitations),
                    stringResource(R.string.invite_someone_by_email_they_create),
                )
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Section {
                        invitations.forEachIndexed { index, invitation ->
                            if (index > 0) RowDivider()
                            SectionRow(verticalPadding = 8.dp) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(invitation.name)
                                    Text(
                                        "${invitation.email} · ${roleLabel(invitation.role)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { cancelling = invitation }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel_invitation_for, invitation.name), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            if (inviting) {
                InviteForm(isDirector) { saved ->
                    inviting = false
                    if (saved) reload()
                }
            }

            cancelling?.let { invitation ->
                AlertDialog(
                    onDismissRequest = { cancelling = null },
                    title = { Text(stringResource(R.string.cancel_the_invitation_for, invitation.name)) },
                    text = { Text(stringResource(R.string.the_link_in_their_email_stops)) },
                    confirmButton = {
                        TextButton(onClick = {
                            cancelling = null
                            scope.launch {
                                try {
                                    api.call { cancelInvitation(invitation.id) }
                                } catch (e: ApiException) {
                                    error = e.message
                                }
                                reload()
                            }
                        }) { Text(stringResource(R.string.cancel_invitation), color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = { TextButton(onClick = { cancelling = null }) { Text(stringResource(R.string.keep)) } },
                )
            }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(stringResource(R.string.couldnt_cancel)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun InviteForm(isDirector: Boolean, onClose: (saved: Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var lastname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("student") }
    var addToProgram by remember { mutableStateOf(true) }

    SubmitForm(
        title = stringResource(R.string.invite),
        canSave = name.isNotBlank() && lastname.isNotBlank() && "@" in email,
        onClose = onClose,
        save = {
            invite(buildJsonObject {
                put("name", name.trim())
                put("lastname", lastname.trim())
                put("email", email.trim())
                put("role", role)
                put("add_to_program", addToProgram)
            })
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField(stringResource(R.string.name), name, { name = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.last_name), lastname, { lastname = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.email), email, { email = it }, KeyboardType.Email, KeyboardCapitalization.None, ImeAction.Done)
        }
        Section(footer = stringResource(R.string.facts_emails_them_a_link_to)) {
            ChoiceRow(stringResource(R.string.role), role, assignableRoles(isDirector)) { role = it ?: "student" }
            RowDivider()
            SwitchRow(stringResource(R.string.add_to_the_current_program), addToProgram) { addToProgram = it }
        }
    }
}
