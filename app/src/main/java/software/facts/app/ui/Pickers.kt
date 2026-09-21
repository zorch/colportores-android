package software.facts.app.ui

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList

/** A row that picks one of [options] from a menu. [none] adds a "—" entry that clears the choice. */
@Composable
fun <T> ChoiceRow(
    label: String,
    selected: T?,
    options: List<Pair<T, String>>,
    none: Boolean = false,
    placeholder: String = "—",
    onSelect: (T?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        LabeledRow(label, options.firstOrNull { it.first == selected }?.second ?: placeholder) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (none) {
                DropdownMenuItem(text = { Text("—") }, onClick = {
                    onSelect(null)
                    open = false
                })
            }
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    onSelect(value)
                    open = false
                })
            }
        }
    }
}

/** Multi-selection of people with an all / none shortcut on top. */
@Composable
fun PeoplePicker(
    title: String,
    people: List<Pair<Int, String>>,
    selected: SnapshotStateList<Int>,
    allLabel: String,
    noneLabel: String,
) {
    Section(title) {
        val everyone = selected.size == people.size
        ActionRow(if (everyone) noneLabel else allLabel) {
            selected.clear()
            if (!everyone) selected.addAll(people.map { it.first })
        }
        people.forEach { (id, name) ->
            RowDivider()
            val isSelected = id in selected
            SectionRow(onClick = { if (isSelected) selected.remove(id) else selected.add(id) }) {
                Text(name, androidx.compose.ui.Modifier.weight(1f))
                Icon(
                    if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isSelected) stringResource(R.string.selected) else stringResource(R.string.not_selected),
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String?, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, dismiss: String = stringResource(R.string.cancel)) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

@Composable
fun MessageDialog(title: String, message: String?, onDismiss: () -> Unit) {
    if (message == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}
