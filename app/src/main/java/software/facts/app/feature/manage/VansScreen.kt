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
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.ApiException
import software.facts.app.core.Van
import software.facts.app.feature.today.parseAmount
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FormField
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.SubmitForm
import java.math.BigDecimal

private sealed interface VanFormMode {
    data object New : VanFormMode
    data class Edit(val van: Van) : VanFormMode
}

@Composable
fun VansScreen(onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf<VanFormMode?>(null) }
    var deleting by remember { mutableStateOf<Van?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        stringResource(R.string.vans),
        onBack = onBack,
        actions = { IconButton(onClick = { form = VanFormMode.New }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_van)) } },
    ) { padding ->
        Loadable("vans", { vans().vans }, Modifier.padding(padding)) { vans, reload ->
            if (vans.isEmpty()) {
                EmptyState(Icons.Default.AirportShuttle, stringResource(R.string.no_vans_yet), stringResource(R.string.add_the_vehicles_your_conference_uses))
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Section {
                        vans.forEachIndexed { index, van ->
                            if (index > 0) RowDivider()
                            SectionRow(onClick = { form = VanFormMode.Edit(van) }, verticalPadding = 8.dp) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(van.name, fontWeight = FontWeight.SemiBold)
                                    val details = listOf(van.plate, van.location, if (van.mileage.isEmpty()) "" else stringResource(R.string.mi, van.mileage))
                                        .filter { it.isNotEmpty() }
                                    if (details.isNotEmpty()) {
                                        Text(
                                            details.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(onClick = { deleting = van }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete, van.name), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            form?.let { mode ->
                VanForm((mode as? VanFormMode.Edit)?.van) { saved ->
                    form = null
                    if (saved) reload()
                }
            }

            deleting?.let { van ->
                AlertDialog(
                    onDismissRequest = { deleting = null },
                    title = { Text(stringResource(R.string.delete_4, van.name)) },
                    confirmButton = {
                        TextButton(onClick = {
                            deleting = null
                            scope.launch {
                                try {
                                    api.call { deleteVan(van.id) }
                                } catch (e: ApiException) {
                                    error = e.message
                                }
                                reload()
                            }
                        }) { Text(stringResource(R.string.delete_3), color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
                )
            }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(stringResource(R.string.couldnt_delete)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun VanForm(van: Van?, onClose: (saved: Boolean) -> Unit) {
    var name by remember { mutableStateOf(van?.name.orEmpty()) }
    var description by remember { mutableStateOf(van?.description.orEmpty()) }
    var location by remember { mutableStateOf(van?.location.orEmpty()) }
    var plate by remember { mutableStateOf(van?.plate.orEmpty()) }
    var vin by remember { mutableStateOf(van?.vin.orEmpty()) }
    var sunPass by remember { mutableStateOf(van?.sunPass.orEmpty()) }
    var mileage by remember { mutableStateOf(van?.mileage.orEmpty()) }
    var value by remember { mutableStateOf(van?.value?.takeIf { it != 0.0 }?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty()) }

    SubmitForm(
        title = if (van == null) stringResource(R.string.new_van) else stringResource(R.string.edit_van),
        canSave = name.isNotBlank() && parseAmount(value) != null,
        onClose = onClose,
        save = {
            // Optional texts travel as empty strings, the way the API returns them.
            val body = buildJsonObject {
                put("name", name.trim())
                put("description", description.trim())
                put("location", location.trim())
                put("plate", plate.trim())
                put("sun_pass", sunPass.trim())
                put("vin", vin.trim())
                put("mileage", mileage.trim())
                put("value", parseAmount(value) ?: 0.0)
            }
            if (van == null) createVan(body) else updateVan(van.id, body)
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField(stringResource(R.string.name), name, { name = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.description), description, { description = it })
            FormField(stringResource(R.string.location), location, { location = it }, capitalization = KeyboardCapitalization.Words)
        }
        Text(
            stringResource(R.string.vehicle),
            Modifier.padding(start = 20.dp, top = 12.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FormField(stringResource(R.string.plate), plate, { plate = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
        FormField(stringResource(R.string.vin), vin, { vin = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
        FormField(stringResource(R.string.sunpass), sunPass, { sunPass = it }, capitalization = KeyboardCapitalization.None)
        FormField(stringResource(R.string.mileage), mileage, { mileage = it }, KeyboardType.Number, KeyboardCapitalization.None)
        FormField(stringResource(R.string.value_usd), value, { value = it }, KeyboardType.Decimal, KeyboardCapitalization.None, ImeAction.Done)
    }
}
