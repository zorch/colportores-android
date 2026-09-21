package software.facts.app.feature.account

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
    Screen("My scholarship", onBack = onBack) { padding ->
        Loadable("my-scholarship", { myScholarship().scholarship }, Modifier.padding(padding)) { row, _ ->
            if (row == null) {
                EmptyState(Icons.Default.Paid, "Nothing yet", "Your scholarship appears once you have reports in this program.")
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { Section { PayBreakdown(row) } }
            }
        }
    }
}
