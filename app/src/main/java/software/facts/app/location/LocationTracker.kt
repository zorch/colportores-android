package software.facts.app.location

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import software.facts.app.core.ApiClient
import software.facts.app.core.ApiException
import java.time.Instant

/**
 * Field tracking. The server owns the on/off switch (`location_sharing`), so leaders see the
 * same state the phone does. While sharing is on, [LocationService] feeds GPS fixes in here;
 * they are queued in Room and uploaded in batches. Same protocol as LocationTracker.swift.
 */
class LocationTracker(
    private val context: Context,
    private val api: ApiClient,
    private val queue: PingQueue,
    private val now: () -> Instant = Instant::now,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("location", Context.MODE_PRIVATE)

    // Persisted so a service the system restarts after killing the process keeps recording.
    private val _sharing = MutableStateFlow(prefs.getBoolean("sharing", false))
    val sharing: StateFlow<Boolean> = _sharing

    private val _lastUploadAt = MutableStateFlow<Instant?>(null)
    val lastUploadAt: StateFlow<Instant?> = _lastUploadAt

    val queued: Flow<Int> = queue.count()

    /** refresh / setSharing / optOut never interleave: a stale GET must not undo a PUT that is in flight. */
    private val switching = Mutex()
    private val flushing = Mutex()
    private var lastFlushAttempt = Instant.MIN
    private var lastQueuedAt = 0L

    /** Set by the running [LocationService]. */
    @Volatile
    internal var service: LocationService? = null

    /** The user opted out but the server hasn't heard yet (offline). Their choice wins over the server's stale switch. */
    private var optOutPending: Boolean
        get() = prefs.getBoolean("opt_out_pending", false)
        set(value) = prefs.edit().putBoolean("opt_out_pending", value).apply()

    val hasPermission: Boolean
        get() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun setSharingState(value: Boolean) {
        _sharing.value = value
        prefs.edit().putBoolean("sharing", value).apply()
    }

    /** Syncs with the server and resumes tracking after a relaunch. Call it from the foreground only. */
    suspend fun refresh() = switching.withLock {
        try {
            if (optOutPending) {
                sendSharing(false)
                return
            }
            setSharingState(api.call { location() }.sharing)
        } catch (e: ApiException) {
            return
        }
        if (_sharing.value) {
            start()
            flushIfDue()
        } else {
            stop(discardQueue = false)
        }
    }

    suspend fun setSharing(enabled: Boolean) = switching.withLock {
        if (enabled) {
            optOutPending = false
            sendSharing(true)
            if (_sharing.value) start()
        } else {
            optOutLocked()
        }
    }

    /**
     * Turning sharing off takes effect on the phone first — GPS stops and queued fixes are dropped
     * (fixes taken before opting out are never uploaded afterwards) — and then tells the server.
     */
    private suspend fun optOutLocked() {
        setSharingState(false)
        stop(discardQueue = true)
        optOutPending = true
        try {
            sendSharing(false)
        } catch (e: ApiException) {
            // Offline: refresh() retries before it trusts the server's switch again.
        }
    }

    fun optOutFromNotification() {
        scope.launch { switching.withLock { optOutLocked() } }
    }

    private suspend fun sendSharing(enabled: Boolean) {
        setSharingState(api.call { setSharing(buildJsonObject { put("enabled", enabled) }) }.sharing)
        if (!enabled) optOutPending = false
    }

    /** Safe to call from any thread (sign-out can come from a 401 on a network thread). */
    fun stop(discardQueue: Boolean) {
        // Not stopService(): stopping a service whose startForegroundService() is still pending crashes the app.
        // A pending start notices `sharing` is off in onStartCommand and stops itself.
        service?.stopSelf()
        if (discardQueue) scope.launch { queue.clear() }
    }

    /** Sign-out: nothing from this account may be uploaded or resumed later. */
    fun reset() {
        setSharingState(false)
        _lastUploadAt.value = null
        optOutPending = false
        stop(discardQueue = true)
    }

    private fun start() {
        if (!hasPermission) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, LocationService::class.java))
        } catch (e: IllegalStateException) {
            // Not in the foreground (ForegroundServiceStartNotAllowedException): the next refresh() from the UI starts it.
        }
    }

    // Called by LocationService

    fun onLocations(locations: List<Location>) {
        scope.launch {
            locations.forEach { enqueue(it) }
            flushIfDue()
        }
    }

    private suspend fun enqueue(location: Location) {
        if (!_sharing.value || !acceptable(location.hasAccuracy(), location.accuracy, location.time, lastQueuedAt)) return
        lastQueuedAt = location.time
        queue.add(Ping(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracy = location.accuracy,
            recordedAt = Instant.ofEpochMilli(location.time).toString(),
        ))
        queue.trim(MAX_QUEUED)
    }

    private suspend fun flushIfDue() {
        if (!flushing.tryLock()) return
        try {
            val due = _lastUploadAt.value == null || now().epochSecond - lastFlushAttempt.epochSecond >= SECONDS_BETWEEN_UPLOADS
            val batch = if (due) queue.oldest(BATCH_SIZE) else emptyList()
            if (batch.isEmpty()) return
            lastFlushAttempt = now()

            val body = buildJsonObject {
                putJsonArray("points") {
                    batch.forEach { ping ->
                        addJsonObject {
                            put("latitude", ping.latitude)
                            put("longitude", ping.longitude)
                            put("accuracy", ping.accuracy)
                            put("recorded_at", ping.recordedAt)
                        }
                    }
                }
            }
            try {
                api.call { pings(body) }
                queue.remove(batch.map { it.id }) // only a 2xx removes fixes from the queue
                _lastUploadAt.value = now()
            } catch (e: ApiException) {
                if (e.isConflict) {
                    setSharingState(false) // switched off from the web or another device
                    stop(discardQueue = true)
                }
                // Offline or server error: keep the queue, retry on a later fix.
            }
        } finally {
            flushing.unlock()
        }
    }

    companion object {
        /** Matches the server: it stores at most one point every 20 s. */
        const val SECONDS_BETWEEN_POINTS = 20L
        const val SECONDS_BETWEEN_UPLOADS = 60L
        const val MAX_ACCURACY_METERS = 100f
        const val BATCH_SIZE = 200
        const val MAX_QUEUED = 1000

        internal fun acceptable(hasAccuracy: Boolean, accuracy: Float, timeMillis: Long, lastQueuedMillis: Long): Boolean =
            hasAccuracy && accuracy <= MAX_ACCURACY_METERS && timeMillis - lastQueuedMillis >= SECONDS_BETWEEN_POINTS * 1000
    }
}
