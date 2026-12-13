package app.froud.apkcore.zip

import java.io.Closeable
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * ZIP writer that can place STORED entries on a fixed byte boundary. Required
 * for `lib/<abi>/*.so` payloads: Android maps them directly from the APK, so
 * they must be page-aligned and uncompressed.
 */
class ZipWriter(output: OutputStream) : Closeable {

    private val counter = CountingOutputStream(output)
    private val zip = ZipOutputStream(counter)

    fun addStored(name: String, data: ByteArray, alignment: Int = 4096) {
        val entry = ZipEntry(name)
        entry.method = ZipEntry.STORED
        entry.size = data.size.toLong()
        entry.compressedSize = data.size.toLong()
        val crc = CRC32()
        crc.update(data)
        entry.crc = crc.value
        entry.extra = paddingFor(counter.count, name.toByteArray(Charsets.UTF_8).size, alignment)
        zip.putNextEntry(entry)
        zip.write(data)
        zip.closeEntry()
    }

    fun addDeflated(name: String, data: ByteArray) {
        val entry = ZipEntry(name)
        entry.method = ZipEntry.DEFLATED
        zip.putNextEntry(entry)
        zip.write(data)
        zip.closeEntry()
    }

    fun addDeflated(name: String, loader: () -> ByteArray) = addDeflated(name, loader())

    private fun paddingFor(currentOffset: Long, nameLength: Int, alignment: Int): ByteArray {
        if (alignment <= 1) return ByteArray(0)
        val header = 30L + nameLength
        var total = ((alignment - ((currentOffset + header) % alignment)) % alignment).toInt()
        if (total == 0) return ByteArray(0)
        // The extra field needs a 4-byte header and must stay aligned, so grow
        // in multiples of the alignment instead of nudging by 2 bytes.
        while (total < 4) total += alignment
        if (total % 2 != 0) total += alignment
        val extra = ByteArray(total)
        extra[0] = 0xCA.toByte()
        extra[1] = 0xFE.toByte()
        extra[2] = ((total - 4) and 0xFF).toByte()
        extra[3] = (((total - 4) shr 8) and 0xFF).toByte()
        return extra
    }

    fun finish() {
        zip.finish()
    }

    override fun close() {
        zip.close()
    }

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }
}
