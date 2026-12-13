package app.froud.apkinject.domain.usecase

import app.froud.apkinject.core.install.InstallCoordinator
import app.froud.apkinject.core.storage.ResultsStore
import app.froud.apkinject.core.util.Log
import app.froud.apkinject.data.rebuild.ApkRepacker
import app.froud.apkinject.data.rebuild.DexMerger
import app.froud.apkinject.data.rebuild.SigningIdentity
import app.froud.apkinject.data.rebuild.ManifestPatcher
import app.froud.apkinject.domain.model.AnalysisReport
import app.froud.apkinject.domain.model.ApkTarget
import app.froud.apkinject.domain.model.InstallResult
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.domain.model.ProcessStep
import app.froud.apkcore.zip.ZipReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Analysis + optional rebuild. Rebuild is only allowed for APK files: modifying
 * an installed package would change its signature and force a reinstall, so the
 * caller must have chosen the "APK file" source.
 */
class InjectApkUseCase(
    private val analyze: AnalyzeApkUseCase,
    private val patcher: ManifestPatcher,
    private val repacker: ApkRepacker,
    private val signing: SigningIdentity,
    private val store: ResultsStore,
    private val install: InstallCoordinator,
    private val agentLoader: (String) -> ByteArray?,
) {

    data class Outcome(
        val report: AnalysisReport,
        val rebuilt: File?,
        val installResult: InstallResult?,
        val changes: List<String>,
    )

    suspend fun execute(
        target: ApkTarget,
        allowRebuild: Boolean,
        doInstall: Boolean,
        emit: (ProcessStep) -> Unit,
    ): Outcome = withContext(Dispatchers.IO) {
        val report = analyze.execute(target, emit)
        if (!allowRebuild) {
            emit(ProcessStep(ProcessPipeline.REBUILD, state = ProcessStep.State.SKIPPED, detail = "Sumber terinstall: rebuild dilewati"))
            emit(ProcessStep(ProcessPipeline.SIGN, state = ProcessStep.State.SKIPPED))
            emit(ProcessStep(ProcessPipeline.INSTALL, state = ProcessStep.State.SKIPPED))
            return@withContext Outcome(report, null, null, emptyList())
        }

        val source = File(target.path)
        val changes = mutableListOf<String>()
        var rebuilt: File? = null

        emit(ProcessStep(ProcessPipeline.REBUILD, state = ProcessStep.State.RUNNING))
        val manifestBytes = runCatching {
            ZipReader(source).use { it.read("AndroidManifest.xml") }
        }.getOrNull() ?: return@withContext Outcome(
            report,
            null,
            null,
            listOf("manifest tidak dapat dibaca"),
        ).also {
            emit(ProcessStep(ProcessPipeline.REBUILD, state = ProcessStep.State.FAILED, detail = "manifest tidak terbaca"))
        }

        val patched = runCatching { patcher.setDebuggable(manifestBytes, true) }.getOrElse {
            emit(ProcessStep(ProcessPipeline.REBUILD, state = ProcessStep.State.FAILED, detail = it.message.orEmpty()))
            return@withContext Outcome(report, null, null, listOf("patch manifest gagal: ${it.message}"))
        }
        changes += patched.changes

        val existingDex = runCatching { ZipReader(source).use { it.names() } }.getOrDefault(emptyList())
        val agent = DexMerger.loadAgent(agentLoader)
        val extraDex = if (agent != null) {
            val name = DexMerger.nextDexName(existingDex)
            changes += "agent dex ditambahkan sebagai $name"
            mapOf(name to agent)
        } else {
            emptyMap()
        }

        val scratch = File(source.parentFile, "${source.nameWithoutExtension}-rebuilt.apk")
        val repacked = runCatching {
            repacker.repack(source, scratch, patched.bytes, extraDex)
        }.getOrElse {
            Log.e("repack failed", it)
            emit(ProcessStep(ProcessPipeline.REBUILD, state = ProcessStep.State.FAILED, detail = it.message.orEmpty()))
            scratch.delete()
            return@withContext Outcome(report, null, null, changes + "repack gagal: ${it.message}")
        }
        emit(
            ProcessStep(
                ProcessPipeline.REBUILD,
                state = ProcessStep.State.DONE,
                detail = "${repacked.entryCount} entri · ${repacked.alignedLibraries} library selaras",
            )
        )

        emit(ProcessStep(ProcessPipeline.SIGN, state = ProcessStep.State.RUNNING))
        val signed = runCatching {
            val output = store.rebuildFile(source.name)
            signing.sign(scratch, output, report.minSdk.coerceAtLeast(28))
            output
        }.getOrElse {
            Log.e("signing failed", it)
            emit(ProcessStep(ProcessPipeline.SIGN, state = ProcessStep.State.FAILED, detail = it.message.orEmpty()))
            scratch.delete()
            return@withContext Outcome(report, null, null, changes + "signing gagal: ${it.message}")
        }
        changes += "ditandatangani ulang (v1+v2)"
        rebuilt = signed
        emit(ProcessStep(ProcessPipeline.SIGN, state = ProcessStep.State.DONE, detail = signed.name))
        scratch.delete()

        var installResult: InstallResult? = null
        if (doInstall) {
            emit(ProcessStep(ProcessPipeline.INSTALL, state = ProcessStep.State.RUNNING))
            installResult = install.install(signed, allowReplace = true)
            emit(
                ProcessStep(
                    ProcessPipeline.INSTALL,
                    state = if (installResult is InstallResult.Failure) ProcessStep.State.FAILED else ProcessStep.State.DONE,
                    detail = when (installResult) {
                        is InstallResult.Success -> "terpasang${if (installResult.replaced) " (paket lama dihapus)" else ""}"
                        is InstallResult.NeedsConfirmation -> "menunggu konfirmasi pengguna"
                        is InstallResult.Failure -> installResult.reason
                        null -> ""
                    },
                )
            )
        }

        Outcome(report, rebuilt, installResult, changes)
    }
}
