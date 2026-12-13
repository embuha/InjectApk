package app.froud.apkinject.domain.model

/** A single APK under analysis, whether it comes from disk or from an installed app. */
data class ApkTarget(
    val path: String,
    val packageName: String,
    val label: String,
    val installed: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
) {
    val displayName: String get() = label.ifBlank { packageName.ifBlank { path.substringAfterLast('/') } }
}
