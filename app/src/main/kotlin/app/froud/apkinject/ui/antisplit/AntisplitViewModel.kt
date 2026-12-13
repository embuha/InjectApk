package app.froud.apkinject.ui.antisplit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.froud.apkinject.AppContainer
import app.froud.apkinject.core.install.InstallCoordinator
import app.froud.apkinject.core.install.PackageInstallerBridge
import app.froud.apkinject.data.antisplit.SplitMerger
import app.froud.apkinject.data.antisplit.SplitResolver
import app.froud.apkinject.data.apk.ManifestReader
import app.froud.apkinject.domain.model.InstallResult
import app.froud.apkinject.domain.model.ProcessStep
import app.froud.apkinject.domain.usecase.MergeSplitsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class AntisplitViewModel(container: AppContainer) : ViewModel() {

    data class UiState(
        val base: File? = null,
        val splits: List<File> = emptyList(),
        val running: Boolean = false,
        val steps: List<ProcessStep> = emptyList(),
        val output: File? = null,
        val packageName: String = "",
        val mergedAbis: List<String> = emptyList(),
        val skipped: List<String> = emptyList(),
        val error: String? = null,
        val install: InstallResult? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val manifestReader = ManifestReader()
    private val installer = InstallCoordinator(
        container.shell,
        manifestReader,
        container.resultsStore,
        PackageInstallerBridge(container.appContext),
    )
    private val mergeUseCase = MergeSplitsUseCase(
        resolver = SplitResolver(manifestReader),
        merger = SplitMerger(),
        signing = container.signingIdentity,
        store = container.resultsStore,
    )

    fun setBase(file: File) = _state.update { it.copy(base = file, error = null) }

    fun addSplits(files: List<File>) = _state.update {
        it.copy(splits = (it.splits + files).distinctBy { f -> f.absolutePath }, error = null)
    }

    fun removeSplit(file: File) = _state.update { it.copy(splits = it.splits - file) }

    fun reset() = _state.update { UiState() }

    fun merge() {
        val base = _state.value.base ?: return
        if (_state.value.splits.isEmpty()) {
            _state.update { it.copy(error = "Tambahkan minimal satu split") }
            return
        }
        _state.update { it.copy(running = true, error = null, steps = emptyList(), output = null, install = null) }
        viewModelScope.launch {
            try {
                val outcome = mergeUseCase.execute(base, _state.value.splits) { step ->
                    _state.update { current -> current.copy(steps = current.steps.upsert(step)) }
                }
                _state.update {
                    it.copy(
                        running = false,
                        output = outcome.output,
                        packageName = outcome.packageName,
                        mergedAbis = outcome.mergedAbis,
                        skipped = outcome.skipped,
                    )
                }
            } catch (error: Throwable) {
                _state.update {
                    it.copy(running = false, error = error.message ?: error.javaClass.simpleName)
                }
            }
        }
    }

    fun install() {
        val apk = _state.value.output ?: return
        viewModelScope.launch {
            _state.update { it.copy(running = true) }
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                installer.install(apk, allowReplace = true)
            }
            _state.update { it.copy(running = false, install = result) }
        }
    }

    private fun List<ProcessStep>.upsert(step: ProcessStep): List<ProcessStep> {
        val existing = indexOfFirst { it.id == step.id }
        return if (existing >= 0) toMutableList().also { it[existing] = step } else this + step
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AntisplitViewModel(container) }
        }
    }
}
