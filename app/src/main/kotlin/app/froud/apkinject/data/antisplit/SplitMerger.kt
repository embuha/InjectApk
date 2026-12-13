package app.froud.apkinject.data.antisplit

import app.froud.apkcore.zip.ZipReader
import app.froud.apkcore.zip.ZipWriter
import app.froud.apkinject.core.util.Log
import app.froud.apkinject.data.rebuild.ApkRepacker
import java.io.File
import java.io.FileOutputStream

/**
 * Merges configuration splits into the base APK. Native libraries from ABI
 * splits and loose assets are combined; resource tables cannot be merged without
 * aapt2, so `resources.arsc` is taken from the base APK only.
 */
class SplitMerger {

    data class Result(
        val output: File,
        val mergedAbis: List<String>,
        val skipped: List<String>,
    )

    fun merge(base: File, splits: List<File>, output: File): Result {
        val baseNames = runCatching { ZipReader(base).use { it.names().toSet() } }.getOrDefault(emptySet())
        val mergedAbis = mutableSetOf<String>()
        val skipped = mutableListOf<String>()

        val splitEntries = linkedMapOf<String, ByteArray>()
        for (split in splits) {
            runCatching {
                ZipReader(split).use { reader ->
                    for (name in reader.names()) {
                        if (name == "AndroidManifest.xml") continue
                        if (name.startsWith("META-INF/")) continue
                        if (name == "resources.arsc") {
                            skipped += "${split.name}: resources.arsc tidak digabung"
                            continue
                        }
                        if (name.endsWith(".dex")) {
                            skipped += "${split.name}: $name diabaikan"
                            continue
                        }
                        if (name in baseNames) continue
                        val bytes = reader.read(name) ?: continue
                        if (name.startsWith("lib/")) {
                            name.split('/').getOrNull(1)?.let { mergedAbis += it }
                        }
                        splitEntries[name] = bytes
                    }
                }
            }.onFailure { Log.w("cannot read split ${split.name}", it) }
        }

        output.parentFile?.mkdirs()
        FileOutputStream(output).use { stream ->
            ZipWriter(stream).use { writer ->
                ZipReader(base).use { reader ->
                    for (entry in reader.entries()) {
                        if (entry.isDirectory) continue
                        val name = entry.name
                        if (name == "AndroidManifest.xml") continue
                        if (name in splitEntries) continue
                        val bytes = reader.read(name) ?: continue
                        when {
                            name.endsWith(".so") -> writer.addStored(name, bytes, ApkRepacker.LIBRARY_ALIGNMENT)
                            name == "resources.arsc" -> writer.addStored(name, bytes, ApkRepacker.RESOURCE_ALIGNMENT)
                            else -> writer.addDeflated(name, bytes)
                        }
                    }
                    val manifest = reader.read("AndroidManifest.xml")
                    if (manifest != null) writer.addDeflated("AndroidManifest.xml", manifest)
                }
                splitEntries.forEach { (name, bytes) ->
                    when {
                        name.endsWith(".so") -> writer.addStored(name, bytes, ApkRepacker.LIBRARY_ALIGNMENT)
                        else -> writer.addDeflated(name, bytes)
                    }
                }
            }
        }

        return Result(output, mergedAbis.sorted(), skipped)
    }
}
