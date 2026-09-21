package software.facts.app.feature.dailyreport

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
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.core.Daily
import software.facts.app.core.DailyStatus
import software.facts.app.ui.DailyRow
import software.facts.app.ui.EmptyState
import software.facts.app.ui.Loadable
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.Screen

/** Pending and denied reports of the program. Leaders can look; only a director can accept or deny. */
@Composable
fun PendingReviewScreen(canReview: Boolean, onBack: () -> Unit) {
    val api = LocalContainer.current.api
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf<Int?>(null) }

    Screen(stringResource(R.string.awaiting_review), onBack = onBack) { padding ->
        Loadable("pending", { pendingDailies().data }, Modifier.padding(padding)) { dailies, reload ->
            fun review(daily: Daily, action: String) {
                working = daily.id
                scope.launch {
                    try {
                        api.call { review(daily.id, action) }
                        reload()
                    } catch (e: ApiException) {
                        error = e.message
                    }
                    working = null
                }
            }

            if (dailies.isEmpty()) {
                EmptyState(Icons.Default.Verified, stringResource(R.string.all_caught_up), stringResource(R.string.no_reports_are_awaiting_review))
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(dailies, key = { it.id }) { daily ->
                        Surface(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column {
                                Text(
                                    daily.student?.name ?: stringResource(R.string.deleted_student),
                                    Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                DailyRow(daily, verticalPadding = 8.dp)
                                if (canReview) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.End),
                                    ) {
                                        if (daily.status != DailyStatus.DENIED) {
                                            OutlinedButton(onClick = { review(daily, "deny") }, enabled = working == null) {
                                                Text(stringResource(R.string.deny), color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Button(onClick = { review(daily, "accept") }, enabled = working == null) { Text(stringResource(R.string.accept)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(stringResource(R.string.couldnt_update_the_report)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}
