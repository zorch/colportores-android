package software.facts.app.feature.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import software.facts.app.core.Member
import software.facts.app.ui.ChoiceRow
import software.facts.app.ui.ConfirmDialog
import software.facts.app.ui.FormField
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.MessageDialog
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm

/** Roles someone can be given from the app. Only a director can create another director. */
internal fun assignableRoles(isDirector: Boolean): List<Pair<String, String>> =
    listOfNotNull("student" to "Student", "leader" to "Leader", ("director" to "Director").takeIf { isDirector })

/** Everyone registered in the conference, in or out of the current program. */
@Composable
fun UsersScreen(isDirector: Boolean, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Member?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        "Conference users",
        onBack = onBack,
        actions = { IconButton(onClick = { creating = true }) { Icon(Icons.Default.PersonAdd, contentDescription = "New user") } },
    ) { padding ->
        Loadable("users", { users().users }, Modifier.padding(padding)) { users, reload ->
            val shown = users.filter { matches(search, it.name, it.email) }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                item { SearchField(search, { search = it }, "Search ${users.size} people") }
                items(shown, key = { it.id }) { user ->
                    Surface(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column {
                            SectionRow(verticalPadding = 8.dp) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(user.name)
                                    Text(
                                        "${user.email} · ${user.roleLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isDirector) {
                                    IconButton(onClick = { deleting = user }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete ${user.name}'s account", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }

            if (creating) {
                NewUserForm(isDirector) { saved ->
                    creating = false
                    if (saved) reload()
                }
            }

            deleting?.let { user ->
                ConfirmDialog(
                    title = "Delete ${user.name}'s account?",
                    text = "They are signed out everywhere and can no longer log in. Their reports stay in the records.",
                    confirm = "Delete account",
                    onDismiss = { deleting = null },
                    onConfirm = {
                        deleting = null
                        scope.launch {
                            try {
                                api.call { deleteUser(user.id) }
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

    MessageDialog("Couldn't delete the account", error) { error = null }
}

@Composable
private fun NewUserForm(isDirector: Boolean, onClose: (saved: Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var lastname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("student") }
    var addToProgram by remember { mutableStateOf(true) }

    SubmitForm(
        title = "New user",
        canSave = name.isNotBlank() && lastname.isNotBlank() && "@" in email && password.length >= 8,
        onClose = onClose,
        save = {
            createUser(buildJsonObject {
                put("name", name.trim())
                put("lastname", lastname.trim())
                put("email", email.trim())
                put("password", password)
                put("role", role)
                put("add_to_program", addToProgram)
            })
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField("Name", name, { name = it }, capitalization = KeyboardCapitalization.Words)
            FormField("Last name", lastname, { lastname = it }, capitalization = KeyboardCapitalization.Words)
            FormField("Email", email, { email = it }, KeyboardType.Email, KeyboardCapitalization.None)
            // Shown in clear: the manager has to read it out to the new user.
            FormField("Password (8+ characters)", password, { password = it }, KeyboardType.Password, KeyboardCapitalization.None, ImeAction.Done)
        }
        Text(
            "No email is sent: give them the password yourself. To let them choose their own, use Invitations instead.",
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Section {
            ChoiceRow("Role", role, assignableRoles(isDirector)) { role = it ?: "student" }
            RowDivider()
            SectionRow(verticalPadding = 8.dp) {
                Text("Add to the current program", Modifier.weight(1f))
                Switch(checked = addToProgram, onCheckedChange = { addToProgram = it })
            }
        }
    }
}
