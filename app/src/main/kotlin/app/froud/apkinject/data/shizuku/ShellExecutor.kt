package app.froud.apkinject.data.shizuku

import app.froud.apkinject.core.permission.ShizukuPermissionGate
import app.froud.apkinject.core.util.Log
import rikka.shizuku.Shizuku
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

data class ShellResult(val exitCode: Int, val stdout: String, val stderr: String) {
    val succeeded: Boolean get() = exitCode == 0
    val combined: String get() = buildString {
        if (stdout.isNotBlank()) appendLine(stdout.trim())
        if (stderr.isNotBlank()) appendLine(stderr.trim())
    }.trim()
}

/**
 * Runs commands through the Shizuku shell when available, otherwise falls back
 * to an unprivileged local process (only useful for binaries the app may exec).
 */
class ShellExecutor(private val gate: ShizukuPermissionGate) {

    fun isPrivileged(): Boolean = gate.hasPermission()

    fun exec(command: String, timeoutMs: Long = 30_000L): ShellResult = runCatching {
        val process = start(command)
        val stdout = StringBuilder()
        val stderr = StringBuilder()

        val outThread = Thread { process.inputStream.bufferedReader().forEachLine { stdout.appendLine(it) } }
        val errThread = Thread { process.errorStream.bufferedReader().forEachLine { stderr.appendLine(it) } }
        outThread.start()
        errThread.start()

        val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroy()
            outThread.join(500)
            errThread.join(500)
            return ShellResult(-1, stdout.toString(), "timeout after ${timeoutMs}ms")
        }
        outThread.join(1000)
        errThread.join(1000)
        ShellResult(process.exitValue(), stdout.toString(), stderr.toString())
    }.getOrElse {
        Log.w("shell exec failed: $command", it)
        ShellResult(-1, "", it.message.orEmpty())
    }

    fun start(command: String): Process {
        if (gate.hasPermission()) {
            return Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        }
        return ProcessBuilder("sh", "-c", command).redirectErrorStream(false).start()
    }

    fun copyToAppPrivate(sourcePath: String, destination: File): Boolean {
        destination.parentFile?.mkdirs()
        return runCatching {
            val process = start("cat '$sourcePath'")
            process.inputStream.use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
            process.waitFor(60, TimeUnit.SECONDS)
            process.exitValue() == 0 && destination.length() > 0
        }.getOrDefault(false)
    }

    fun readText(command: String): String = exec(command).stdout

    fun bytes(command: String): ByteArray = runCatching {
        val process = start(command)
        val buffer = ByteArrayOutputStream()
        process.inputStream.use { it.copyTo(buffer) }
        process.waitFor(60, TimeUnit.SECONDS)
        buffer.toByteArray()
    }.getOrDefault(ByteArray(0))
}
