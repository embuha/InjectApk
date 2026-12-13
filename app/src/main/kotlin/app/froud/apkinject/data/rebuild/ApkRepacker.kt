package app.froud.apkinject.data.rebuild

import app.froud.apkcore.zip.ZipReader
import app.froud.apkcore.zip.ZipWriter
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry

/**
 * Rebuilds the archive without unpacking it: entries are streamed from the
 * source APK, the manifest is replaced, native libraries are re-added STORED and
 * page-aligned so Android can map them directly.
 */
class ApkRepacker {

    data class Result(val output: File, val entryCount: Int, val alignedLibraries: Int)

    fun repack(
        source: File,
        output: File,
        manifest: ByteArray,
        extraDex: Map<String, ByteArray> = emptyMap(),
    ): Result {
        output.parentFile?.mkdirs()
        var count = 0
        var aligned = 0

        ZipReader(source).use { reader ->
            val existing = reader.names()
            val replacedDex = extraDex.keys
            FileOutputStream(output).use { stream ->
                ZipWriter(stream).use { writer ->
                    for (entry in reader.entries()) {
                        if (entry.isDirectory) continue
                        val name = entry.name
                        if (name == "AndroidManifest.xml") continue
                        if (isSignatureFile(name)) continue
                        if (name in replacedDex) continue

                        val bytes = reader.read(name) ?: continue
                        when {
                            name.endsWith(".so") -> {
                                writer.addStored(name, bytes, LIBRARY_ALIGNMENT)
                                aligned++
                            }
                            name == "resources.arsc" -> writer.addStored(name, bytes, RESOURCE_ALIGNMENT)
                            else -> writer.addDeflated(name, bytes)
                        }
                        count++
                    }

                    writer.addDeflated("AndroidManifest.xml", manifest)
                    count++

                    extraDex.forEach { (name, bytes) ->
                        writer.addDeflated(name, bytes)
                        count++
                    }
                }
            }
            check(existing.isNotEmpty()) { "empty source apk" }
        }
        return Result(output, count, aligned)
    }

    private fun isSignatureFile(name: String): Boolean {
        if (!name.startsWith("META-INF/")) return false
        val upper = name.uppercase()
        return upper.endsWith(".SF") || upper.endsWith(".RSA") || upper.endsWith(".DSA") ||
            upper.endsWith(".EC") || upper == "META-INF/MANIFEST.MF"
    }

    companion object {
        const val LIBRARY_ALIGNMENT = 4096
        const val RESOURCE_ALIGNMENT = 4
    }
}
