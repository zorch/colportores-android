package software.facts.app

import android.app.Application
import software.facts.app.core.ApiClient
import software.facts.app.core.TokenStore

/** Manual dependency container: the app is ~10 screens, so no DI framework. */
class AppContainer(app: Application) {
    val tokens = TokenStore(app)
    val api = ApiClient(tokens)
}

class FactsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
