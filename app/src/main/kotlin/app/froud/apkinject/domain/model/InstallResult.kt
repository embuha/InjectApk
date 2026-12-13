package app.froud.apkinject.domain.model

import android.content.Intent

sealed interface InstallResult {
    data class Success(val packageName: String, val replaced: Boolean) : InstallResult
    data class NeedsConfirmation(val packageName: String, val intent: Intent, val message: String) : InstallResult
    data class Failure(val packageName: String, val reason: String, val output: String = "") : InstallResult
}
