package app.froud.apkinject.domain.usecase

import app.froud.apkinject.core.storage.ResultsStore
import app.froud.apkinject.data.history.HistoryDao
import app.froud.apkinject.data.history.HistoryEntity
import app.froud.apkinject.data.report.MarkdownReportBuilder
import app.froud.apkinject.domain.model.AnalysisReport
import app.froud.apkinject.domain.model.InstallResult
import app.froud.apkinject.domain.model.LogCapture
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.domain.model.ProcessStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Writes `log.<package>.md` and records the run in history. */
class WriteReportUseCase(
    private val store: ResultsStore,
    private val history: HistoryDao,
    private val builder: MarkdownReportBuilder,
) {

    suspend fun execute(
        report: AnalysisReport,
        capture: LogCapture?,
        rebuilt: File?,
        installResult: InstallResult?,
        emit: (ProcessStep) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        emit(ProcessStep(ProcessPipeline.REPORT, state = ProcessStep.State.RUNNING))
        val content = builder.build(report, capture, rebuilt?.absolutePath, installResult)
        val file = store.writeReport(report.packageName, content)

        history.insert(
            HistoryEntity(
                packageName = report.packageName,
                label = report.target.label,
                source = if (report.target.installed) "installed" else "file",
                timestamp = report.startedAt,
                durationMs = report.durationMs,
                findings = report.findings.size,
                crashed = capture?.crashed == true,
                reportPath = file.absolutePath,
                rebuiltPath = rebuilt?.absolutePath,
            )
        )

        emit(ProcessStep(ProcessPipeline.REPORT, state = ProcessStep.State.DONE, detail = file.name))
        file
    }
}
