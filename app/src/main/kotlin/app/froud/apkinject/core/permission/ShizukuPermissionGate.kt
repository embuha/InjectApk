package app.froud.apkinject.core.permission

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Thin wrapper around the Shizuku binder. Never throws: absence of Shizuku is a
 * normal state, not an error.
 */
class ShizukuPermissionGate {

    fun isBinderAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun hasPermission(): Boolean =
        isBinderAlive() && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

    fun requestPermission(requestCode: Int): Boolean = runCatching {
        if (!isBinderAlive()) return false
        Shizuku.requestPermission(requestCode)
        true
    }.getOrDefault(false)

    fun shouldShowRationale(): Boolean =
        runCatching { isBinderAlive() && Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)

    fun addBinderListener(listener: Shizuku.OnBinderReceivedListener, dead: Shizuku.OnBinderDeadListener) {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(listener)
            Shizuku.addBinderDeadListener(dead)
        }
    }

    fun removeBinderListeners(listener: Shizuku.OnBinderReceivedListener, dead: Shizuku.OnBinderDeadListener) {
        runCatching {
            Shizuku.removeBinderReceivedListener(listener)
            Shizuku.removeBinderDeadListener(dead)
        }
    }

    enum class State { ACTIVE, NOT_RUNNING, NOT_INSTALLED }

    fun state(context: Context): State = when {
        hasPermission() -> State.ACTIVE
        isBinderAlive() -> State.NOT_RUNNING
        isInstalled(context) -> State.NOT_RUNNING
        else -> State.NOT_INSTALLED
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val REQUEST_CODE = 4201
    }
}
