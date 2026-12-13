package app.froud.apkcore.elf

/** ELF header sniffing to determine which ABIs an APK actually ships. */
object ElfAbi {

    fun detect(bytes: ByteArray): String? {
        if (bytes.size < 20) return null
        if (bytes[0] != 0x7F.toByte() || bytes[1] != 'E'.code.toByte() ||
            bytes[2] != 'L'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) {
            return null
        }
        if (bytes[5] != 1.toByte()) return null // big-endian unsupported
        val elfClass = bytes[4].toInt() and 0xFF
        val machine = (bytes[18].toInt() and 0xFF) or ((bytes[19].toInt() and 0xFF) shl 8)
        return when {
            elfClass == 1 && machine == 0x28 -> "armeabi-v7a"
            elfClass == 1 && machine == 0x03 -> "x86"
            elfClass == 2 && machine == 0xB7 -> "arm64-v8a"
            elfClass == 2 && machine == 0x3E -> "x86_64"
            else -> null
        }
    }
}
