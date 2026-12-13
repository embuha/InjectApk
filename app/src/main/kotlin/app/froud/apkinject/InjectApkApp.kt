package app.froud.apkinject

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import app.froud.apkinject.core.permission.ShizukuPermissionGate
import app.froud.apkinject.core.storage.ResultsStore
import app.froud.apkinject.data.history.HistoryDao
import app.froud.apkinject.data.history.HistoryDatabase
import app.froud.apkinject.data.rebuild.SigningIdentity
import app.froud.apkinject.data.shizuku.ShellExecutor
import app.froud.apkinject.nativebridge.EngineBridge

class InjectApkApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ANALYSIS,
            "Analisis APK",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Status proses analisis dan injeksi"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ANALYSIS = "analysis"
    }
}

class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val preferences by lazy { appContext.getSharedPreferences("injectapk", Context.MODE_PRIVATE) }

    val database by lazy { HistoryDatabase.create(appContext) }
    val historyDao: HistoryDao by lazy { database.historyDao() }

    val resultsStore by lazy { ResultsStore(appContext) }
    val shizukuGate by lazy { ShizukuPermissionGate() }
    val shell by lazy { ShellExecutor(shizukuGate) }
    val engine by lazy { EngineBridge() }
    val signingIdentity by lazy { SigningIdentity(appContext) }

    var onboardingCompleted: Boolean
        get() = preferences.getBoolean(KEY_ONBOARDING, false)
        set(value) = preferences.edit().putBoolean(KEY_ONBOARDING, value).apply()

    companion object {
        private const val KEY_ONBOARDING = "onboarding_completed"
    }
}
