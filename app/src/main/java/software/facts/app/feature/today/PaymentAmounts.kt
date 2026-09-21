package software.facts.app.feature.today

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import software.facts.app.core.Format
import software.facts.app.core.PaymentMethod
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow

/** null marks a field the user has to fix before saving. */
internal fun parsedAmounts(amounts: Map<PaymentMethod, String>): Map<PaymentMethod, Double?> =
    PaymentMethod.entries.associateWith { parseAmount(amounts[it].orEmpty()) }

/** One amount per payment method, in the order of the paper form. Shared by daily reports and bank deposits. */
@Composable
fun PaymentAmounts(title: String, amounts: SnapshotStateMap<PaymentMethod, String>) {
    val parsed = parsedAmounts(amounts)
    Section(title) {
        PaymentMethod.entries.forEachIndexed { index, method ->
            if (index > 0) RowDivider()
            SectionRow(verticalPadding = 6.dp) {
                Text(stringResource(method.labelRes), Modifier.weight(1f))
                OutlinedTextField(
                    value = amounts[method].orEmpty(),
                    onValueChange = { text -> if (text.length <= 10 && text.all { it.isDigit() || it == '.' || it == ',' }) amounts[method] = text },
                    placeholder = { Text("0.00", Modifier.width(96.dp), textAlign = TextAlign.End) },
                    prefix = { Text("$") },
                    isError = parsed[method] == null,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = if (method == PaymentMethod.entries.last()) ImeAction.Done else ImeAction.Next,
                    ),
                    modifier = Modifier.width(150.dp),
                )
            }
        }
    }
}

/** The running total, pinned above the keyboard so it stays in view while typing. */
@Composable
fun TotalBar(total: Double, note: String? = null) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        SectionRow(Modifier.navigationBarsPadding()) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.total))
                if (note != null) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(Format.money(total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
