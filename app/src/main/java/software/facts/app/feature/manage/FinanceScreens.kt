package software.facts.app.feature.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.BankLedger
import software.facts.app.core.Format
import software.facts.app.core.PaymentMethod
import software.facts.app.core.ProgramAdvances
import software.facts.app.core.ProgramOptions
import software.facts.app.feature.today.PaymentAmounts
import software.facts.app.feature.today.TotalBar
import software.facts.app.feature.today.parseAmount
import software.facts.app.feature.today.parsedAmounts
import software.facts.app.ui.ChoiceRow
import software.facts.app.ui.CrudScreen
import software.facts.app.ui.EmptyCopy
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FormField
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.Loadable
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatTile
import software.facts.app.ui.StatusColors
import software.facts.app.ui.SubmitForm

// Bank deposits and program advances write; budget and student accounts are read-only (entered on the web).

/** What has been taken to the bank, split by payment method like the daily reports. */
@Composable
fun BankDepositsScreen(onBack: () -> Unit) {
    CrudScreen(
        title = "Bank deposits",
        loadKey = "bank",
        load = { bankLedger() },
        items = BankLedger::entries,
        itemId = BankLedger.Entry::id,
        describe = { "the ${Format.money(it.amount)} deposit" },
        empty = EmptyCopy(Icons.Default.AccountBalance, "No deposits yet", "Record what you take to the bank."),
        onBack = onBack,
        addLabel = "New deposit",
        delete = { deleteDeposit(it.id) },
        groups = { listOf("Deposits" to it) },
        header = { ledger ->
            Section {
                SectionRow {
                    Text("Deposited", Modifier.weight(1f))
                    Text(Format.money(ledger.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                PaymentMethod.entries.filter { (ledger.methods[it.key] ?: 0.0) > 0 }.forEach { method ->
                    RowDivider()
                    LabeledRow(method.label, Format.money(ledger.methods[method.key] ?: 0.0))
                }
            }
        },
        // A deposit is never edited, only recorded or removed — so the form only ever creates.
        form = { ledger, _, onClose -> DepositForm(ledger.accounts, onClose) },
    ) { entry ->
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.method?.let(PaymentMethod::label) ?: "—")
            Text(
                "${entry.account ?: "—"} · ${Format.day(entry.date)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(Format.money(entry.amount))
    }
}

@Composable
private fun DepositForm(accounts: List<ProgramOptions.Option>, onClose: (saved: Boolean) -> Unit) {
    var accountId by remember { mutableStateOf(accounts.singleOrNull()?.id) }
    val amounts = remember { mutableStateMapOf<PaymentMethod, String>() }
    val parsed = parsedAmounts(amounts)

    SubmitForm(
        title = "New deposit",
        canSave = accountId != null && parsed.values.none { it == null } && parsed.values.any { (it ?: 0.0) > 0 },
        onClose = onClose,
        save = {
            // The server creates one entry per payment method above zero, like the web.
            createDeposit(buildJsonObject {
                put("bank_entry_type_id", accountId)
                parsed.forEach { (method, amount) -> if (amount != null && amount > 0) put(method.key, amount) }
            })
        },
        bottomBar = { TotalBar(parsed.values.sumOf { it ?: 0.0 }) },
    ) {
        Section(footer = "Add bank accounts for your conference on the web (Settings › Bank entry types) first.".takeIf { accounts.isEmpty() }) {
            ChoiceRow("Bank account", accountId, accounts.map { it.id to it.name }, placeholder = "Choose…") { accountId = it }
        }
        PaymentAmounts("Amount deposited by payment method", amounts)
    }
}

@Composable
fun BudgetScreen(onBack: () -> Unit) {
    Screen("Budget", onBack = onBack) { padding ->
        Loadable("budget", { budget() }, Modifier.padding(padding)) { budget, _ ->
            if (budget.items.isEmpty() && budget.transactions.isEmpty()) {
                EmptyState(Icons.Default.Savings, "No budget yet", "Budgets and expenses are entered on the web; they show up here.")
                return@Loadable
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Spent", Format.money(budget.spent), "of ${Format.money(budget.budgeted)}", Modifier.weight(1f))
                    StatTile("Remaining", Format.money(budget.remaining), if (budget.remaining < 0) "over budget" else "available", Modifier.weight(1f))
                }

                if (budget.items.isNotEmpty()) {
                    Section("By category") {
                        budget.items.forEachIndexed { index, item ->
                            if (index > 0) RowDivider()
                            val over = item.remaining < 0
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row {
                                    Text(item.name, Modifier.weight(1f))
                                    Text(
                                        "${Format.money(item.spent)} / ${Format.money(item.budgeted)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { if (item.budgeted <= 0) 1f else (item.spent / item.budgeted).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                                if (over) {
                                    Text("Over by ${Format.money(-item.remaining)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                if (budget.transactions.isNotEmpty()) {
                    Section("Latest expenses") {
                        budget.transactions.forEachIndexed { index, transaction ->
                            if (index > 0) RowDivider()
                            SectionRow {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(transaction.place?.takeIf { it.isNotBlank() } ?: transaction.categories.joinToString(", "))
                                    Text(
                                        (listOf(Format.day(transaction.date)) + transaction.categories).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(Format.money(transaction.amount))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentAccountsScreen(onBack: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }

    Screen("Student accounts", onBack = onBack) { padding ->
        Loadable("student-accounts", { studentAccounts() }, Modifier.padding(padding)) { accounts, _ ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Section(footer = "Charges are deducted from scholarships; payments are added. Entries are posted on the web.") {
                    LabeledRow("Charges", Format.money(accounts.charges))
                    RowDivider()
                    LabeledRow("Payments & bonuses", Format.money(accounts.payments))
                }
                SearchField(search, { search = it }, "Student or account")
                val shown = accounts.entries.filter { matches(search, it.student, it.account.orEmpty()) }
                if (shown.isNotEmpty()) {
                    Section {
                        shown.forEachIndexed { index, entry ->
                            if (index > 0) RowDivider()
                            SectionRow {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(entry.student)
                                    Text(
                                        "${entry.account ?: "—"} · ${Format.day(entry.date)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                // Charges read as money out (red, negative); payments as money in (green).
                                Text(
                                    Format.money(if (entry.isCharge) -entry.amount else entry.amount),
                                    color = if (entry.isCharge) MaterialTheme.colorScheme.error else StatusColors.accepted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Cash the conference advanced to run this program (not tied to a student). */
@Composable
fun ProgramAdvancesScreen(onBack: () -> Unit) {
    CrudScreen(
        title = "Program advances",
        loadKey = "program-advances",
        load = { programAdvances() },
        items = ProgramAdvances::advances,
        itemId = ProgramAdvances.Advance::id,
        describe = { "“${it.description}”" },
        empty = EmptyCopy(Icons.Default.Payments, "None yet", "Record cash the conference hands the program."),
        onBack = onBack,
        addLabel = "New program advance",
        delete = { deleteProgramAdvance(it.id) },
        header = { data ->
            Section(footer = "Cash the conference advanced to run this program (not tied to a student).") {
                LabeledRow("Total received", Format.money(data.total))
            }
        },
        form = { _, _, onClose -> ProgramAdvanceForm(onClose) },
    ) { advance ->
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(advance.description)
            Text(Format.day(advance.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(Format.money(advance.total))
    }
}

@Composable
private fun ProgramAdvanceForm(onClose: (saved: Boolean) -> Unit) {
    var total by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val amount = parseAmount(total)

    SubmitForm(
        title = "Program advance",
        canSave = amount != null && amount > 0 && description.isNotBlank(),
        onClose = onClose,
        save = {
            createProgramAdvance(buildJsonObject {
                put("total", amount ?: 0.0)
                put("description", description.trim())
            })
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField("Amount (USD)", total, { total = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
            FormField("Description", description, { description = it }, imeAction = ImeAction.Done)
        }
    }
}
