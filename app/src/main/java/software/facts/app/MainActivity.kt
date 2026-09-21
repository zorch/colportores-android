package software.facts.app

import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import software.facts.app.feature.login.LoginScreen
import software.facts.app.push.DeepLink
import software.facts.app.session.SessionState
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.EmptyState
import software.facts.app.ui.FactsTheme
import software.facts.app.ui.LocalContainer

/**
 * Debug builds accept scripted launches (screenshots, smoke runs), like FACTS_EMAIL on iOS:
 * adb shell am start -n software.facts.app/.MainActivity --es facts_email leader@demo.test --es facts_password password --ei facts_tab 2
 * (managers: tab 3 is Manage; add --es facts_screen members|invitations|scholarships|books|vans|analytics to open one of its screens)
 */
data class ScriptedLaunch(val email: String?, val password: String?, val tab: Int, val screen: String? = null)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as FactsApp).container
        val script = ScriptedLaunch(
            email = intent.getStringExtra("facts_email").takeIf { BuildConfig.DEBUG && savedInstanceState == null },
            password = intent.getStringExtra("facts_password"),
            tab = if (BuildConfig.DEBUG) intent.getIntExtra("facts_tab", 0) else 0,
            screen = intent.getStringExtra("facts_screen").takeIf { BuildConfig.DEBUG },
        )
        container.deepLink.value = intent.getStringExtra(DeepLink.EXTRA) ?: container.deepLink.value

        // A scripted login always starts from a clean session.
        if (script.email != null) container.tokens.token = null

        setContent {
            FactsTheme {
                CompositionLocalProvider(LocalContainer provides container) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        val session = viewModel { SessionViewModel(container) }
                        Root(session, script)
                    }
                }
            }
        }
    }

    /** A notification tapped while the app is already open (the activity is singleTop). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(DeepLink.EXTRA)?.let { (application as FactsApp).container.deepLink.value = it }
    }
}

@Composable
private fun Root(session: SessionViewModel, script: ScriptedLaunch) {
    val state by session.state.collectAsStateWithLifecycle()

    when (val current = state) {
        SessionState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        SessionState.SignedOut -> LoginScreen(session, script)
        is SessionState.Unreachable -> EmptyState(Icons.Default.WifiOff, stringResource(R.string.couldnt_connect), current.message) {
            Button(onClick = session::restore) { Text(stringResource(R.string.try_again)) }
        }
        // Every screen is scoped to the current program: rebuild them all when it changes.
        is SessionState.SignedIn -> key(current.user.currentProgram?.id) {
            MainTabs(current.user, session, initialTab = script.tab, initialScreen = script.screen)
        }
    }
}
