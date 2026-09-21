package software.facts.app.feature.today

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.launch
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import software.facts.app.core.ApiException
import software.facts.app.core.Book
import software.facts.app.core.Daily
import software.facts.app.core.Format
import software.facts.app.ui.ErrorText
import software.facts.app.ui.FormDialog
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow

/** Books the student took out on the day of a report (inventory exits). */
@Composable
fun BooksForm(daily: Daily, books: List<Book>, onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    val quantities = remember { mutableStateMapOf<Int, Int>() }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val minimum = books.sumOf { (quantities[it.id] ?: 0) * it.price }

    fun save() {
        saving = true
        val body = buildJsonObject {
            putJsonArray("items") {
                quantities.filterValues { it > 0 }.forEach { (bookId, quantity) ->
                    addJsonObject {
                        put("book_id", bookId)
                        put("quantity", quantity)
                    }
                }
            }
        }
        scope.launch {
            try {
                api.call { addBooks(daily.id, body) }
                onClose(true)
            } catch (e: ApiException) {
                error = e.message
                saving = false
            }
        }
    }

    FormDialog(
        title = stringResource(R.string.books_delivered),
        canSave = !saving && quantities.values.any { it > 0 },
        onCancel = { onClose(false) },
        onSave = ::save,
    ) {
        Section(
            title = Format.day(daily.date),
            footer = stringResource(R.string.minimum_donation_for_these_books_nthis, Format.money(minimum)),
        ) {
            books.forEachIndexed { index, book ->
                if (index > 0) RowDivider()
                val quantity = quantities[book.id] ?: 0
                SectionRow(verticalPadding = 8.dp) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(book.title)
                        Text(
                            stringResource(R.string.in_program_stock, Format.money(book.price), book.available),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(onClick = { quantities[book.id] = quantity - 1 }, enabled = quantity > 0) {
                        Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.remove_one, book.title))
                    }
                    Text("$quantity", Modifier.widthIn(min = 28.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    FilledTonalIconButton(onClick = { quantities[book.id] = quantity + 1 }, enabled = quantity < 999) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_one, book.title))
                    }
                }
            }
        }
        ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}
