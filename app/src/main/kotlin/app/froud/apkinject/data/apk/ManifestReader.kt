package app.froud.apkinject.data.apk

import app.froud.apkcore.axml.AxmlChunk
import app.froud.apkcore.axml.AxmlDocument
import app.froud.apkcore.axml.AxmlParser
import app.froud.apkcore.axml.AxmlValueType
import app.froud.apkcore.zip.ZipReader
import java.io.File

data class ManifestInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val applicationClass: String,
    val permissions: List<String>,
    val activities: Int,
    val services: Int,
    val receivers: Int,
    val providers: Int,
    val debuggable: Boolean,
)

/** Reads the binary manifest without unpacking the APK to disk. */
class ManifestReader {

    fun read(file: File): ManifestInfo? = runCatching {
        ZipReader(file).use { zip ->
            val bytes = zip.read("AndroidManifest.xml") ?: return null
            val document = AxmlParser.parse(bytes)
            build(document)
        }
    }.getOrNull()

    fun readBytes(bytes: ByteArray): ManifestInfo? = runCatching {
        build(AxmlParser.parse(bytes))
    }.getOrNull()

    private fun build(document: AxmlDocument): ManifestInfo? {
        val manifest = document.findStartElement("manifest") ?: return null
        val packageName = manifest.stringValue(document, "package", Namespace.NONE).orEmpty()

        val usesSdk = document.findStartElement("uses-sdk")
        val minSdk = usesSdk?.intValue(document, "minSdkVersion") ?: 21
        val targetSdk = usesSdk?.intValue(document, "targetSdkVersion") ?: minSdk

        val application = document.findStartElement("application")
        var applicationClass = application?.stringValue(document, "name").orEmpty()
        if (applicationClass.startsWith(".")) {
            applicationClass = packageName + applicationClass
        }
        val debuggable = application?.boolValue(document, "debuggable") ?: false

        val permissions = document.elements()
            .filter { document.strings.getOrNull(it.nameIndex) == "uses-permission" }
            .mapNotNull { it.stringValue(document, "name") }
            .distinct()

        fun count(tag: String) = document.elements().count { document.strings.getOrNull(it.nameIndex) == tag }

        return ManifestInfo(
            packageName = packageName,
            versionName = manifest.stringValue(document, "versionName").orEmpty(),
            versionCode = manifest.intValue(document, "versionCode")?.toLong() ?: 0L,
            minSdk = minSdk,
            targetSdk = targetSdk,
            applicationClass = applicationClass,
            permissions = permissions,
            activities = count("activity") + count("activity-alias"),
            services = count("service"),
            receivers = count("receiver"),
            providers = count("provider"),
            debuggable = debuggable,
        )
    }

    private enum class Namespace { NONE, ANDROID }

    private fun AxmlChunk.StartElement.attribute(document: AxmlDocument, name: String): app.froud.apkcore.axml.AxmlAttribute? =
        attributes.firstOrNull { document.strings.getOrNull(it.nameIndex) == name }

    private fun AxmlChunk.StartElement.stringValue(
        document: AxmlDocument,
        name: String,
        namespace: Namespace = Namespace.ANDROID,
    ): String? {
        val attribute = attributes.firstOrNull {
            document.strings.getOrNull(it.nameIndex) == name &&
                (namespace == Namespace.NONE ||
                    document.strings.getOrNull(it.namespaceIndex) == AxmlChunk.ANDROID_NS)
        } ?: return null
        if (attribute.rawValueIndex >= 0 && attribute.rawValueIndex != 0xFFFFFFFF.toInt()) {
            document.strings.getOrNull(attribute.rawValueIndex)?.let { return it }
        }
        return when (attribute.valueType) {
            AxmlValueType.TYPE_STRING -> document.strings.getOrNull(attribute.valueData)
            AxmlValueType.TYPE_INT_DEC -> attribute.valueData.toString()
            AxmlValueType.TYPE_INT_BOOLEAN -> (attribute.valueData != 0).toString()
            else -> null
        }
    }

    private fun AxmlChunk.StartElement.intValue(document: AxmlDocument, name: String): Int? {
        val attribute = attributes.firstOrNull {
            document.strings.getOrNull(it.nameIndex) == name &&
                document.strings.getOrNull(it.namespaceIndex) == AxmlChunk.ANDROID_NS
        } ?: return null
        if (attribute.valueType == AxmlValueType.TYPE_INT_DEC ||
            attribute.valueType == AxmlValueType.TYPE_INT_BOOLEAN
        ) {
            return attribute.valueData
        }
        val raw = document.strings.getOrNull(attribute.rawValueIndex) ?: return null
        return raw.toIntOrNull()
    }

    private fun AxmlChunk.StartElement.boolValue(document: AxmlDocument, name: String): Boolean {
        val attribute = attributes.firstOrNull {
            document.strings.getOrNull(it.nameIndex) == name &&
                document.strings.getOrNull(it.namespaceIndex) == AxmlChunk.ANDROID_NS
        } ?: return false
        return when (attribute.valueType) {
            AxmlValueType.TYPE_INT_BOOLEAN, AxmlValueType.TYPE_INT_DEC -> attribute.valueData != 0
            else -> document.strings.getOrNull(attribute.rawValueIndex)?.toBooleanStrictOrNull() ?: false
        }
    }
}
