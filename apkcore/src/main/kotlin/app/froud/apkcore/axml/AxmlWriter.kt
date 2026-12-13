package app.froud.apkcore.axml

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Serializes an [AxmlDocument] back to binary XML. String indices are preserved,
 * so existing attributes keep pointing at the same pool entries.
 */
object AxmlWriter {

    fun write(document: AxmlDocument): ByteArray {
        val pool = buildStringPool(document.strings)
        val out = ByteArrayOutputStream()

        val chunks = ByteArrayOutputStream()
        chunks.writeStringPool(pool)
        chunks.writeResourceMap(document)
        document.chunks.forEach { chunks.writeChunk(it) }

        val chunkBytes = chunks.toByteArray()
        val total = 8 + chunkBytes.size
        val header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(0x0003)
        header.putShort(8)
        header.putInt(total)

        out.write(header.array())
        out.write(chunkBytes)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeStringPool(pool: StringPoolData) {
        val offsetTable = ByteArray(4 * pool.strings.size)
        val tableBuffer = ByteBuffer.wrap(offsetTable).order(ByteOrder.LITTLE_ENDIAN)
        pool.strings.forEachIndexed { index, _ ->
            tableBuffer.putInt(index * 4, pool.offsets[index])
        }

        val headerSize = 28
        val stringsStart = headerSize + offsetTable.size
        var size = stringsStart + pool.data.size
        size = (size + 3) and 0x03.inv()

        val header = ByteBuffer.allocate(headerSize).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(0x0001)
        header.putShort(headerSize)
        header.putInt(size)
        header.putInt(pool.strings.size)
        header.putInt(0)
        header.putInt(0x100)
        header.putInt(stringsStart)
        header.putInt(0)
        write(header.array())
        write(offsetTable)
        write(pool.data)
        repeat(size - stringsStart - pool.data.size) { write(0) }
    }

    private fun ByteArrayOutputStream.writeResourceMap(document: AxmlDocument) {
        if (document.attributeResources.isEmpty()) return
        val count = maxOf(document.strings.size, document.attributeResources.keys.maxOrNull()!! + 1)
        val size = 8 + count * 4
        val header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(0x0180)
        header.putShort(8)
        header.putInt(size)
        write(header.array())
        for (index in 0 until count) {
            val value = document.attributeResources[index] ?: 0
            write(
                byteArrayOf(
                    (value and 0xFF).toByte(),
                    ((value shr 8) and 0xFF).toByte(),
                    ((value shr 16) and 0xFF).toByte(),
                    ((value shr 24) and 0xFF).toByte(),
                )
            )
        }
    }

    private fun ByteArrayOutputStream.writeChunk(chunk: AxmlChunk) {
        when (chunk) {
            is AxmlChunk.NamespaceStart -> writeNamespace(0x0100, chunk.lineNumber, chunk.commentIndex, chunk.prefixIndex, chunk.uriIndex)
            is AxmlChunk.NamespaceEnd -> writeNamespace(0x0101, chunk.lineNumber, chunk.commentIndex, chunk.prefixIndex, chunk.uriIndex)
            is AxmlChunk.EndElement -> {
                val buffer = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                buffer.putShort(0x0103)
                buffer.putShort(16)
                buffer.putInt(24)
                buffer.putInt(chunk.lineNumber)
                buffer.putInt(chunk.commentIndex)
                buffer.putInt(chunk.namespaceIndex)
                buffer.putInt(chunk.nameIndex)
                write(buffer.array())
            }
            is AxmlChunk.Cdata -> {
                val buffer = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
                buffer.putShort(0x0104)
                buffer.putShort(16)
                buffer.putInt(28)
                buffer.putInt(chunk.lineNumber)
                buffer.putInt(chunk.commentIndex)
                buffer.putInt(chunk.dataIndex)
                buffer.putShort(8)
                buffer.put(0)
                buffer.put(chunk.valueType.toByte())
                buffer.putInt(chunk.valueData)
                write(buffer.array())
            }
            is AxmlChunk.StartElement -> {
                val count = chunk.attributes.size
                val size = 36 + count * 20
                val buffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
                buffer.putShort(0x0102)
                buffer.putShort(16)
                buffer.putInt(size)
                buffer.putInt(chunk.lineNumber)
                buffer.putInt(chunk.commentIndex)
                buffer.putInt(chunk.namespaceIndex)
                buffer.putInt(chunk.nameIndex)
                buffer.putShort(20)
                buffer.putShort(20)
                buffer.putShort(count.toShort())
                buffer.putShort(chunk.idIndex.toShort())
                buffer.putShort(chunk.classIndex.toShort())
                buffer.putShort(chunk.styleIndex.toShort())
                chunk.attributes.forEach { attribute ->
                    buffer.putInt(attribute.namespaceIndex)
                    buffer.putInt(attribute.nameIndex)
                    buffer.putInt(attribute.rawValueIndex)
                    buffer.putShort(8)
                    buffer.put(0)
                    buffer.put(attribute.valueType.toByte())
                    buffer.putInt(attribute.valueData)
                }
                write(buffer.array())
            }
        }
    }

    private fun ByteArrayOutputStream.writeNamespace(
        type: Int,
        lineNumber: Int,
        commentIndex: Int,
        prefixIndex: Int,
        uriIndex: Int,
    ) {
        val buffer = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(type.toShort())
        buffer.putShort(16)
        buffer.putInt(24)
        buffer.putInt(lineNumber)
        buffer.putInt(commentIndex)
        buffer.putInt(prefixIndex)
        buffer.putInt(uriIndex)
        write(buffer.array())
    }

    private class StringPoolData(
        val strings: List<String>,
        val offsets: IntArray,
        val data: ByteArray,
    )

    private fun buildStringPool(strings: List<String>): StringPoolData {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        strings.forEachIndexed { index, value ->
            offsets[index] = data.size()
            data.writeUtf8Length(value.length)
            val encoded = value.toByteArray(Charsets.UTF_8)
            data.writeUtf8Length(encoded.size)
            data.write(encoded)
            data.write(0)
        }
        return StringPoolData(strings, offsets, data.toByteArray())
    }

    private fun ByteArrayOutputStream.writeUtf8Length(length: Int) {
        if (length < 0x80) {
            write(length)
        } else {
            write((length shr 8) or 0x80)
            write(length and 0xFF)
        }
    }
}
