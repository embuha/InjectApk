package app.froud.apkcore.axml

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Parser for Android binary XML (AXML), used by `AndroidManifest.xml`. */
object AxmlParser {

    private const val CHUNK_XML = 0x0003
    private const val CHUNK_STRING_POOL = 0x0001
    private const val CHUNK_RESOURCE_MAP = 0x0180
    private const val CHUNK_START_NAMESPACE = 0x0100
    private const val CHUNK_END_NAMESPACE = 0x0101
    private const val CHUNK_START_ELEMENT = 0x0102
    private const val CHUNK_END_ELEMENT = 0x0103
    private const val CHUNK_CDATA = 0x0104

    fun parse(bytes: ByteArray): AxmlDocument {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(bytes.size >= 8) { "binary XML too small" }
        val type = buffer.getShort(0).toInt() and 0xFFFF
        require(type == CHUNK_XML) { "not a binary XML document (type=$type)" }

        var headerSize = buffer.getShort(2).toInt() and 0xFFFF
        val chunks = mutableListOf<AxmlChunk>()
        val strings = mutableListOf<String>()
        val resourceMap = HashMap<Int, Int>()

        var cursor = headerSize
        while (cursor + 8 <= bytes.size) {
            val chunkType = buffer.getShort(cursor).toInt() and 0xFFFF
            val chunkHeaderSize = buffer.getShort(cursor + 2).toInt() and 0xFFFF
            val chunkSize = buffer.getInt(cursor + 4)
            if (chunkSize < 8 || cursor + chunkSize > bytes.size) break

            when (chunkType) {
                CHUNK_STRING_POOL -> strings.addAll(readStringPool(buffer, cursor))
                CHUNK_RESOURCE_MAP -> {
                    var index = 0
                    var offset = cursor + 8
                    while (offset + 4 <= cursor + chunkSize) {
                        resourceMap[index++] = buffer.getInt(offset)
                        offset += 4
                    }
                }
                CHUNK_START_NAMESPACE -> chunks.add(
                    AxmlChunk.NamespaceStart(
                        lineNumber = buffer.getInt(cursor + 8),
                        commentIndex = buffer.getInt(cursor + 12),
                        prefixIndex = buffer.getInt(cursor + 16),
                        uriIndex = buffer.getInt(cursor + 20),
                    )
                )
                CHUNK_END_NAMESPACE -> chunks.add(
                    AxmlChunk.NamespaceEnd(
                        lineNumber = buffer.getInt(cursor + 8),
                        commentIndex = buffer.getInt(cursor + 12),
                        prefixIndex = buffer.getInt(cursor + 16),
                        uriIndex = buffer.getInt(cursor + 20),
                    )
                )
                CHUNK_END_ELEMENT -> chunks.add(
                    AxmlChunk.EndElement(
                        lineNumber = buffer.getInt(cursor + 8),
                        commentIndex = buffer.getInt(cursor + 12),
                        namespaceIndex = buffer.getInt(cursor + 16),
                        nameIndex = buffer.getInt(cursor + 20),
                    )
                )
                CHUNK_CDATA -> chunks.add(
                    AxmlChunk.Cdata(
                        lineNumber = buffer.getInt(cursor + 8),
                        commentIndex = buffer.getInt(cursor + 12),
                        dataIndex = buffer.getInt(cursor + 16),
                        valueType = buffer.get(cursor + 23).toInt() and 0xFF,
                        valueData = buffer.getInt(cursor + 24),
                    )
                )
                CHUNK_START_ELEMENT -> {
                    val lineNumber = buffer.getInt(cursor + 8)
                    val commentIndex = buffer.getInt(cursor + 12)
                    val namespaceIndex = buffer.getInt(cursor + 16)
                    val nameIndex = buffer.getInt(cursor + 20)
                    val attributeStart = buffer.getShort(cursor + 24).toInt() and 0xFFFF
                    val attributeSize = buffer.getShort(cursor + 26).toInt() and 0xFFFF
                    val attributeCount = buffer.getShort(cursor + 28).toInt() and 0xFFFF
                    val idIndex = buffer.getShort(cursor + 30).toInt() and 0xFFFF
                    val classIndex = buffer.getShort(cursor + 32).toInt() and 0xFFFF
                    val styleIndex = buffer.getShort(cursor + 34).toInt() and 0xFFFF

                    val attributes = mutableListOf<AxmlAttribute>()
                    var attributeOffset = cursor + 16 + attributeStart
                    repeat(attributeCount) {
                        if (attributeOffset + 20 > cursor + chunkSize) return@repeat
                        attributes.add(
                            AxmlAttribute(
                                namespaceIndex = buffer.getInt(attributeOffset),
                                nameIndex = buffer.getInt(attributeOffset + 4),
                                rawValueIndex = buffer.getInt(attributeOffset + 8),
                                valueType = buffer.get(attributeOffset + 15).toInt() and 0xFF,
                                valueData = buffer.getInt(attributeOffset + 16),
                            )
                        )
                        attributeOffset += attributeSize
                    }
                    chunks.add(
                        AxmlChunk.StartElement(
                            lineNumber = lineNumber,
                            commentIndex = commentIndex,
                            namespaceIndex = namespaceIndex,
                            nameIndex = nameIndex,
                            attributes = attributes,
                            idIndex = idIndex,
                            classIndex = classIndex,
                            styleIndex = styleIndex,
                        )
                    )
                }
            }
            cursor += chunkSize
        }

        return AxmlDocument(strings, resourceMap, chunks)
    }

    private fun readStringPool(buffer: ByteBuffer, chunkStart: Int): List<String> {
        val headerSize = buffer.getShort(chunkStart + 2).toInt() and 0xFFFF
        val chunkSize = buffer.getInt(chunkStart + 4)
        val stringCount = buffer.getInt(chunkStart + 8)
        val flags = buffer.getInt(chunkStart + 16)
        val stringsStart = buffer.getInt(chunkStart + 20)
        val utf8 = (flags and 0x100) != 0

        val result = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            val offsetField = chunkStart + headerSize + i * 4
            if (offsetField + 4 > chunkStart + chunkSize) break
            val relative = buffer.getInt(offsetField)
            val absolute = chunkStart + stringsStart + relative
            result.add(if (utf8) readUtf8(buffer, absolute) else readUtf16(buffer, absolute))
        }
        return result
    }

    private fun readUtf8(buffer: ByteBuffer, offset: Int): String {
        var cursor = offset
        var utf16Length = buffer.get(cursor).toInt() and 0xFF
        cursor++
        if (utf16Length and 0x80 != 0) {
            utf16Length = ((utf16Length and 0x7F) shl 8) or (buffer.get(cursor).toInt() and 0xFF)
            cursor++
        }
        var byteLength = buffer.get(cursor).toInt() and 0xFF
        cursor++
        if (byteLength and 0x80 != 0) {
            byteLength = ((byteLength and 0x7F) shl 8) or (buffer.get(cursor).toInt() and 0xFF)
            cursor++
        }
        val bytes = ByteArray(byteLength)
        for (i in 0 until byteLength) {
            bytes[i] = buffer.get(cursor + i)
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun readUtf16(buffer: ByteBuffer, offset: Int): String {
        var cursor = offset
        var length = buffer.getShort(cursor).toInt() and 0xFFFF
        cursor += 2
        if (length and 0x8000 != 0) {
            length = ((length and 0x7FFF) shl 16) or (buffer.getShort(cursor).toInt() and 0xFFFF)
            cursor += 2
        }
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = buffer.getShort(cursor + i * 2).toChar()
        }
        return String(chars)
    }
}
