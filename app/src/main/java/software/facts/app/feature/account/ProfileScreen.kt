package software.facts.app.feature.account

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import software.facts.app.core.ApiException
import software.facts.app.core.Format
import software.facts.app.core.ProfileOptions
import software.facts.app.core.User
import software.facts.app.core.UserProfile
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ChoiceRow
import software.facts.app.ui.DateRow
import software.facts.app.ui.ErrorText
import software.facts.app.ui.FormField
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SwitchRow
import java.time.LocalDate

/** Delivery types that mean "hand it over at a place"; every other type is a bank transfer. */
private val placeDeliveries = setOf("institution", "home")

/** What PATCH /me receives. Cleared choices travel as null, cleared texts as "" — the same payload the iOS app sends. */
internal fun profilePayload(
    name: String,
    lastname: String,
    phone: String,
    address: String,
    birthdate: LocalDate?,
    profile: UserProfile,
): JsonObject {
    fun choice(value: String?): JsonElement = value?.let(::JsonPrimitive) ?: JsonNull
    fun text(value: String?): JsonElement = JsonPrimitive(value?.trim().orEmpty())

    return JsonObject(buildMap {
        put("name", text(name))
        put("lastname", text(lastname))
        put("phone", text(phone))
        put("address", text(address))
        put("birthdate", choice(birthdate?.let(Format::apiDay)))
        put("gender", choice(profile.gender))
        put("insurance", choice(profile.insurance))
        put("university", choice(profile.university))
        put("delivery_place_type", choice(profile.deliveryPlaceType))
        put("banking_information", text(profile.bankingInformation))
        put("delivery_place", text(profile.deliveryPlace))
        put("delivery_address", text(profile.deliveryAddress))
        put("delivery_notes", text(profile.deliveryNotes))
        put("holder_name", text(profile.holderName))
        put("holder_address", text(profile.holderAddress))
        put("holder_bank", text(profile.holderBank))
        put("holder_account", text(profile.holderAccount))
        put("holder_routing", text(profile.holderRouting))
        put("holder_notes", text(profile.holderNotes))
        // Unanswered stays unanswered: the key is only sent once the user picked one.
        profile.usResident?.let { put("us_resident", JsonPrimitive(it)) }
    })
}

/** The whole web profile: personal data, school and insurance, and where the scholarship is sent. */
@Composable
fun ProfileScreen(user: User, session: SessionViewModel, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    val options by produceState<ProfileOptions?>(null) { value = runCatching { api.call { profileOptions() } }.getOrNull() }

    var name by remember { mutableStateOf(user.name.orEmpty()) }
    var lastname by remember { mutableStateOf(user.lastname.orEmpty()) }
    var phone by remember { mutableStateOf(user.phone.orEmpty()) }
    var address by remember { mutableStateOf(user.address.orEmpty()) }
    var p by remember { mutableStateOf(user.profile ?: UserProfile()) }
    var hasBirthdate by remember { mutableStateOf(p.birthdate != null) }
    var birthdate by remember { mutableStateOf(p.birthdate?.let(Format::date) ?: LocalDate.now().minusYears(20)) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    // Keeps a school that is no longer in the list selectable instead of silently dropping it.
    val schools = (listOfNotNull(p.university?.takeIf { it.isNotEmpty() }) + options?.universities.orEmpty()).distinct()

    Screen(
        stringResource(R.string.profile),
        onBack = onBack,
        actions = {
            TextButton(
                enabled = !saving && name.isNotBlank() && lastname.isNotBlank(),
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            session.updateProfile(profilePayload(name, lastname, phone, address, birthdate.takeIf { hasBirthdate }, p))
                            onBack()
                        } catch (e: ApiException) {
                            error = e.message
                            saving = false
                        }
                    }
                },
            ) { Text(stringResource(R.string.save)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

            Header(stringResource(R.string.personal))
            FormField(stringResource(R.string.name), name, { name = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.last_name), lastname, { lastname = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.phone), phone, { phone = it }, KeyboardType.Phone, KeyboardCapitalization.None)
            FormField(stringResource(R.string.address), address, { address = it }, capitalization = KeyboardCapitalization.Words)
            Section {
                SwitchRow(stringResource(R.string.birthdate), hasBirthdate) { hasBirthdate = it }
                if (hasBirthdate) {
                    RowDivider()
                    DateRow(stringResource(R.string.born), birthdate) { birthdate = it }
                }
                RowDivider()
                ChoiceRow(stringResource(R.string.gender), p.gender, listOf("m" to stringResource(R.string.male), "f" to stringResource(R.string.female)), none = true) { p = p.copy(gender = it) }
            }

            Header(stringResource(R.string.school_insurance))
            Section {
                ChoiceRow(stringResource(R.string.school), p.university, schools.map { it to it }, none = true) { p = p.copy(university = it) }
                RowDivider()
                ChoiceRow(
                    stringResource(R.string.immigration_status),
                    p.usResident,
                    listOf(true to stringResource(R.string.us_citizen_or_permanent_resident), false to stringResource(R.string.student_tourist_or_other_visa)),
                ) { p = p.copy(usResident = it) }
                RowDivider()
                ChoiceRow(stringResource(R.string.health_insurance), p.insurance, options?.insurance.orEmpty().map { it.value to it.label }, none = true) { p = p.copy(insurance = it) }
            }
            ProfileField(stringResource(R.string.student_id_banking_reference), p.bankingInformation) { p = p.copy(bankingInformation = it) }

            Header(stringResource(R.string.where_to_send_my_scholarship))
            Section {
                ChoiceRow(stringResource(R.string.delivery), p.deliveryPlaceType, options?.deliveryPlaceTypes.orEmpty().map { it.value to it.label }, none = true) {
                    p = p.copy(deliveryPlaceType = it)
                }
            }
            when (p.deliveryPlaceType) {
                null -> {}
                in placeDeliveries -> {
                    ProfileField(stringResource(R.string.place_name), p.deliveryPlace) { p = p.copy(deliveryPlace = it) }
                    ProfileField(stringResource(R.string.place_address), p.deliveryAddress) { p = p.copy(deliveryAddress = it) }
                    ProfileField(stringResource(R.string.notes), p.deliveryNotes, ImeAction.Done) { p = p.copy(deliveryNotes = it) }
                }
                else -> {
                    ProfileField(stringResource(R.string.account_holder), p.holderName) { p = p.copy(holderName = it) }
                    ProfileField(stringResource(R.string.holder_address), p.holderAddress) { p = p.copy(holderAddress = it) }
                    ProfileField(stringResource(R.string.bank), p.holderBank) { p = p.copy(holderBank = it) }
                    ProfileField(stringResource(R.string.account_number), p.holderAccount, keyboardType = KeyboardType.Number) { p = p.copy(holderAccount = it) }
                    ProfileField(stringResource(R.string.routing_number), p.holderRouting, keyboardType = KeyboardType.Number) { p = p.copy(holderRouting = it) }
                    ProfileField(stringResource(R.string.notes), p.holderNotes, ImeAction.Done) { p = p.copy(holderNotes = it) }
                }
            }
        }
    }
}

@Composable
private fun Header(title: String) {
    Text(
        title,
        Modifier.padding(start = 20.dp, top = 16.dp, bottom = 2.dp),
        style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Bank and place details: never autocorrected or capitalized for the user. */
@Composable
private fun ProfileField(
    label: String,
    value: String?,
    imeAction: ImeAction = ImeAction.Next,
    keyboardType: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) = FormField(label, value.orEmpty(), onChange, keyboardType, KeyboardCapitalization.None, imeAction)
