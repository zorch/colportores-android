package software.facts.app

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import software.facts.app.core.ApiClient
import software.facts.app.core.TokenStore
import software.facts.app.location.LocationTracker
import software.facts.app.location.PingDatabase
import software.facts.app.push.PushRegistrar

/** Manual dependency container: the app is ~10 screens, so no DI framework. */
class AppContainer(app: Application) {
    val tokens = TokenStore(app)
    val api = ApiClient(tokens, app::getString)
    val tracker = LocationTracker(app, api, PingDatabase.open(app).queue())
    val push = PushRegistrar(app, api, tokens)

    /** `screen` of the push the user tapped, until the tabs have opened it. */
    val deepLink = MutableStateFlow<String?>(null)
}

class FactsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.push.createChannel()
    }
}
