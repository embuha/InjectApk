package app.froud.apkinject.data.antisplit

import app.froud.apkinject.data.apk.ManifestInfo
import java.io.File

data class SplitInfo(
    val file: File,
    val splitName: String,
    val packageName: String,
    val abis: List<String>,
    val isBase: Boolean,
    val manifest: ManifestInfo?,
)

/** Reads split metadata from each APK's manifest. */
class SplitResolver(private val manifestReader: app.froud.apkinject.data.apk.ManifestReader) {

    fun resolve(files: List<File>): List<SplitInfo> = files.mapNotNull { file ->
        val manifest = manifestReader.read(file) ?: return@mapNotNull null
        val name = splitNameOf(file)
        SplitInfo(
            file = file,
            splitName = name ?: "base",
            packageName = manifest.packageName,
            abis = abisOf(file),
            isBase = name == null,
            manifest = manifest,
        )
    }

    fun groupByPackage(files: List<File>): Map<String, List<SplitInfo>> =
        resolve(files).groupBy { it.packageName }

    private fun abisOf(file: File): List<String> = runCatching {
        app.froud.apkcore.zip.ZipReader(file).use { reader ->
            reader.names()
                .filter { it.startsWith("lib/") && it.endsWith(".so") }
                .mapNotNull { it.split('/').getOrNull(1) }
                .distinct()
        }
    }.getOrDefault(emptyList())

    private fun splitNameOf(file: File): String? = runCatching {
        app.froud.apkcore.zip.ZipReader(file).use { reader ->
            val bytes = reader.read("AndroidManifest.xml") ?: return null
            val document = app.froud.apkcore.axml.AxmlParser.parse(bytes)
            val root = document.findStartElement("manifest") ?: return null
            val attribute = root.attributes.firstOrNull {
                document.strings.getOrNull(it.nameIndex) == "split" && it.namespaceIndex < 0
            } ?: return null
            document.strings.getOrNull(attribute.rawValueIndex)
        }
    }.getOrNull()
}
