package app.froud.apkcore.axml

/**
 * Index-preserving binary XML model. Chunks keep string-pool indices instead of
 * resolved text so the document can be re-serialized without re-encoding the
 * whole XML tree — attribute order, namespaces and typed values survive.
 */
class AxmlDocument(
    val strings: MutableList<String>,
    val attributeResources: HashMap<Int, Int>,
    val chunks: MutableList<AxmlChunk>,
) {
    fun string(index: Int): String? = strings.getOrNull(index)

    /** Adds [value] to the pool when missing and returns its index. */
    fun intern(value: String): Int {
        val existing = strings.indexOf(value)
        if (existing >= 0) return existing
        strings.add(value)
        return strings.lastIndex
    }

    fun findStartElement(name: String): AxmlChunk.StartElement? =
        chunks.filterIsInstance<AxmlChunk.StartElement>().firstOrNull { strings.getOrNull(it.nameIndex) == name }

    fun elements(): List<AxmlChunk.StartElement> = chunks.filterIsInstance<AxmlChunk.StartElement>()
}

sealed interface AxmlChunk {
    val lineNumber: Int
    val commentIndex: Int

    data class NamespaceStart(
        override val lineNumber: Int,
        override val commentIndex: Int,
        val prefixIndex: Int,
        val uriIndex: Int,
    ) : AxmlChunk

    data class NamespaceEnd(
        override val lineNumber: Int,
        override val commentIndex: Int,
        val prefixIndex: Int,
        val uriIndex: Int,
    ) : AxmlChunk

    data class StartElement(
        override val lineNumber: Int,
        override val commentIndex: Int,
        val namespaceIndex: Int,
        val nameIndex: Int,
        val attributes: MutableList<AxmlAttribute>,
        val idIndex: Int = 0,
        val classIndex: Int = 0,
        val styleIndex: Int = 0,
    ) : AxmlChunk {
        fun attribute(name: String, document: AxmlDocument): AxmlAttribute? =
            attributes.firstOrNull {
                document.strings.getOrNull(it.nameIndex) == name &&
                    document.strings.getOrNull(it.namespaceIndex) == ANDROID_NS
            }
    }

    data class EndElement(
        override val lineNumber: Int,
        override val commentIndex: Int,
        val namespaceIndex: Int,
        val nameIndex: Int,
    ) : AxmlChunk

    data class Cdata(
        override val lineNumber: Int,
        override val commentIndex: Int,
        val dataIndex: Int,
        val valueType: Int,
        val valueData: Int,
    ) : AxmlChunk

    companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }
}

data class AxmlAttribute(
    val namespaceIndex: Int,
    val nameIndex: Int,
    val rawValueIndex: Int,
    val valueType: Int,
    val valueData: Int,
)

object AxmlValueType {
    const val TYPE_REFERENCE = 0x01
    const val TYPE_STRING = 0x03
    const val TYPE_INT_DEC = 0x10
    const val TYPE_INT_BOOLEAN = 0x12
}

object AndroidAttr {
    const val NAME = 0x01010003
    const val DEBUGGABLE = 0x0101000f
    const val EXTRACT_NATIVE_LIBS = 0x010104ea
    const val ALLOW_BACKUP = 0x01010280
}
