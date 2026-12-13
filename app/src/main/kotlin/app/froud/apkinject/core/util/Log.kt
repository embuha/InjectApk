package app.froud.apkinject.core.util

import android.util.Log as AndroidLog

object Log {
    private const val TAG = "InjectApk"

    fun d(message: String) = AndroidLog.d(TAG, message)
    fun i(message: String) = AndroidLog.i(TAG, message)
    fun w(message: String, throwable: Throwable? = null) =
        if (throwable == null) AndroidLog.w(TAG, message) else AndroidLog.w(TAG, message, throwable)

    fun e(message: String, throwable: Throwable? = null) =
        if (throwable == null) AndroidLog.e(TAG, message) else AndroidLog.e(TAG, message, throwable)
}
