package software.facts.app.push

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import software.facts.app.FactsApp
import software.facts.app.MainActivity
import software.facts.app.R

/**
 * While the app is in the background the system shows the push itself (channel, icon and color
 * come from the manifest) and a tap starts [MainActivity] with the message's data as extras.
 * This service covers the other half: a push that arrives while the app is open is shown too.
 */
class FactsMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        (application as FactsApp).container.push.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(DeepLink.EXTRA, message.data[DeepLink.EXTRA])
        val id = message.messageId?.hashCode() ?: System.currentTimeMillis().toInt()
        val tap = PendingIntent.getActivity(this, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        NotificationManagerCompat.from(this).notify(
            id,
            NotificationCompat.Builder(this, PushRegistrar.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_facts)
                .setColor(ContextCompat.getColor(this, R.color.brand))
                .setContentTitle(notification.title)
                .setContentText(notification.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
                .setAutoCancel(true)
                .setContentIntent(tap)
                .build(),
        )
    }
}
