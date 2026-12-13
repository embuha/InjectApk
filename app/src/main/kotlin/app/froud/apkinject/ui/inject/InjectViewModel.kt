package app.froud.apkinject.ui.inject

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.froud.apkinject.AppContainer
import app.froud.apkinject.core.install.InstallCoordinator
import app.froud.apkinject.core.install.PackageInstallerBridge
import app.froud.apkinject.core.notification.ProgressNotifier
import app.froud.apkinject.core.service.AnalysisService
import app.froud.apkinject.core.util.Log
import app.froud.apkinject.data.apk.ManifestReader
import app.froud.apkinject.data.rebuild.ApkRepacker
import app.froud.apkinject.data.rebuild.ManifestPatcher
import app.froud.apkinject.data.report.MarkdownReportBuilder
import app.froud.apkinject.data.shizuku.LogcatStream
import app.froud.apkinject.domain.model.AnalysisReport
import app.froud.apkinject.domain.model.ApkTarget
import app.froud.apkinject.domain.model.CrashFinding
import app.froud.apkinject.domain.model.InstallResult
import app.froud.apkinject.domain.model.LogCapture
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.domain.model.ProcessStep
import app.froud.apkinject.domain.usecase.AnalyzeApkUseCase
import app.froud.apkinject.domain.usecase.CaptureLogUseCase
import app.froud.apkinject.domain.usecase.InjectApkUseCase
import app.froud.apkinject.domain.usecase.WriteReportUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class InjectViewModel(
    private val container: AppContainer,
    private val path: String,
    private val packageName: String,
    private val installed: Boolean,
) : ViewModel() {

    data class UiState(
        val started: Boolean = false,
        val running: Boolean = false,
        val steps: List<ProcessStep> = ProcessPipeline.initial(),
        val report: AnalysisReport? = null,
        val capture: LogCapture? = null,
        val reportFile: File? = null,
        val rebuilt: File? = null,
        val install: InstallResult? = null,
        val changes: List<String> = emptyList(),
        val error: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val context = container.appContext
    private val manifestReader = ManifestReader()
    private val notifier = ProgressNotifier(context)
    private val installer = InstallCoordinator(
        shell = container.shell,
        manifestReader = manifestReader,
        resultsStore = container.resultsStore,
        bridge = PackageInstallerBridge(context),
    )
    private val analyze = AnalyzeApkUseCase(container.engine, manifestReader)
    private val inject = InjectApkUseCase(
        analyze = analyze,
        patcher = ManifestPatcher(),
        repacker = ApkRepacker(),
        signing = container.signingIdentity,
        store = container.resultsStore,
        install = installer,
        agentLoader = { name -> runCatching { context.assets.open(name).readBytes() }.getOrNull() },
    )
    private val capture = CaptureLogUseCase(LogcatStream(container.shell))
    private val writeReport = WriteReportUseCase(
        store = container.resultsStore,
        history = container.historyDao,
        builder = MarkdownReportBuilder(),
    )

    fun start() {
        if (_state.value.started) return
        _state.update { it.copy(started = true, running = true, steps = ProcessPipeline.initial(), error = null) }
        AnalysisService.start(context, if (installed) "Menganalisis aplikasi terinstall" else "Menganalisis APK")

        viewModelScope.launch {
            try {
                val file = File(path)
                val target = ApkTarget(
                    path = path,
                    packageName = packageName,
                    label = file.nameWithoutExtension.ifBlank { packageName },
                    installed = installed,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                )

                val outcome = inject.execute(
                    target = target,
                    allowRebuild = !installed,
                    doInstall = !installed,
                    emit = ::emit,
                )

                notifier.notify(70, "InjectApk", "Menangkap logcat")

                var logCapture: LogCapture? = null
                val shouldCapture = installed || outcome.installResult is InstallResult.Success
                if (shouldCapture) {
                    logCapture = capture.execute(
                        packageName = outcome.report.packageName,
                        durationMs = if (installed) 15_000L else 10_000L,
                        launch = true,
                        emit = ::emit,
                    )
                } else {
                    emit(ProcessStep(ProcessPipeline.LOG, state = ProcessStep.State.SKIPPED))
                }

                notifier.notify(90, "InjectApk", "Menulis laporan")
                val runtimeFinding = logCapture?.let { runtimeFinding(it) }
                val finalReport = if (runtimeFinding != null) {
                    outcome.report.copy(findings = outcome.report.findings + runtimeFinding)
                } else {
                    outcome.report
                }
                val reportFile = writeReport.execute(
                    report = finalReport,
                    capture = logCapture,
                    rebuilt = outcome.rebuilt,
                    installResult = outcome.installResult,
                    emit = ::emit,
                )

                _state.update {
                    it.copy(
                        running = false,
                        report = finalReport,
                        capture = logCapture,
                        reportFile = reportFile,
                        rebuilt = outcome.rebuilt,
                        install = outcome.installResult,
                        changes = outcome.changes,
                    )
                }
            } catch (error: Throwable) {
                Log.e("inject pipeline failed", error)
                _state.update {
                    it.copy(running = false, error = error.message ?: error.javaClass.simpleName)
                }
            } finally {
                notifier.clear()
                AnalysisService.stop(context)
            }
        }
    }

    fun installNow(apk: File) {
        viewModelScope.launch {
            _state.update { it.copy(running = true) }
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                installer.install(apk, allowReplace = true)
            }
            _state.update { it.copy(running = false, install = result) }
        }
    }

    /**
     * Turns the captured log into one explicit finding so the crash cause lands
     * in the report body, not only in the raw log appendix.
     */
    private fun runtimeFinding(capture: LogCapture): CrashFinding? {
        val lines = capture.lines
        if (lines.isEmpty()) return null
        val java = lines.indexOfFirst { it.contains("FATAL EXCEPTION") }
        val native = lines.indexOfFirst { it.contains("Fatal signal") || it.contains("signal 11") }
        val anr = lines.indexOfFirst { it.contains("ANR in") }
        val oom = lines.indexOfFirst { it.contains("OutOfMemoryError") || it.contains("lowmemorykiller") }
        val start = listOf(java, native, anr, oom).filter { it >= 0 }.minOrNull() ?: return null
        val kind = when {
            anr >= 0 && start == anr -> CrashFinding.Kind.ANR
            oom >= 0 && start == oom -> CrashFinding.Kind.MEMORY
            native >= 0 && start == native -> CrashFinding.Kind.NATIVE
            else -> CrashFinding.Kind.JAVA_EXCEPTION
        }
        val block = lines.drop(start).take(120)
        val headline = block.firstOrNull()?.trim().orEmpty()
        return CrashFinding(
            kind = kind,
            signature = headline.ifBlank { "crash pada ${capture.pid ?: "pid tidak diketahui"}" },
            detail = "Logcat menangkap peristiwa crash saat aplikasi dijalankan ulang oleh InjectApk. " +
                "Jejak di bawah adalah keluaran asli perangkat.",
            stackTrace = block.joinToString("\n"),
        )
    }

    private fun emit(step: ProcessStep) {
        val stamped = step.copy(timestamp = System.currentTimeMillis())
        _state.update { current ->
            val updated = current.steps.map { existing ->
                if (existing.id == stamped.id) stamped else existing
            }
            current.copy(steps = updated)
        }
        val progress = _state.value.steps.count {
            it.state == ProcessStep.State.DONE || it.state == ProcessStep.State.SKIPPED
        } * 10
        notifier.notify(progress.coerceIn(5, 95), "InjectApk", stamped.title)
    }

    companion object {
        fun factory(
            container: AppContainer,
            path: String,
            packageName: String,
            installed: Boolean,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { InjectViewModel(container, path, packageName, installed) }
        }
    }
}
