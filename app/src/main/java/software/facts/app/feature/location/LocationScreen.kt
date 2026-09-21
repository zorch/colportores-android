package software.facts.app.feature.location

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.core.Format
import software.facts.app.ui.ActionRow
import software.facts.app.ui.ErrorText
import software.facts.app.ui.LabeledRow
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatusColors
import software.facts.app.ui.SwitchRow
import java.time.Instant
import software.facts.app.ui.relativeTime

/**
 * Opt-in location sharing. The copy here (and the disclosure shown before the system permission
 * dialog) is what Google Play reviews to understand why the app uses location in the background.
 */
@Composable
fun LocationScreen(onBack: (() -> Unit)? = null) {
    val tracker = LocalContainer.current.tracker
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val sharing by tracker.sharing.collectAsStateWithLifecycle()
    val lastUploadAt by tracker.lastUploadAt.collectAsStateWithLifecycle()
    val queued by tracker.queued.collectAsState(initial = 0)
    var hasPermission by remember { mutableStateOf(tracker.hasPermission) }
    var disclosing by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(Instant.now()) }

    fun setSharing(enabled: Boolean) {
        working = true
        error = null
        scope.launch {
            try {
                tracker.setSharing(enabled)
            } catch (e: ApiException) {
                error = e.message
            }
            working = false
        }
    }

    val needsPreciseLocation = stringResource(R.string.facts_needs_precise_location_to_share)
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        hasPermission = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (hasPermission) setSharing(true) else error = needsPreciseLocation
    }

    // Coming back from Settings may have changed the permission.
    LifecycleResumeEffect(Unit) {
        hasPermission = tracker.hasPermission
        scope.launch { tracker.refresh() }
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = Instant.now()
        }
    }

    Screen(stringResource(R.string.location), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Section(
                footer = stringResource(R.string.while_this_is_on_your_programs),
            ) {
                SwitchRow(stringResource(R.string.share_my_location), sharing, enabled = !working) { enabled ->
                    if (enabled && !hasPermission) disclosing = true else setSharing(enabled)
                }
            }

            if (sharing) {
                Section(stringResource(R.string.status)) {
                    if (!hasPermission) {
                        SectionRow {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = StatusColors.pending)
                            Text(stringResource(R.string.facts_doesnt_have_permission_to_use), color = StatusColors.pending)
                        }
                        RowDivider()
                        ActionRow(stringResource(R.string.open_settings)) {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            )
                        }
                    } else {
                        LabeledRow(stringResource(R.string.last_upload), lastUploadAt?.let { relativeTime(it, now) } ?: stringResource(R.string.waiting_for_gps))
                        if (queued > 0) {
                            RowDivider()
                            LabeledRow(stringResource(R.string.waiting_to_upload), stringResource(R.string.points, queued))
                        }
                    }
                }
            }

            ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
    }

    if (disclosing) {
        // Prominent disclosure, shown before the system permission dialog (Google Play requirement).
        AlertDialog(
            onDismissRequest = { disclosing = false },
            title = { Text(stringResource(R.string.share_your_location_with_your_program)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.facts_collects_your_precise_location_to))
                    Text(stringResource(R.string.only_the_leaders_and_directors_of))
                    Text(stringResource(R.string.a_notification_stays_visible_while_sharing))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    disclosing = false
                    permissions.launch(
                        buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                        }.toTypedArray()
                    )
                }) { Text(stringResource(R.string.label_continue)) }
            },
            dismissButton = { TextButton(onClick = { disclosing = false }) { Text(stringResource(R.string.not_now)) } },
        )
    }
}
