package app.froud.apkinject.domain.usecase

import app.froud.apkinject.data.shizuku.LogcatStream
import app.froud.apkinject.domain.model.LogCapture
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.domain.model.ProcessStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Launches the target package through the privileged shell and records its
 * logcat for a bounded window. Everything captured is raw `logcat -v threadtime`
 * output; nothing is synthesized.
 */
class CaptureLogUseCase(private val logcat: LogcatStream) {

    suspend fun execute(
        packageName: String,
        durationMs: Long = DEFAULT_DURATION_MS,
        launch: Boolean = true,
        emit: (ProcessStep) -> Unit = {},
        onLine: (String) -> Unit = {},
    ): LogCapture = withContext(Dispatchers.IO) {
        emit(ProcessStep(ProcessPipeline.LOG, state = ProcessStep.State.RUNNING))

        if (packageName.isBlank()) {
            emit(ProcessStep(ProcessPipeline.LOG, state = ProcessStep.State.SKIPPED, detail = "paket tidak diketahui"))
            return@withContext LogCapture(emptyList(), false, null, System.currentTimeMillis(), 0)
        }
        if (!logcat.isPrivileged()) {
            emit(
                ProcessStep(
                    ProcessPipeline.LOG,
                    state = ProcessStep.State.SKIPPED,
                    detail = "Shizuku tidak aktif; logcat lintas aplikasi tidak tersedia",
                )
            )
            return@withContext LogCapture(emptyList(), false, null, System.currentTimeMillis(), 0)
        }

        if (launch) {
            logcat.forceStop(packageName)
            logcat.launch(packageName)
        }

        val startedAt = System.currentTimeMillis()
        val capture = logcat.capture(packageName, durationMs, onLine)
        val result = LogCapture(
            lines = capture.lines,
            crashed = capture.crashed,
            pid = capture.pid,
            capturedAt = startedAt,
            durationMs = System.currentTimeMillis() - startedAt,
        )
        emit(
            ProcessStep(
                ProcessPipeline.LOG,
                state = if (result.crashed) ProcessStep.State.FAILED else ProcessStep.State.DONE,
                detail = "${result.lines.size} baris" + if (result.crashed) " · FATAL EXCEPTION" else "",
            )
        )
        result
    }

    companion object {
        const val DEFAULT_DURATION_MS = 15_000L
    }
}
