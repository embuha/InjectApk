package app.froud.apkinject.data.shizuku

import app.froud.apkinject.core.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Streams `logcat` through the privileged shell, filtering by package where the
 * platform supports it. Returns collected lines plus whether any FATAL
 * EXCEPTION block was seen.
 */
class LogcatStream(private val shell: ShellExecutor) {

    fun isPrivileged(): Boolean = shell.isPrivileged()

    data class Capture(val lines: List<String>, val crashed: Boolean, val pid: Int?) {
        val text: String get() = lines.joinToString("\n")
    }

    suspend fun capture(packageName: String, durationMs: Long, onLine: (String) -> Unit = {}): Capture =
        withContext(Dispatchers.IO) {
            if (!shell.isPrivileged()) return@withContext Capture(emptyList(), false, null)

            val pid = resolvePid(packageName)
            val filter = if (pid != null) "--pid=$pid" else ""
            val command = "logcat -v threadtime $filter"
            val process = runCatching { shell.start(command) }.getOrElse {
                Log.w("cannot start logcat", it)
                return@withContext Capture(emptyList(), false, pid)
            }

            val lines = mutableListOf<String>()
            val reader = process.inputStream.bufferedReader()
            val deadline = System.currentTimeMillis() + durationMs
            try {
                while (System.currentTimeMillis() < deadline) {
                    if (!reader.ready()) {
                        Thread.sleep(50)
                        continue
                    }
                    val line = reader.readLine() ?: break
                    lines += line
                    onLine(line)
                }
            } catch (error: Exception) {
                Log.w("logcat read stopped", error)
            } finally {
                runCatching {
                    process.destroy()
                    if (!process.waitFor(1, TimeUnit.SECONDS)) process.destroyForcibly()
                }
            }

            Capture(lines, lines.any { it.contains("FATAL EXCEPTION") }, pid)
        }

    suspend fun resolvePid(packageName: String): Int? = withContext(Dispatchers.IO) {
        val result = shell.exec("pidof $packageName", 5_000L)
        result.stdout.trim().split(' ').firstOrNull()?.toIntOrNull()
    }

    suspend fun launch(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val result = shell.exec("monkey -p $packageName -c android.intent.category.LAUNCHER 1", 15_000L)
        result.stdout.contains("Events injected: 1")
    }

    suspend fun forceStop(packageName: String) = withContext(Dispatchers.IO) {
        shell.exec("am force-stop $packageName", 10_000L)
    }
}
