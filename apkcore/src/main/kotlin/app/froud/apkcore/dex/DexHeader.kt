package app.froud.apkcore.dex

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Header-level DEX inspection. No bytecode rewriting is performed here. */
data class DexHeader(
    val name: String,
    val magicVersion: String,
    val classCount: Int,
    val methodCount: Int,
    val stringCount: Int,
    val fileSize: Int,
)

object DexInspector {

    fun inspect(name: String, bytes: ByteArray): DexHeader? {
        if (bytes.size < 0x70) return null
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() ||
            bytes[2] != 'x'.code.toByte() || bytes[3] != '\n'.code.toByte()
        ) {
            return null
        }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val version = String(bytes, 4, 3, Charsets.US_ASCII)
        return DexHeader(
            name = name,
            magicVersion = version,
            classCount = buffer.getInt(0x60),
            methodCount = buffer.getInt(0x58),
            stringCount = buffer.getInt(0x38),
            fileSize = buffer.getInt(0x20),
        )
    }
}
