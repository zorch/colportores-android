package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow

/** Everything a director or leader runs from the web, one tap away. */
@Composable
fun ManageScreen(onOpen: (screen: String) -> Unit) {
    val uriHandler = LocalUriHandler.current

    Screen(stringResource(R.string.manage)) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Section(stringResource(R.string.team)) {
                HubRow(Icons.Default.Groups, stringResource(R.string.members_2)) { onOpen("members") }
                RowDivider()
                HubRow(Icons.Default.Mail, stringResource(R.string.invitations)) { onOpen("invitations") }
                RowDivider()
                HubRow(Icons.Default.FindInPage, stringResource(R.string.applications)) { onOpen("applications") }
                RowDivider()
                HubRow(Icons.Default.ManageAccounts, stringResource(R.string.conference_users)) { onOpen("users") }
            }
            Section(stringResource(R.string.money)) {
                HubRow(Icons.Default.VolunteerActivism, stringResource(R.string.donations)) { onOpen("donations") }
                RowDivider()
                HubRow(Icons.Default.Paid, stringResource(R.string.scholarships_pay)) { onOpen("scholarships") }
                RowDivider()
                HubRow(Icons.Default.Payments, stringResource(R.string.advances)) { onOpen("advances") }
                RowDivider()
                HubRow(Icons.Default.AccountBalance, stringResource(R.string.bank_deposits)) { onOpen("bank") }
                RowDivider()
                HubRow(Icons.Default.Savings, stringResource(R.string.budget)) { onOpen("budget") }
                RowDivider()
                HubRow(Icons.Default.ReceiptLong, stringResource(R.string.student_accounts)) { onOpen("accounts") }
                RowDivider()
                HubRow(Icons.Default.RequestQuote, stringResource(R.string.program_advances)) { onOpen("program-advances") }
            }
            Section(stringResource(R.string.program)) {
                HubRow(Icons.Default.Tune, stringResource(R.string.program_settings)) { onOpen("program") }
                RowDivider()
                HubRow(Icons.AutoMirrored.Filled.MenuBook, stringResource(R.string.books_inventory)) { onOpen("books") }
                RowDivider()
                HubRow(Icons.Default.AirportShuttle, stringResource(R.string.vans)) { onOpen("vans") }
                RowDivider()
                HubRow(Icons.Default.PieChart, stringResource(R.string.analytics)) { onOpen("analytics") }
            }
            Section(stringResource(R.string.logistics)) {
                HubRow(Icons.Default.Flight, stringResource(R.string.flights)) { onOpen("flights") }
                RowDivider()
                HubRow(Icons.Default.Key, stringResource(R.string.van_rentals)) { onOpen("rentals") }
                RowDivider()
                HubRow(Icons.Default.LocalShipping, stringResource(R.string.online_orders)) { onOpen("online-orders") }
            }
            Section(footer = stringResource(R.string.entering_expenses_and_student_charges_fina)) {
                HubRow(Icons.Default.OpenInBrowser, stringResource(R.string.expenses_final_reports_and_settings), chevron = false) {
                    uriHandler.openUri("https://facts.software")
                }
            }
        }
    }
}

@Composable
private fun HubRow(icon: ImageVector, label: String, chevron: Boolean = true, onClick: () -> Unit) {
    SectionRow(onClick = onClick) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.weight(1f))
        if (chevron) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

internal fun matches(query: String, vararg fields: String): Boolean =
    query.isBlank() || fields.any { it.contains(query.trim(), ignoreCase = true) }
