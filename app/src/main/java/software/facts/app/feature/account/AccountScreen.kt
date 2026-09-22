package software.facts.app.feature.account

import androidx.compose.ui.res.stringResource
import software.facts.app.R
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import software.facts.app.core.User
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ActionRow
import software.facts.app.ui.NavigationRow
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.displayTitle

@Composable
fun AccountScreen(user: User, session: SessionViewModel, onNavigate: (route: String) -> Unit) {
    var confirmingSignOut by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Screen(stringResource(R.string.account)) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Section {
                SectionRow {
                    AvatarPicker(user.avatarUrl, session)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${user.email} · ${stringResource(user.role.labelRes)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RowDivider()
                NavigationRow(stringResource(R.string.edit_profile)) { onNavigate("account/profile") }
            }

            Section {
                NavigationRow(stringResource(R.string.calendar)) { onNavigate("account/calendar") }
                // Managers always; students only once the director publishes scholarships for the program.
                if (user.role.managesProgram || user.currentProgram?.scholarshipsVisible == true) {
                    RowDivider()
                    NavigationRow(stringResource(R.string.my_scholarship)) { onNavigate("account/scholarship") }
                }
            }

            Section(stringResource(R.string.program)) {
                NavigationRow(stringResource(R.string.current), user.currentProgram?.displayTitle() ?: stringResource(R.string.none)) { onNavigate("account/programs") }
            }

            if (user.role.managesProgram) {
                Section { NavigationRow(stringResource(R.string.share_my_location)) { onNavigate("account/location") } }
            }

            Section(footer = stringResource(R.string.budgets_bank_entries_and_final_reports)) {
                ActionRow(stringResource(R.string.open_facts_on_the_web)) { uriHandler.openUri("https://facts.software") }
                RowDivider()
                ActionRow(stringResource(R.string.privacy_policy)) { uriHandler.openUri("https://facts.software/privacy") }
            }

            Section {
                ActionRow(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error) { confirmingSignOut = true }
            }

            Section(footer = stringResource(R.string.delete_account_footer)) {
                ActionRow(stringResource(R.string.delete_account), color = MaterialTheme.colorScheme.error) { onNavigate("account/delete") }
            }
        }
    }

    if (confirmingSignOut) {
        AlertDialog(
            onDismissRequest = { confirmingSignOut = false },
            title = { Text(stringResource(R.string.sign_out_of_facts)) },
            text = { Text(stringResource(R.string.location_sharing_from_this_phone_stops)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingSignOut = false
                    session.signOut()
                }) { Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmingSignOut = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
