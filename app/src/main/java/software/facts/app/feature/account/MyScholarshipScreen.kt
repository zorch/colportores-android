package software.facts.app.feature.account

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Paid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import software.facts.app.feature.manage.PayBreakdown
import software.facts.app.ui.EmptyState
import software.facts.app.ui.Loadable
import software.facts.app.ui.Screen
import software.facts.app.ui.Section

/** The signed-in person's own pay, with the same breakdown managers see. Display only. */
@Composable
fun MyScholarshipScreen(onBack: () -> Unit) {
    Screen(stringResource(R.string.my_scholarship), onBack = onBack) { padding ->
        Loadable("my-scholarship", { myScholarship().scholarship }, Modifier.padding(padding)) { row, _ ->
            if (row == null) {
                EmptyState(Icons.Default.Paid, stringResource(R.string.nothing_yet), stringResource(R.string.your_scholarship_appears_once_you_have))
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { Section { PayBreakdown(row) } }
            }
        }
    }
}
