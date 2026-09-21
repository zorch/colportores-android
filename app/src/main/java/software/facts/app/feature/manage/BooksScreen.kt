package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.Format
import software.facts.app.core.StockBook
import software.facts.app.feature.today.parseAmount
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FormField
import software.facts.app.ui.Loadable
import software.facts.app.ui.Screen
import software.facts.app.ui.StatusColors
import software.facts.app.ui.SubmitForm
import java.math.BigDecimal

private sealed interface BooksForm {
    data object NewBook : BooksForm
    data class Stock(val book: StockBook, val toProgram: Boolean) : BooksForm
}

/** Books at both stock levels: the conference warehouse and what this program has been handed. */
@Composable
fun BooksScreen(onBack: () -> Unit) {
    var form by remember { mutableStateOf<BooksForm?>(null) }

    Screen(
        stringResource(R.string.books_inventory),
        onBack = onBack,
        actions = { IconButton(onClick = { form = BooksForm.NewBook }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_book)) } },
    ) { padding ->
        Loadable("stock", { stock().books }, Modifier.padding(padding)) { books, reload ->
            if (books.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Filled.MenuBook, stringResource(R.string.no_books_yet), stringResource(R.string.add_the_titles_your_conference_sells))
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(books, key = { it.id }) { book ->
                        BookCard(
                            book,
                            onAddStock = { form = BooksForm.Stock(book, toProgram = false) },
                            onAssign = { form = BooksForm.Stock(book, toProgram = true) },
                        )
                    }
                }
            }

            // Every form reloads the list when it closes after saving, so the four counters are always the server's.
            val onClose = { saved: Boolean ->
                form = null
                if (saved) reload()
            }
            when (val current = form) {
                BooksForm.NewBook -> NewBookForm(onClose)
                is BooksForm.Stock -> StockForm(current.book, current.toProgram, onClose)
                null -> {}
            }
        }
    }
}

@Composable
private fun BookCard(book: StockBook, onAddStock: () -> Unit, onAssign: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row {
                Text(book.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(Format.money(book.price), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Stat(stringResource(R.string.warehouse), book.warehouse)
                Stat(stringResource(R.string.program), book.assigned)
                Stat(stringResource(R.string.delivered), book.delivered)
                Stat(stringResource(R.string.left), book.available, warn = book.available < 10 && book.assigned > 0)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAddStock) { Text(stringResource(R.string.add_stock)) }
                // Nothing to hand over until the warehouse has received this title.
                OutlinedButton(onClick = onAssign, enabled = book.warehouse > 0) { Text(stringResource(R.string.assign_to_program)) }
            }
        }
    }
}

@Composable
private fun Stat(title: String, value: Int, warn: Boolean = false) {
    Column {
        Text("$value", fontWeight = FontWeight.SemiBold, color = if (warn) StatusColors.pending else MaterialTheme.colorScheme.onSurface)
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NewBookForm(onClose: (saved: Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    SubmitForm(
        title = stringResource(R.string.new_book),
        canSave = title.isNotBlank() && code.isNotBlank() && price.isNotBlank() && parseAmount(price) != null,
        onClose = onClose,
        save = {
            createBook(buildJsonObject {
                put("title", title.trim())
                put("code", code.trim())
                put("price", parseAmount(price) ?: 0.0)
            })
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField(stringResource(R.string.title), title, { title = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.code), code, { code = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
            FormField(stringResource(R.string.price_minimum_donation), price, { price = it }, KeyboardType.Decimal, KeyboardCapitalization.None, ImeAction.Done)
        }
    }
}

@Composable
private fun StockForm(book: StockBook, toProgram: Boolean, onClose: (saved: Boolean) -> Unit) {
    var quantity by remember { mutableStateOf("") }
    var price by remember { mutableStateOf(BigDecimal.valueOf(book.price).stripTrailingZeros().toPlainString()) }
    var comments by remember { mutableStateOf("") }
    val count = quantity.toIntOrNull() ?: 0

    SubmitForm(
        title = if (toProgram) stringResource(R.string.assign_to_program) else stringResource(R.string.add_stock),
        canSave = count > 0 && (toProgram || parseAmount(price) != null),
        onClose = onClose,
        save = {
            if (toProgram) {
                assignToProgram(buildJsonObject {
                    put("book_id", book.id)
                    put("quantity", count)
                })
            } else {
                addStock(buildJsonObject {
                    put("book_id", book.id)
                    put("quantity", count)
                    put("price", parseAmount(price).takeIf { price.isNotBlank() } ?: book.price)
                    put("comments", comments.trim())
                })
            }
        },
    ) {
        Text(
            book.title,
            Modifier.padding(start = 20.dp, top = 12.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FormField(
            stringResource(R.string.quantity), quantity, { text -> if (text.length <= 6 && text.all(Char::isDigit)) quantity = text },
            KeyboardType.Number, KeyboardCapitalization.None, if (toProgram) ImeAction.Done else ImeAction.Next,
        )
        if (!toProgram) {
            FormField(stringResource(R.string.unit_price), price, { price = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
            FormField(stringResource(R.string.comments_optional), comments, { comments = it }, imeAction = ImeAction.Done)
        }
        Text(
            if (toProgram) stringResource(R.string.hands_books_to_the_current_program, book.warehouse, book.assigned)
            else stringResource(R.string.books_arriving_at_the_conference_warehouse, book.warehouse),
            Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
