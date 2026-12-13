package app.froud.apkinject.data.report

import app.froud.apkinject.core.util.Formatter
import app.froud.apkinject.domain.model.AnalysisReport
import app.froud.apkinject.domain.model.CrashFinding
import app.froud.apkinject.domain.model.InstallResult
import app.froud.apkinject.domain.model.LogCapture

/**
 * Builds `log.<package>.md`. The document opens with a single H1 and a rule —
 * no subtitle above the border.
 */
class MarkdownReportBuilder {

    fun build(
        report: AnalysisReport,
        capture: LogCapture? = null,
        rebuiltApk: String? = null,
        installResult: InstallResult? = null,
    ): String = buildString {
        appendLine("# InjectApk")
        appendLine("---")
        appendLine()
        appendLine("| Field | Nilai |")
        appendLine("|---|---|")
        appendLine("| Paket | `${report.packageName.ifBlank { "-" }}` |")
        appendLine("| Versi | ${report.versionName.ifBlank { "-" }} |")
        appendLine("| Sumber | ${if (report.target.installed) "Aplikasi terinstall" else "File APK"} |")
        appendLine("| Path | `${report.target.path}` |")
        appendLine("| minSdk / targetSdk | ${report.minSdk} / ${report.targetSdk} |")
        appendLine("| Application | ${report.applicationClass.ifBlank { "-" }} |")
        appendLine("| Perangkat ABI | ${report.abiInfo.deviceAbis.joinToString()} |")
        appendLine("| APK ABI | ${report.abiInfo.apkAbis.joinToString().ifBlank { "-" }} |")
        appendLine("| Dex | ${report.dexFiles.size} file, ${report.classCount} kelas, ${report.methodCount} metode |")
        appendLine("| Engine native | ${if (report.nativeEngine) "aktif" else "tidak tersedia"} |")
        appendLine("| Waktu | ${Formatter.timestamp(report.startedAt)} |")
        appendLine("| Durasi | ${Formatter.duration(report.durationMs)} |")
        appendLine()

        appendLine("## Ringkasan ABI")
        appendLine()
        appendLine(report.abiInfo.summary)
        appendLine()

        appendLine("## Temuan")
        appendLine()
        if (report.findings.isEmpty()) {
            appendLine("Tidak ada penyebab crash yang terdeteksi dari analisis statis.")
        } else {
            report.findings.forEachIndexed { index, finding ->
                appendLine("### ${index + 1}. ${finding.title}")
                appendLine()
                appendLine("`${finding.signature}`")
                appendLine()
                appendLine(finding.detail)
                finding.stackTrace?.takeIf { it.isNotBlank() }?.let {
                    appendLine()
                    appendLine("```text")
                    appendLine(it.trim())
                    appendLine("```")
                }
                appendLine()
            }
        }

        if (capture != null) {
            appendLine("## Logcat (${Formatter.duration(capture.durationMs)})")
            appendLine()
            appendLine("Pid: ${capture.pid ?: "-"} · FATAL EXCEPTION: ${if (capture.crashed) "ya" else "tidak"}")
            appendLine()
            appendLine("```text")
            appendLine(capture.lines.takeLast(400).joinToString("\n").ifBlank { "(kosong)" })
            appendLine("```")
            appendLine()
        }

        if (rebuiltApk != null) {
            appendLine("## Rebuild")
            appendLine()
            appendLine("APK hasil rebuild: `${rebuiltApk}`")
            appendLine()
            appendLine("> APK ini ditandatangani ulang dengan kunci InjectApk. Uninstall aplikasi asli sebelum memasang.")
            appendLine()
        }

        if (installResult != null) {
            appendLine("## Instalasi")
            appendLine()
            appendLine(
                when (installResult) {
                    is InstallResult.Success ->
                        "Berhasil dipasang: `${installResult.packageName}`" +
                            if (installResult.replaced) " (paket lama dihapus)" else ""
                    is InstallResult.NeedsConfirmation -> "Menunggu konfirmasi pengguna: ${installResult.message}"
                    is InstallResult.Failure -> "Gagal: ${installResult.reason}\n\n```text\n${installResult.output}\n```"
                }
            )
            appendLine()
        }
    }

    fun emptyFinding(packageName: String): String = buildString {
        appendLine("# InjectApk")
        appendLine("---")
        appendLine()
        appendLine("Tidak ditemukan penyebab crash pada `${packageName}`.")
        appendLine()
        appendLine("Logcat tidak memuat `FATAL EXCEPTION`, dan analisis statis tidak menemukan")
        appendLine("ketidakcocokan ABI, dex, maupun SDK.")
    }

    fun finding(kind: CrashFinding.Kind, signature: String, detail: String) =
        CrashFinding(kind, signature, detail)
}
