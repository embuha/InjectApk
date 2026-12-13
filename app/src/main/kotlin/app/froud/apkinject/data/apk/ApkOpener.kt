package app.froud.apkinject.data.apk

import android.content.Context
import android.net.Uri
import app.froud.apkinject.core.util.Log
import app.froud.apkinject.domain.model.ApkTarget
import java.io.File

/**
 * Resolves an incoming `content://` URI into a real file inside the app cache.
 * The original document is never modified.
 */
class ApkOpener(private val context: Context) {

    fun materialize(uri: Uri, displayName: String?): File? = runCatching {
        val name = displayName
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "target.apk"
        val directory = File(context.cacheDir, "incoming").apply { mkdirs() }
        val destination = File(directory, sanitize(name))
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "cannot open $uri" }
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        destination
    }.onFailure { Log.e("cannot materialize $uri", it) }.getOrNull()

    fun targetFor(file: File, packageName: String, label: String, installed: Boolean): ApkTarget =
        ApkTarget(
            path = file.absolutePath,
            packageName = packageName,
            label = label,
            installed = installed,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
        )

    private fun sanitize(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "target.apk" }
}
