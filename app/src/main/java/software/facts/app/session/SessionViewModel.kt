package software.facts.app.session

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import software.facts.app.AppContainer
import software.facts.app.R
import software.facts.app.core.ApiException
import software.facts.app.core.Program
import software.facts.app.core.User

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    /** A token is saved but the server couldn't be reached: stay signed in and offer a retry. */
    data class Unreachable(val message: String) : SessionState
    data class SignedIn(val user: User) : SessionState
}

class SessionViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state

    private val _notice = MutableStateFlow<Int?>(null)
    /** A one-off message for the login screen, such as the confirmation after deleting the account. */
    val notice: StateFlow<Int?> = _notice

    private val api get() = container.api

    init {
        api.onUnauthorized = ::clear
        restore()
    }

    /** Restores the saved token on launch. Offline keeps the user signed in: only a 401 signs out. */
    fun restore() {
        if (container.tokens.token == null) {
            _state.value = SessionState.SignedOut
            return
        }
        _state.value = SessionState.Loading
        viewModelScope.launch {
            try {
                _state.value = SessionState.SignedIn(api.call { me() }.data)
                afterSignIn()
            } catch (e: ApiException) {
                if (e.status != 401) _state.value = SessionState.Unreachable(e.message)
            }
        }
    }

    suspend fun signIn(email: String, password: String) {
        val response = api.call {
            login(buildJsonObject {
                put("email", email)
                put("password", password)
                put("device_name", "${Build.MANUFACTURER} ${Build.MODEL}")
            })
        }
        container.tokens.token = response.token
        _state.value = SessionState.SignedIn(response.user)
        afterSignIn()
    }

    /**
     * Resuming tracking and registering for push are session work, not screen work: signing in
     * disposes the login screen, and with it any coroutine started from there. They run here, on
     * the session's own scope, or a slow request would be cancelled halfway.
     */
    private fun afterSignIn() = viewModelScope.launch {
        container.tracker.refresh()
        container.push.register()
    }

    suspend fun switchProgram(program: Program) {
        _state.value = SessionState.SignedIn(api.call { switchProgram(buildJsonObject { put("program_id", program.id) }) }.data)
    }

    suspend fun updateProfile(body: JsonObject) {
        _state.value = SessionState.SignedIn(api.call { updateMe(body) }.data)
    }

    suspend fun uploadAvatar(jpeg: ByteArray) {
        val part = MultipartBody.Part.createFormData("photo", "avatar.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
        _state.value = SessionState.SignedIn(api.call { uploadAvatar(part) }.data)
    }

    /**
     * The rest of the app reads the program's status from the user: call this after changing it.
     * If the current program itself changed (a new one was created), every screen is rebuilt.
     */
    suspend fun reloadUser() {
        runCatching { api.call { me() } }.onSuccess { _state.value = SessionState.SignedIn(it.data) }
    }

    /** Same reason as [afterSignIn]: the screen that asked is gone before the requests finish. */
    fun signOut() = viewModelScope.launch {
        container.push.unregister() // needs the session that logout is about to end
        runCatching { api.call { logout() } }
        clear()
    }

    /**
     * Deletes the account on the server, which also revokes every token and push registration
     * there, then forgets this session locally. A wrong password throws for the screen to show.
     */
    suspend fun deleteAccount(password: String) {
        api.call { deleteAccount(buildJsonObject { put("password", password) }) }
        clear()
        _notice.value = R.string.your_account_was_deleted
    }

    fun dismissNotice() {
        _notice.value = null
    }

    /** Drops the session without calling the API (scripted debug launches start clean). */
    fun clear() {
        container.tracker.reset()
        container.push.forget()
        container.tokens.token = null
        _state.value = SessionState.SignedOut
    }
}
