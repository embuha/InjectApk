package app.froud.apkinject.domain.usecase

import android.os.Build
import app.froud.apkcore.zip.ZipReader
import app.froud.apkinject.data.apk.ManifestReader
import app.froud.apkinject.domain.model.AbiInfo
import app.froud.apkinject.domain.model.AnalysisReport
import app.froud.apkinject.domain.model.ApkTarget
import app.froud.apkinject.domain.model.CrashFinding
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.domain.model.ProcessStep
import app.froud.apkinject.nativebridge.EngineBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Static analysis pass. Everything emitted here is evidence-based: manifest
 * values, dex headers, ELF headers, and the device's own ABI list.
 */
class AnalyzeApkUseCase(
    private val engine: EngineBridge,
    private val manifestReader: ManifestReader,
) {

    suspend fun execute(target: ApkTarget, emit: (ProcessStep) -> Unit): AnalysisReport =
        withContext(Dispatchers.IO) {
            val startedAt = System.currentTimeMillis()
            val file = File(target.path)
            if (!file.exists()) throw IOException("APK tidak ditemukan: ${target.path}")

            emit(ProcessStep(ProcessPipeline.OPEN, state = ProcessStep.State.RUNNING))
            val manifestBytes = runCatching {
                ZipReader(file).use { it.read("AndroidManifest.xml") }
            }.getOrNull()
            emit(
                ProcessStep(
                    ProcessPipeline.OPEN,
                    state = ProcessStep.State.DONE,
                    detail = "${file.length() / 1024} KB, manifest ${manifestBytes?.size ?: 0} byte",
                )
            )

            emit(ProcessStep(ProcessPipeline.MANIFEST, state = ProcessStep.State.RUNNING))
            val manifest = manifestReader.read(file)
            emit(
                ProcessStep(
                    ProcessPipeline.MANIFEST,
                    state = if (manifest == null) ProcessStep.State.FAILED else ProcessStep.State.DONE,
                    detail = manifest?.let { "${it.packageName} · minSdk ${it.minSdk} · targetSdk ${it.targetSdk}" }
                        ?: "manifest tidak terbaca",
                )
            )

            emit(ProcessStep(ProcessPipeline.NATIVE, state = ProcessStep.State.RUNNING))
            val scan = engine.scan(file, Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
            emit(
                ProcessStep(
                    ProcessPipeline.NATIVE,
                    state = if (scan.ok) ProcessStep.State.DONE else ProcessStep.State.FAILED,
                    detail = if (scan.ok) {
                        "${scan.dex.size} dex · ${scan.libs.size} library · ${scan.abis.joinToString().ifBlank { "tanpa ABI" }}"
                    } else {
                        scan.error.orEmpty()
                    },
                )
            )

            emit(ProcessStep(ProcessPipeline.ABI, state = ProcessStep.State.RUNNING))
            val abi = AbiInfo(
                apkAbis = scan.abis.distinct(),
                deviceAbis = Build.SUPPORTED_ABIS.toList(),
                nativeLibCount = scan.libs.size,
            )
            emit(
                ProcessStep(
                    ProcessPipeline.ABI,
                    state = if (abi.compatible) ProcessStep.State.DONE else ProcessStep.State.FAILED,
                    detail = abi.summary,
                )
            )

            val findings = mutableListOf<CrashFinding>()

            if (!abi.compatible) {
                findings += CrashFinding(
                    kind = CrashFinding.Kind.ABI,
                    signature = "UnsatisfiedLinkError",
                    detail = "APK hanya menyediakan ${abi.apkAbis.joinToString()}, sedangkan perangkat " +
                        "mendukung ${abi.deviceAbis.joinToString()}. Library native tidak akan ditemukan saat runtime.",
                )
            }

            if (scan.ok && scan.dex.isEmpty()) {
                findings += CrashFinding(
                    kind = CrashFinding.Kind.DEX,
                    signature = "missing classes.dex",
                    detail = "Tidak ada berkas dex di dalam APK; aplikasi tidak mungkin memuat kelas.",
                )
            }

            if (manifest != null && manifest.minSdk > Build.VERSION.SDK_INT) {
                findings += CrashFinding(
                    kind = CrashFinding.Kind.SDK,
                    signature = "minSdk > device SDK",
                    detail = "APK membutuhkan API ${manifest.minSdk}, perangkat berjalan pada API ${Build.VERSION.SDK_INT}.",
                )
            }

            if (manifestBytes != null && manifest == null) {
                findings += CrashFinding(
                    kind = CrashFinding.Kind.MANIFEST,
                    signature = "malformed AndroidManifest.xml",
                    detail = "Manifest ada di dalam ZIP tetapi tidak dapat di-parse sebagai binary XML.",
                )
            }

            if (manifest != null && manifest.applicationClass.isNotBlank() &&
                !applicationClassExists(file, manifest.applicationClass)
            ) {
                findings += CrashFinding(
                    kind = CrashFinding.Kind.MANIFEST,
                    signature = "ClassNotFoundException: ${manifest.applicationClass}",
                    detail = "Manifest menunjuk Application class yang tidak ditemukan di dex mana pun.",
                )
            }

            AnalysisReport(
                target = target,
                packageName = manifest?.packageName ?: target.packageName,
                versionName = manifest?.versionName.orEmpty(),
                minSdk = manifest?.minSdk ?: 0,
                targetSdk = manifest?.targetSdk ?: 0,
                applicationClass = manifest?.applicationClass.orEmpty(),
                dexFiles = scan.dex.map { it.name },
                classCount = scan.dex.sumOf { it.classes },
                methodCount = scan.dex.sumOf { it.methods },
                abiInfo = abi,
                findings = findings,
                startedAt = startedAt,
                durationMs = System.currentTimeMillis() - startedAt,
                nativeEngine = scan.ok,
            )
        }

    private fun applicationClassExists(file: File, className: String): Boolean = runCatching {
        val descriptor = "L" + className.replace('.', '/') + ";"
        ZipReader(file).use { zip ->
            zip.names()
                .filter { it.startsWith("classes") && it.endsWith(".dex") }
                .any { name ->
                    val bytes = zip.read(name) ?: return@any false
                    containsString(bytes, descriptor)
                }
        }
    }.getOrDefault(false)

    /** Lightweight descriptor search over the dex string table. */
    private fun containsString(bytes: ByteArray, needle: String): Boolean {
        if (bytes.size < 0x70) return false
        val stringCount = readInt(bytes, 0x38)
        val stringIdsOffset = readInt(bytes, 0x3C)
        if (stringIdsOffset <= 0 || stringCount <= 0) return false
        val target = needle.toByteArray(Charsets.US_ASCII)
        if (stringIdsOffset + stringCount * 4 > bytes.size) return false
        for (index in 0 until stringCount) {
            val offset = readInt(bytes, stringIdsOffset + index * 4)
            if (offset <= 0 || offset >= bytes.size) continue
            if (matchesAt(bytes, offset, target)) return true
        }
        return false
    }

    private fun matchesAt(bytes: ByteArray, offset: Int, target: ByteArray): Boolean {
        var cursor = offset
        // Skip uleb128 length prefix.
        while (cursor < bytes.size && (bytes[cursor].toInt() and 0x80) != 0) cursor++
        cursor++
        if (cursor + target.size > bytes.size) return false
        for (index in target.indices) {
            if (bytes[cursor + index] != target[index]) return false
        }
        return true
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int {
        if (offset + 4 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
