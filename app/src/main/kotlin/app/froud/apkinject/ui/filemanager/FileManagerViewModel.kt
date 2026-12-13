package app.froud.apkinject.ui.filemanager

import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

class FileManagerViewModel : ViewModel() {

    data class Pane(val directory: File, val entries: List<File>, val error: String? = null)

    data class UiState(val left: Pane, val right: Pane)

    private val root = Environment.getExternalStorageDirectory()

    private val _state = MutableStateFlow(
        UiState(load(root), load(root))
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun openLeft(directory: File) = _state.update { it.copy(left = load(directory)) }

    fun openRight(directory: File) = _state.update { it.copy(right = load(directory)) }

    fun upLeft() = _state.update { it.copy(left = load(it.left.directory.parentFile ?: it.left.directory)) }

    fun upRight() = _state.update { it.copy(right = load(it.right.directory.parentFile ?: it.right.directory)) }

    fun refresh() = _state.update { it.copy(left = load(it.left.directory), right = load(it.right.directory)) }

    private fun load(directory: File): Pane {
        val entries = runCatching { directory.listFiles()?.toList().orEmpty() }
            .getOrElse { emptyList() }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
        val error = when {
            !directory.exists() -> "Folder tidak ditemukan"
            !directory.canRead() -> "Izin baca ditolak"
            else -> null
        }
        return Pane(directory, entries, error)
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { FileManagerViewModel() }
        }
    }
}
