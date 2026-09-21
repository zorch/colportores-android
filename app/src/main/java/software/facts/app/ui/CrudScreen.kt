package software.facts.app.ui

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.core.FactsApi

/** What the empty list says. */
class EmptyCopy(val icon: ImageVector, val title: String, val description: String)

/**
 * The pattern most Manage lists share: load → rows (tap to edit when [form] is given) → delete with
 * confirmation → "+" to create. Writes reload the list; failures show the server's message.
 *
 * @param groups splits the items into titled sections (a null title is an untitled one)
 * @param header read-only summary above the list
 * @param rowActions extra buttons on a row, before the delete one; call `run { … }` to write and reload
 */
@Composable
fun <T, D> CrudScreen(
    title: String,
    loadKey: String,
    load: suspend FactsApi.() -> D,
    items: (D) -> List<T>,
    itemId: (T) -> Int,
    describe: @Composable (T) -> String,
    empty: EmptyCopy,
    onBack: () -> Unit,
    addLabel: String? = null,
    delete: (suspend FactsApi.(T) -> Unit)? = null,
    groups: (List<T>) -> List<Pair<String?, List<T>>> = { listOf(null to it) },
    header: @Composable ColumnScope.(D) -> Unit = {},
    rowActions: @Composable RowScope.(item: T, run: (suspend FactsApi.() -> Unit) -> Unit) -> Unit = { _, _ -> },
    form: (@Composable (data: D, editing: T?, onClose: (saved: Boolean) -> Unit) -> Unit)? = null,
    row: @Composable RowScope.(T) -> Unit,
) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<T?>(null) }
    var deleting by remember { mutableStateOf<T?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Screen(
        title,
        onBack = onBack,
        actions = {
            if (form != null && addLabel != null) IconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, contentDescription = addLabel) }
        },
    ) { padding ->
        Loadable(loadKey, load, Modifier.padding(padding)) { data, reload ->
            fun run(work: suspend FactsApi.() -> Unit) {
                scope.launch {
                    try {
                        api.call(work)
                    } catch (e: ApiException) {
                        error = e.message
                    }
                    reload()
                }
            }

            val all = items(data)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                header(data)
                if (all.isEmpty()) {
                    EmptyMessage(empty.icon, empty.title, empty.description, Modifier.padding(top = 48.dp))
                }
                groups(all).filter { it.second.isNotEmpty() }.forEach { (groupTitle, groupItems) ->
                    Section(groupTitle) {
                        groupItems.forEachIndexed { index, item ->
                            if (index > 0) RowDivider()
                            SectionRow(onClick = if (form != null) ({ editing = item }) else null, verticalPadding = 8.dp) {
                                row(item)
                                rowActions(item, ::run)
                                if (delete != null) {
                                    IconButton(onClick = { deleting = item }) {
                                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete, describe(item)), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (form != null && (creating || editing != null)) {
                form(data, editing) { saved ->
                    creating = false
                    editing = null
                    if (saved) reload()
                }
            }

            val target = deleting
            if (target != null && delete != null) {
                ConfirmDialog(
                    title = stringResource(R.string.delete_4, describe(target)),
                    text = null,
                    confirm = stringResource(R.string.delete_3),
                    onDismiss = { deleting = null },
                    onConfirm = {
                        deleting = null
                        run { delete(target) }
                    },
                )
            }
        }
    }

    MessageDialog(stringResource(R.string.couldnt_save_the_change), error) { error = null }
}
