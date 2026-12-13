package app.froud.apkinject.core.notification

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.froud.apkinject.InjectApkApp
import app.froud.apkinject.MainActivity
import app.froud.apkinject.R

/** Single fixed-id notification used for every long running analysis. */
class ProgressNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun notify(progress: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(context, InjectApkApp.CHANNEL_ANALYSIS)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .setContentIntent(intent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        manager?.notify(NOTIFICATION_ID, notification)
    }

    fun clear() = manager?.cancel(NOTIFICATION_ID)

    companion object {
        const val NOTIFICATION_ID = 1001
    }
}
