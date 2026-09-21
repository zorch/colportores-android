package software.facts.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.R
import software.facts.app.core.ApiClient
import software.facts.app.core.TokenStore
import kotlin.coroutines.resume

/**
 * Keeps the server's idea of "which phone belongs to whom" current: the FCM token is sent after
 * every sign-in, on every launch with a session and whenever Firebase rotates it, and removed
 * before signing out. See MOBILE_PUSH_SETUP.md.
 */
class PushRegistrar(private val context: Context, private val api: ApiClient, private val tokens: TokenStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)

    /** False in a build without app/google-services.json: Firebase never starts and push is simply off. */
    private val available: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()

    /** The token the server currently has for this phone, so sign-out can remove exactly that one. */
    private var registered: String?
        get() = prefs.getString("registered_token", null)
        set(value) = prefs.edit().putString("registered_token", value).apply()

    /**
     * The channel pushes are posted on. Created up front so the system can use it while the app is
     * not running. HIGH so the notice appears as a banner, the way it does on iOS: these are few
     * (the server only sends one every 30 minutes per program) and each one asks for a decision.
     */
    fun createChannel() {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_updates_description)
            }
        )
    }

    /** Call after sign-in and on every launch with a session. Idempotent on the server. */
    suspend fun register() {
        if (!available || tokens.token == null) return
        val token = currentToken() ?: return
        send(token)
    }

    /** Firebase rotated the token (FirebaseMessagingService.onNewToken). */
    fun onNewToken(token: String) {
        if (tokens.token == null) return // nobody signed in: the next sign-in registers it
        scope.launch { send(token) }
    }

    /** Call BEFORE the logout request: removing a device needs the session that is about to end. */
    suspend fun unregister() {
        val token = registered ?: return
        runCatching { api.call { unregisterDevice(token) } }
        registered = null
    }

    /** The session died without a logout (401): there is no way to tell the server, only to forget locally. */
    fun forget() {
        registered = null
    }

    private suspend fun send(token: String) {
        val body = buildJsonObject {
            put("token", token)
            put("platform", "android")
        }
        runCatching { api.call { registerDevice(body) } }.onSuccess { registered = token }
    }

    private suspend fun currentToken(): String? = suspendCancellableCoroutine { continuation ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            continuation.resume(task.result.takeIf { task.isSuccessful })
        }
    }

    companion object {
        const val CHANNEL = "updates"
    }
}
