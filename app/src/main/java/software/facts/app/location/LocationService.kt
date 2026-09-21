package software.facts.app.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import software.facts.app.FactsApp
import software.facts.app.MainActivity
import software.facts.app.R

/**
 * Keeps GPS running after the user leaves the app. It is a foreground service of type "location",
 * started from the UI when the user turns sharing on, with a persistent notification — Android's
 * counterpart of the blue indicator on iOS — so "while in use" permission is enough.
 */
class LocationService : Service() {
    private lateinit var client: FusedLocationProviderClient
    private val tracker get() = (application as FactsApp).container.tracker
    private var updating = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) = tracker.onLocations(result.locations)
    }

    override fun onCreate() {
        super.onCreate()
        client = LocationServices.getFusedLocationProviderClient(this)
        tracker.service = this
    }

    @SuppressLint("MissingPermission") // LocationTracker.start() checks it; a revoked permission lands in the catch below
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            tracker.optOutFromNotification() // stops this service
            return START_NOT_STICKY
        }
        try {
            // Always first: startForegroundService() must be answered even when we are about to stop.
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
            if (!tracker.sharing.value) {
                stopSelf()
                return START_NOT_STICKY
            }
            if (!updating) {
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LocationTracker.SECONDS_BETWEEN_POINTS * 1000)
                    .setMinUpdateDistanceMeters(15f)
                    .build()
                client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                updating = true
            }
        } catch (e: SecurityException) {
            // Permission revoked, or restarted by the system without foreground access: the Location screen explains.
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        tracker.service = null
        client.removeLocationUpdates(callback)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_location), NotificationManager.IMPORTANCE_LOW).apply {
                description = getString(R.string.channel_location_description)
            }
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, LocationService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_location)
            .setContentTitle(getString(R.string.sharing_notification_title))
            .setContentText(getString(R.string.sharing_notification_text))
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .addAction(0, getString(R.string.stop), stop)
            .build()
    }

    private companion object {
        const val CHANNEL = "location"
        const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "software.facts.app.STOP_SHARING"
    }
}
