package software.facts.app.feature.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MobileOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.facts.app.R
import software.facts.app.core.ApiException
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ActionRow
import software.facts.app.ui.ConfirmDialog
import software.facts.app.ui.ErrorText
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow

/**
 * Anyone can delete their own account from inside the app (Google Play's account deletion policy,
 * App Store guideline 5.1.1(v)). On success the session ends and the login screen confirms it.
 */
@Composable
fun DeleteAccountScreen(session: SessionViewModel, onBack: () -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun delete() {
        working = true
        error = null
        scope.launch {
            try {
                session.deleteAccount(password)
            } catch (e: ApiException) {
                error = e.message
                working = false
            }
        }
    }

    Screen(stringResource(R.string.delete_account), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())) {
            Section {
                Consequence(Icons.Outlined.Delete, stringResource(R.string.delete_account_what_goes))
                RowDivider()
                Consequence(Icons.Outlined.Description, stringResource(R.string.delete_account_what_stays))
                RowDivider()
                Consequence(Icons.Outlined.MobileOff, stringResource(R.string.delete_account_signed_out))
            }

            Section(stringResource(R.string.confirm_with_your_password)) {
                SectionRow {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
                    )
                }
            }
            ErrorText(error, Modifier.padding(horizontal = 20.dp))

            Section {
                if (working) {
                    SectionRow { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
                } else {
                    ActionRow(stringResource(R.string.delete_my_account), enabled = password.isNotEmpty(), color = MaterialTheme.colorScheme.error) {
                        confirming = true
                    }
                }
            }
        }
    }

    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.delete_your_facts_account),
            text = stringResource(R.string.this_cannot_be_undone),
            confirm = stringResource(R.string.delete_my_account),
            onConfirm = {
                confirming = false
                delete()
            },
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun Consequence(icon: ImageVector, text: String) {
    SectionRow {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
