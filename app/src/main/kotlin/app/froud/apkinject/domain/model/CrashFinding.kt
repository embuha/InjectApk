package app.froud.apkinject.domain.model

data class CrashFinding(
    val kind: Kind,
    val signature: String,
    val detail: String,
    val stackTrace: String? = null,
) {
    enum class Kind { ABI, DEX, MANIFEST, SDK, JAVA_EXCEPTION, NATIVE, ANR, MEMORY, LOG }

    val title: String
        get() = when (kind) {
            Kind.ABI -> "Ketidakcocokan ABI"
            Kind.DEX -> "Struktur dex bermasalah"
            Kind.MANIFEST -> "Manifest tidak konsisten"
            Kind.SDK -> "Ketidakcocokan SDK"
            Kind.JAVA_EXCEPTION -> "Java exception"
            Kind.NATIVE -> "Native crash"
            Kind.ANR -> "Application Not Responding"
            Kind.MEMORY -> "Low memory / OOM"
            Kind.LOG -> "Log tidak biasa"
        }
}

data class AnalysisReport(
    val target: ApkTarget,
    val packageName: String,
    val versionName: String,
    val minSdk: Int,
    val targetSdk: Int,
    val applicationClass: String,
    val dexFiles: List<String>,
    val classCount: Int,
    val methodCount: Int,
    val abiInfo: AbiInfo,
    val findings: List<CrashFinding>,
    val startedAt: Long,
    val durationMs: Long,
    val nativeEngine: Boolean,
) {
    val hasFindings: Boolean get() = findings.isNotEmpty()
}

data class LogCapture(
    val lines: List<String>,
    val crashed: Boolean,
    val pid: Int?,
    val capturedAt: Long,
    val durationMs: Long,
)
