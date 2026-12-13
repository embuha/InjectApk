package app.froud.apkinject.data.apk

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import app.froud.apkinject.core.util.Log
import app.froud.apkinject.data.shizuku.ShellExecutor
import java.io.File

/**
 * Lists launchable packages and exports their installed APKs. `ApplicationInfo`
 * source paths are world-readable, so no privilege is needed for the base APK;
 * Shizuku is only used when the direct read fails.
 */
class InstalledAppSource(
    private val context: Context,
    private val shell: ShellExecutor,
) {

    data class Entry(
        val packageName: String,
        val label: String,
        val apkPath: String,
    )

    fun listLaunchable(): List<Entry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = packageManager.queryIntentActivities(intent, 0)
        return resolved
            .asSequence()
            .filter { it.activityInfo?.applicationInfo != null }
            .map {
                Entry(
                    packageName = it.activityInfo.packageName,
                    label = it.loadLabel(packageManager).toString(),
                    apkPath = it.activityInfo.applicationInfo.sourceDir,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun exportApk(packageName: String, destinationDir: File): File? {
        destinationDir.mkdirs()
        val destination = File(destinationDir, "${packageName}.apk")

        val direct = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            File(info.sourceDir).copyTo(destination, overwrite = true)
            destination.length() > 0
        }.getOrDefault(false)
        if (direct) return destination

        val paths = shell.exec("pm path $packageName", 10_000).stdout
            .lineSequence()
            .map { it.removePrefix("package:") }
            .filter { it.endsWith("base.apk") }
            .firstOrNull()
            ?: return null
        return if (shell.copyToAppPrivate(paths, destination)) destination else null
    }

    private val packageManager: PackageManager get() = context.packageManager

    companion object {
        @Suppress("unused")
        private const val TAG = "InstalledAppSource"

        fun logFailure(error: Throwable) = Log.w("installed app lookup failed", error)
    }
}
