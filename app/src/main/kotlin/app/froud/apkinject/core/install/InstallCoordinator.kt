package app.froud.apkinject.core.install

import app.froud.apkinject.core.storage.ResultsStore
import app.froud.apkinject.core.util.Log
import app.froud.apkinject.data.apk.ManifestReader
import app.froud.apkinject.data.shizuku.ShellExecutor
import app.froud.apkinject.domain.model.InstallResult
import java.io.File

/**
 * Installs a rebuilt APK. With Shizuku the sequence is silent:
 * `pm install -r`, and on a signature conflict `pm uninstall` + retry.
 * Without Shizuku the user gets a confirmation intent.
 */
class InstallCoordinator(
    private val shell: ShellExecutor,
    private val manifestReader: ManifestReader,
    private val resultsStore: ResultsStore,
    private val bridge: PackageInstallerBridge,
) {

    fun install(apk: File, allowReplace: Boolean = true): InstallResult {
        val info = manifestReader.read(apk)
            ?: return InstallResult.Failure("", "AndroidManifest.xml tidak dapat dibaca dari APK hasil.")

        if (!shell.isPrivileged()) {
            return InstallResult.NeedsConfirmation(
                packageName = info.packageName,
                intent = bridge.confirmationIntent(apk),
                message = "Shizuku tidak aktif. Pemasangan memerlukan konfirmasi manual.",
            )
        }

        val staged = stage(apk) ?: return InstallResult.Failure(
            info.packageName,
            "Tidak dapat menyiapkan berkas sementara untuk installer.",
        )

        return try {
            val first = shell.exec("pm install -r --user 0 '${staged.absolutePath}'", INSTALL_TIMEOUT)
            if (first.succeeded && first.combined.contains("Success")) {
                return InstallResult.Success(info.packageName, replaced = false)
            }

            val signatureConflict = SIGNATURE_CONFLICT.any { first.combined.contains(it) }
            if (!allowReplace || !signatureConflict) {
                return InstallResult.Failure(info.packageName, "Instalasi ditolak.", first.combined)
            }

            val uninstall = shell.exec("pm uninstall --user 0 ${info.packageName}", UNINSTALL_TIMEOUT)
            if (!uninstall.succeeded) {
                return InstallResult.Failure(
                    info.packageName,
                    "Gagal menghapus paket lama; paket sistem atau dilindungi.",
                    uninstall.combined,
                )
            }

            val second = shell.exec("pm install --user 0 '${staged.absolutePath}'", INSTALL_TIMEOUT)
            if (second.succeeded && second.combined.contains("Success")) {
                InstallResult.Success(info.packageName, replaced = true)
            } else {
                InstallResult.Failure(info.packageName, "Instalasi ulang gagal setelah paket lama dihapus.", second.combined)
            }
        } finally {
            staged.delete()
        }
    }

    fun uninstall(packageName: String): InstallResult {
        if (!shell.isPrivileged()) {
            return InstallResult.NeedsConfirmation(
                packageName,
                bridge.uninstallIntent(packageName),
                "Shizuku tidak aktif; hapus paket lewat dialog sistem.",
            )
        }
        val result = shell.exec("pm uninstall --user 0 $packageName", UNINSTALL_TIMEOUT)
        return if (result.succeeded) {
            InstallResult.Success(packageName, replaced = true)
        } else {
            InstallResult.Failure(packageName, "Gagal menghapus paket.", result.combined)
        }
    }

    private fun stage(apk: File): File? = runCatching {
        val staging = File(resultsStore.root, ".staging").apply { mkdirs() }
        val target = File(staging, apk.name)
        apk.copyTo(target, overwrite = true)
        target.setReadable(true, false)
        target
    }.onFailure { Log.e("cannot stage apk", it) }.getOrNull()

    companion object {
        private const val INSTALL_TIMEOUT = 180_000L
        private const val UNINSTALL_TIMEOUT = 120_000L
        private val SIGNATURE_CONFLICT = listOf(
            "INSTALL_FAILED_UPDATE_INCOMPATIBLE",
            "signatures do not match",
            "INSTALL_FAILED_ALREADY_EXISTS",
            "INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES",
        )
    }
}
