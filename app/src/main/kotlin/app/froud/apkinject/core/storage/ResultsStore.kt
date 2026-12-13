package app.froud.apkinject.core.storage

import android.content.Context
import android.os.Build
import android.os.Environment
import app.froud.apkinject.core.util.Log
import java.io.File
import java.io.IOException

/**
 * Owns everything written to `/storage/emulated/0/InjectApk-Results/`.
 * Writes are atomic: content goes to a sibling `.tmp` file first, then is
 * renamed, so a killed process never leaves a half-written report.
 */
class ResultsStore(private val context: Context) {

    val root: File
        get() = File(Environment.getExternalStorageDirectory(), DIRECTORY_NAME)

    fun isWritable(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false) ||
                root.canWrite() ||
                root.mkdirs()
        } else {
            root.exists() || root.mkdirs() || root.canWrite()
        }

    fun ensureReady(): Boolean {
        val directory = root
        if (!directory.exists() && !directory.mkdirs()) {
            Log.w("cannot create ${directory.absolutePath}")
            return false
        }
        return directory.canWrite()
    }

    fun reportFile(packageName: String): File = File(root, "log.${sanitize(packageName)}.md")

    fun rebuildFile(sourceName: String, suffix: String = "-injected"): File {
        val base = sourceName.substringBeforeLast('.', sourceName)
        return File(root, "$base$suffix.apk")
    }

    fun mergedFile(sourceName: String): File {
        val base = sourceName.substringBeforeLast('.', sourceName)
        return File(root, "$base-merged.apk")
    }

    fun writeReport(packageName: String, content: String): File {
        ensureReady()
        val target = reportFile(packageName)
        writeAtomically(target, content.toByteArray(Charsets.UTF_8))
        return target
    }

    fun writeBinary(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        writeAtomically(target, bytes)
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "${target.name}.tmp")
        try {
            temporary.writeBytes(bytes)
            if (target.exists() && !target.delete()) {
                throw IOException("cannot replace ${target.absolutePath}")
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
        } catch (error: IOException) {
            temporary.delete()
            throw error
        }
    }

    fun listing(): List<File> =
        root.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()

    private fun sanitize(value: String): String = value.replace(Regex("[^A-Za-z0-9._-]"), "_")

    companion object {
        const val DIRECTORY_NAME = "InjectApk-Results"
    }
}
