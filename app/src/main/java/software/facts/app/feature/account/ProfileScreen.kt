package software.facts.app.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.ApiException
import software.facts.app.core.User
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ErrorText
import software.facts.app.ui.Screen

@Composable
fun ProfileScreen(user: User, session: SessionViewModel, onBack: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(user.name.orEmpty()) }
    var lastname by rememberSaveable { mutableStateOf(user.lastname.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(user.phone.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(user.address.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Screen(
        "Contact details",
        onBack = onBack,
        actions = {
            TextButton(
                enabled = !saving && name.isNotBlank() && lastname.isNotBlank(),
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            session.updateProfile(buildJsonObject {
                                put("name", name.trim())
                                put("lastname", lastname.trim())
                                put("phone", phone.trim())
                                put("address", address.trim())
                            })
                            onBack()
                        } catch (e: ApiException) {
                            error = e.message
                            saving = false
                        }
                    }
                },
            ) { Text("Save") }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Field("Name", name, ContentType.PersonFirstName, KeyboardCapitalization.Words) { name = it }
            Field("Last name", lastname, ContentType.PersonLastName, KeyboardCapitalization.Words) { lastname = it }
            Field("Phone", phone, ContentType.PhoneNumber, keyboardType = KeyboardType.Phone) { phone = it }
            Field("Address", address, ContentType.AddressStreet, KeyboardCapitalization.Words, imeAction = ImeAction.Done) { address = it }
            ErrorText(error)
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    type: ContentType,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, keyboardType = keyboardType, imeAction = imeAction),
        modifier = Modifier.fillMaxWidth().semantics { contentType = type },
    )
}
