package software.facts.app.feature.manage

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

    Screen("Manage") { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Section("Team") {
                HubRow(Icons.Default.Groups, "Members") { onOpen("members") }
                RowDivider()
                HubRow(Icons.Default.Mail, "Invitations") { onOpen("invitations") }
                RowDivider()
                HubRow(Icons.Default.FindInPage, "Applications") { onOpen("applications") }
                RowDivider()
                HubRow(Icons.Default.ManageAccounts, "Conference users") { onOpen("users") }
            }
            Section("Money") {
                HubRow(Icons.Default.VolunteerActivism, "Donations") { onOpen("donations") }
                RowDivider()
                HubRow(Icons.Default.Paid, "Scholarships & pay") { onOpen("scholarships") }
                RowDivider()
                HubRow(Icons.Default.Payments, "Advances") { onOpen("advances") }
                RowDivider()
                HubRow(Icons.Default.AccountBalance, "Bank deposits") { onOpen("bank") }
                RowDivider()
                HubRow(Icons.Default.Savings, "Budget") { onOpen("budget") }
                RowDivider()
                HubRow(Icons.Default.ReceiptLong, "Student accounts") { onOpen("accounts") }
                RowDivider()
                HubRow(Icons.Default.RequestQuote, "Program advances") { onOpen("program-advances") }
            }
            Section("Program") {
                HubRow(Icons.Default.Tune, "Program settings") { onOpen("program") }
                RowDivider()
                HubRow(Icons.AutoMirrored.Filled.MenuBook, "Books & inventory") { onOpen("books") }
                RowDivider()
                HubRow(Icons.Default.AirportShuttle, "Vans") { onOpen("vans") }
                RowDivider()
                HubRow(Icons.Default.PieChart, "Analytics") { onOpen("analytics") }
            }
            Section("Logistics") {
                HubRow(Icons.Default.Flight, "Flights") { onOpen("flights") }
                RowDivider()
                HubRow(Icons.Default.Key, "Van rentals") { onOpen("rentals") }
                RowDivider()
                HubRow(Icons.Default.LocalShipping, "Online orders") { onOpen("online-orders") }
            }
            Section(footer = "Entering expenses and student charges, final reports and conference settings stay on the web.") {
                HubRow(Icons.Default.OpenInBrowser, "Expenses, final reports and settings", chevron = false) {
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
