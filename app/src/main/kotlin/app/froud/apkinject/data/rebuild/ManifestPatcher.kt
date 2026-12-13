package app.froud.apkinject.data.rebuild

import app.froud.apkcore.axml.AxmlAttribute
import app.froud.apkcore.axml.AxmlChunk
import app.froud.apkcore.axml.AxmlDocument
import app.froud.apkcore.axml.AxmlParser
import app.froud.apkcore.axml.AxmlValueType
import app.froud.apkcore.axml.AxmlWriter
import app.froud.apkcore.axml.AndroidAttr

/**
 * Rewrites the binary manifest in place (index-preserving). Only attributes are
 * touched: the rest of the XML — namespaces, ordering, resource ids — is left
 * byte-identical.
 */
class ManifestPatcher {

    data class PatchResult(val bytes: ByteArray, val changes: List<String>)

    fun setDebuggable(manifest: ByteArray, enabled: Boolean = true): PatchResult {
        val document = AxmlParser.parse(manifest)
        val application = document.findStartElement("application")
            ?: throw IllegalArgumentException("manifest has no <application>")

        val changes = mutableListOf<String>()
        val nameIndex = document.intern("debuggable")
        val namespaceIndex = document.intern(AxmlChunk.ANDROID_NS)
        document.attributeResources[nameIndex] = AndroidAttr.DEBUGGABLE

        val existing = application.attributes.firstOrNull { it.nameIndex == nameIndex }
        if (existing != null) {
            existing.let {
                application.attributes[application.attributes.indexOf(it)] = it.copy(
                    namespaceIndex = namespaceIndex,
                    rawValueIndex = -1,
                    valueType = AxmlValueType.TYPE_INT_BOOLEAN,
                    valueData = if (enabled) 1 else 0,
                )
            }
            changes += "android:debuggable disetel ke $enabled"
        } else {
            application.attributes.add(
                AxmlAttribute(
                    namespaceIndex = namespaceIndex,
                    nameIndex = nameIndex,
                    rawValueIndex = -1,
                    valueType = AxmlValueType.TYPE_INT_BOOLEAN,
                    valueData = if (enabled) 1 else 0,
                )
            )
            changes += "android:debuggable ditambahkan"
        }

        return PatchResult(AxmlWriter.write(document), changes)
    }

    fun packageName(manifest: ByteArray): String? {
        val document = AxmlParser.parse(manifest)
        val root = document.findStartElement("manifest") ?: return null
        val attribute = root.attributes.firstOrNull {
            document.strings.getOrNull(it.nameIndex) == "package" && it.namespaceIndex < 0
        } ?: return null
        return document.strings.getOrNull(attribute.rawValueIndex)
            ?: document.strings.getOrNull(attribute.valueData)
    }

    @Suppress("unused")
    private fun describe(document: AxmlDocument, chunk: AxmlChunk.StartElement): String =
        document.strings.getOrNull(chunk.nameIndex).orEmpty()
}
