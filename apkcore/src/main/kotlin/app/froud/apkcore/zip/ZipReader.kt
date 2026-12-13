package app.froud.apkcore.zip

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Read-only view over an APK. Wraps [ZipFile] so callers can list entries and
 * pull individual payloads without unpacking the archive to disk.
 */
class ZipReader(private val file: File) : Closeable {

    private val zip: ZipFile = ZipFile(file)

    fun names(): List<String> = zip.entries().asSequence().map { it.name }.toList()

    fun entries(): List<ZipEntry> = zip.entries().asSequence().toList()

    fun contains(name: String): Boolean = zip.getEntry(name) != null

    fun size(name: String): Long = zip.getEntry(name)?.size ?: -1L

    fun read(name: String): ByteArray? {
        val entry = zip.getEntry(name) ?: return null
        if (entry.isDirectory) return ByteArray(0)
        return zip.getInputStream(entry).use { input ->
            val buffer = ByteArrayOutputStream(entry.size.coerceAtLeast(0L).toInt().coerceAtMost(1 shl 20))
            input.copyTo(buffer)
            buffer.toByteArray()
        }
    }

    override fun close() = zip.close()
}
