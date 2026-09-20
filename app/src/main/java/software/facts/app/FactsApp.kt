package software.facts.app

import android.app.Application
import software.facts.app.core.ApiClient
import software.facts.app.core.TokenStore
import software.facts.app.location.LocationTracker
import software.facts.app.location.PingDatabase

/** Manual dependency container: the app is ~10 screens, so no DI framework. */
class AppContainer(app: Application) {
    val tokens = TokenStore(app)
    val api = ApiClient(tokens)
    val tracker = LocationTracker(app, api, PingDatabase.open(app).queue())
}

class FactsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
