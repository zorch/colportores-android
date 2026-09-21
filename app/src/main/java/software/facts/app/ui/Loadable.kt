package software.facts.app.ui

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.core.FactsApi

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Failed(val message: String) : LoadState<Nothing>
    data class Ready<T>(val value: T, val refreshing: Boolean = false) : LoadState<T>
}

class LoadViewModel<T>(private val loader: suspend () -> T) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state

    init {
        reload()
    }

    fun reload() {
        val current = _state.value
        _state.value = if (current is LoadState.Ready) current.copy(refreshing = true) else LoadState.Loading
        viewModelScope.launch {
            _state.value = try {
                LoadState.Ready(loader())
            } catch (e: ApiException) {
                // A failed refresh keeps what is already on screen.
                if (current is LoadState.Ready) current.copy(refreshing = false) else LoadState.Failed(e.message)
            }
        }
    }
}

/**
 * Load-once-then-pull-to-refresh container shared by every read-only screen.
 * [key] identifies the request: a different key (another day, another screen) is a new load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Loadable(
    key: String,
    load: suspend FactsApi.() -> T,
    modifier: Modifier = Modifier,
    content: @Composable (value: T, reload: () -> Unit) -> Unit,
) {
    val api = LocalContainer.current.api
    val model = viewModel(key = key) { LoadViewModel { api.call(load) } }
    val state by model.state.collectAsStateWithLifecycle()

    when (val current = state) {
        LoadState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is LoadState.Failed -> EmptyState(Icons.Default.WifiOff, stringResource(R.string.couldnt_load), current.message, modifier) {
            Button(onClick = model::reload) { Text(stringResource(R.string.try_again)) }
        }
        is LoadState.Ready -> PullToRefreshBox(current.refreshing, onRefresh = model::reload, modifier = modifier.fillMaxSize()) {
            content(current.value, model::reload)
        }
    }
}

/** Fills the screen. Scrollable so pull-to-refresh still works on an empty screen. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { EmptyMessage(icon, title, description, action = action) }
}

/** The same message as a plain block, for screens that already scroll (a scrollable inside another one crashes). */
@Composable
fun EmptyMessage(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(bottom = 4.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action()
    }
}
