package app.froud.apkinject.core.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.froud.apkinject.InjectApkApp
import app.froud.apkinject.R

/**
 * Foreground service that keeps the analysis alive on Android 12+ where
 * background process death is aggressive. No business logic lives here.
 */
class AnalysisService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Analisis berjalan"
        startForeground(NOTIFICATION_ID, notification(text))
        return START_NOT_STICKY
    }

    private fun notification(text: String): Notification =
        NotificationCompat.Builder(this, InjectApkApp.CHANNEL_ANALYSIS)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("InjectApk")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    companion object {
        private const val NOTIFICATION_ID = 1002
        private const val EXTRA_TEXT = "text"

        fun start(context: Context, text: String) {
            val intent = Intent(context, AnalysisService::class.java).putExtra(EXTRA_TEXT, text)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, AnalysisService::class.java)) }
        }
    }
}
