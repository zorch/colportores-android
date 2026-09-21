package software.facts.app.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.facts.app.core.User
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ActionRow
import software.facts.app.ui.NavigationRow
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow

@Composable
fun AccountScreen(user: User, session: SessionViewModel, onNavigate: (route: String) -> Unit) {
    var confirmingSignOut by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    Screen("Account") { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Section {
                SectionRow {
                    AvatarPicker(user.avatarUrl, session)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${user.email} · ${user.role.label}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RowDivider()
                NavigationRow("Edit profile") { onNavigate("account/profile") }
            }

            Section {
                NavigationRow("Calendar") { onNavigate("account/calendar") }
                // Managers always; students only once the director publishes scholarships for the program.
                if (user.role.managesProgram || user.currentProgram?.scholarshipsVisible == true) {
                    RowDivider()
                    NavigationRow("My scholarship") { onNavigate("account/scholarship") }
                }
            }

            Section("Program") {
                NavigationRow("Current", user.currentProgram?.title ?: "None") { onNavigate("account/programs") }
            }

            if (user.role.managesProgram) {
                Section { NavigationRow("Share my location") { onNavigate("account/location") } }
            }

            Section(footer = "Budgets, bank entries and final reports are managed on the web.") {
                ActionRow("Open FACTS on the web") { uriHandler.openUri("https://facts.software") }
                RowDivider()
                ActionRow("Terms & privacy") { uriHandler.openUri("https://facts.software/terminos") }
            }

            Section {
                ActionRow("Sign out", color = MaterialTheme.colorScheme.error) { confirmingSignOut = true }
            }
        }
    }

    if (confirmingSignOut) {
        AlertDialog(
            onDismissRequest = { confirmingSignOut = false },
            title = { Text("Sign out of FACTS?") },
            text = { Text("Location sharing from this phone stops until you sign back in.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingSignOut = false
                    scope.launch { session.signOut() }
                }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmingSignOut = false }) { Text("Cancel") } },
        )
    }
}
