package app.froud.apkinject.data.rebuild

/**
 * Optional crash-agent dex injection. The pipeline reserves `classesN.dex` for a
 * prebuilt agent shipped in `assets/crashagent/crashagent.dex`; when the asset is
 * absent the rebuild is manifest-only and still produces a valid, signed APK.
 */
object DexMerger {

    private const val AGENT_ASSET = "crashagent/crashagent.dex"

    fun loadAgent(openAsset: (String) -> ByteArray?): ByteArray? {
        val bytes = openAsset(AGENT_ASSET) ?: return null
        return if (isValidDex(bytes)) bytes else null
    }

    fun isValidDex(bytes: ByteArray): Boolean {
        if (bytes.size < 0x70) return false
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte()) return false
        if (bytes[2] != 'x'.code.toByte() || bytes[3] != '\n'.code.toByte()) return false
        val version = String(bytes, 4, 3, Charsets.US_ASCII)
        return version.all { it.isDigit() }
    }

    fun nextDexName(existing: List<String>): String {
        var index = 2
        while (existing.contains("classes$index.dex")) index++
        return "classes$index.dex"
    }
}
