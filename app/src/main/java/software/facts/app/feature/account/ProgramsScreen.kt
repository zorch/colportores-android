package software.facts.app.feature.account

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.facts.app.core.ApiException
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.ErrorText
import software.facts.app.ui.Loadable
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Screen
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.displayTitle

/** Everything in the app is scoped to the current program: picking another one rebuilds every screen. */
@Composable
fun ProgramsScreen(currentId: Int?, session: SessionViewModel, onBack: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var switching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Screen(stringResource(R.string.programs), onBack = onBack) { padding ->
        Loadable("programs", { programs().data }, Modifier.padding(padding)) { programs, _ ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Section {
                    programs.forEachIndexed { index, program ->
                        if (index > 0) RowDivider()
                        SectionRow(onClick = {
                            if (switching || program.id == currentId) return@SectionRow
                            switching = true
                            scope.launch {
                                try {
                                    session.switchProgram(program)
                                } catch (e: ApiException) {
                                    error = e.message
                                    switching = false
                                }
                            }
                        }) {
                            Column(Modifier.weight(1f)) {
                                Text(program.displayTitle())
                                if (program.isFinished) {
                                    Text(stringResource(R.string.finished), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (program.id == currentId) {
                                Icon(Icons.Default.Check, contentDescription = stringResource(R.string.current_program), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                ErrorText(error, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
        }
    }
}
