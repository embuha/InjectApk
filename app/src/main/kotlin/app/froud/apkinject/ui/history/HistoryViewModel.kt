package app.froud.apkinject.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.froud.apkinject.data.history.HistoryDao
import app.froud.apkinject.data.history.HistoryEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(private val dao: HistoryDao) : ViewModel() {

    val items: StateFlow<List<HistoryEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(id: Long) = viewModelScope.launch { dao.delete(id) }

    fun clear() = viewModelScope.launch { dao.clear() }

    companion object {
        fun factory(dao: HistoryDao): ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(dao) }
        }
    }
}
