package software.facts.app.feature.reports

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import software.facts.app.core.Daily
import software.facts.app.feature.today.DailyForm
import software.facts.app.feature.today.DailyFormMode
import software.facts.app.ui.DailyRow
import software.facts.app.ui.EmptyState
import software.facts.app.ui.Loadable
import software.facts.app.ui.Screen

/** Its own tab for students; pushed from "My day" (with [onBack]) for directors and leaders. */
@Composable
fun MyReportsScreen(onBack: (() -> Unit)? = null) {
    var editing by remember { mutableStateOf<Daily?>(null) }

    Screen(stringResource(R.string.my_reports), onBack = onBack) { padding ->
        Loadable(
            key = "my-reports",
            load = {
                coroutineScope {
                    val leaders = async { home().leaders }
                    val dailies = async { dailies().data }
                    leaders.await() to dailies.await()
                }
            },
            modifier = Modifier.padding(padding),
        ) { (leaders, dailies), reload ->
            if (dailies.isEmpty()) {
                EmptyState(Icons.Default.Description, stringResource(R.string.no_reports_yet), stringResource(if (onBack != null) R.string.reports_you_submit_from_my_day else R.string.reports_you_submit_from_the_today))
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(dailies, key = { it.id }) { daily ->
                        Surface(
                            Modifier.padding(vertical = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) { DailyRow(daily) { editing = daily } }
                    }
                }
            }

            editing?.let { daily ->
                DailyForm(DailyFormMode.Edit(daily), leaders) { saved ->
                    editing = null
                    if (saved) reload()
                }
            }
        }
    }
}
