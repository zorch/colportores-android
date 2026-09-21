package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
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
import software.facts.app.ui.paymentMethodLabel

// Bank deposits and program advances write; budget and student accounts are read-only (entered on the web).

/** What has been taken to the bank, split by payment method like the daily reports. */
@Composable
fun BankDepositsScreen(onBack: () -> Unit) {
    val deposits = stringResource(R.string.deposits)
    CrudScreen(
        title = stringResource(R.string.bank_deposits),
        loadKey = "bank",
        load = { bankLedger() },
        items = BankLedger::entries,
        itemId = BankLedger.Entry::id,
        describe = { stringResource(R.string.the_deposit, Format.money(it.amount)) },
        empty = EmptyCopy(Icons.Default.AccountBalance, stringResource(R.string.no_deposits_yet), stringResource(R.string.record_what_you_take_to_the)),
        onBack = onBack,
        addLabel = stringResource(R.string.new_deposit),
        delete = { deleteDeposit(it.id) },
        groups = { listOf(deposits to it) },
        header = { ledger ->
            Section {
                SectionRow {
                    Text(stringResource(R.string.deposited), Modifier.weight(1f))
                    Text(Format.money(ledger.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                PaymentMethod.entries.filter { (ledger.methods[it.key] ?: 0.0) > 0 }.forEach { method ->
                    RowDivider()
                    LabeledRow(stringResource(method.labelRes), Format.money(ledger.methods[method.key] ?: 0.0))
                }
            }
        },
        // A deposit is never edited, only recorded or removed — so the form only ever creates.
        form = { ledger, _, onClose -> DepositForm(ledger.accounts, onClose) },
    ) { entry ->
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(paymentMethodLabel(entry.method))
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
        title = stringResource(R.string.new_deposit),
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
        Section(footer = stringResource(R.string.add_bank_accounts_for_your_conference).takeIf { accounts.isEmpty() }) {
            ChoiceRow(stringResource(R.string.bank_account), accountId, accounts.map { it.id to it.name }, placeholder = stringResource(R.string.choose)) { accountId = it }
        }
        PaymentAmounts(stringResource(R.string.amount_deposited_by_payment_method), amounts)
    }
}

@Composable
fun BudgetScreen(onBack: () -> Unit) {
    Screen(stringResource(R.string.budget), onBack = onBack) { padding ->
        Loadable("budget", { budget() }, Modifier.padding(padding)) { budget, _ ->
            if (budget.items.isEmpty() && budget.transactions.isEmpty()) {
                EmptyState(Icons.Default.Savings, stringResource(R.string.no_budget_yet), stringResource(R.string.budgets_and_expenses_are_entered_on))
                return@Loadable
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(stringResource(R.string.spent), Format.money(budget.spent), stringResource(R.string.of, Format.money(budget.budgeted)), Modifier.weight(1f))
                    StatTile(stringResource(R.string.remaining), Format.money(budget.remaining), if (budget.remaining < 0) stringResource(R.string.over_budget) else "available", Modifier.weight(1f))
                }

                if (budget.items.isNotEmpty()) {
                    Section(stringResource(R.string.by_category)) {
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
                                    Text(stringResource(R.string.over_by, Format.money(-item.remaining)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                if (budget.transactions.isNotEmpty()) {
                    Section(stringResource(R.string.latest_expenses)) {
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

    Screen(stringResource(R.string.student_accounts), onBack = onBack) { padding ->
        Loadable("student-accounts", { studentAccounts() }, Modifier.padding(padding)) { accounts, _ ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Section(footer = stringResource(R.string.charges_are_deducted_from_scholarships_pay)) {
                    LabeledRow(stringResource(R.string.charges), Format.money(accounts.charges))
                    RowDivider()
                    LabeledRow(stringResource(R.string.payments_bonuses), Format.money(accounts.payments))
                }
                SearchField(search, { search = it }, stringResource(R.string.student_or_account))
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
        title = stringResource(R.string.program_advances),
        loadKey = "program-advances",
        load = { programAdvances() },
        items = ProgramAdvances::advances,
        itemId = ProgramAdvances.Advance::id,
        describe = { "“${it.description}”" },
        empty = EmptyCopy(Icons.Default.Payments, stringResource(R.string.none_yet), stringResource(R.string.record_cash_the_conference_hands_the)),
        onBack = onBack,
        addLabel = stringResource(R.string.new_program_advance),
        delete = { deleteProgramAdvance(it.id) },
        header = { data ->
            Section(footer = stringResource(R.string.cash_the_conference_advanced_to_run)) {
                LabeledRow(stringResource(R.string.total_received), Format.money(data.total))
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
        title = stringResource(R.string.program_advance),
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
            FormField(stringResource(R.string.amount_usd), total, { total = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
            FormField(stringResource(R.string.description), description, { description = it }, imeAction = ImeAction.Done)
        }
    }
}
