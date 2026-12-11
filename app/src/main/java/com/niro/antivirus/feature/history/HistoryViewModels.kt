package com.niro.antivirus.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niro.antivirus.app.AppContainer
import com.niro.antivirus.domain.model.ScanReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Loads saved reports. `null` means "still loading" so the UI can show a skeleton. */
class HistoryViewModel(private val container: AppContainer) : ViewModel() {
    private val _items = MutableStateFlow<List<ScanReport>?>(null)
    val items: StateFlow<List<ScanReport>?> = _items

    fun refresh() {
        viewModelScope.launch { _items.value = container.history.all() }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            container.history.delete(id)
            _items.value = container.history.all()
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            container.history.clear()
            _items.value = emptyList()
        }
    }
}

sealed interface ReportLoad {
    data object Loading : ReportLoad
    data object Missing : ReportLoad
    data class Ready(val report: ScanReport) : ReportLoad
}

class ReportViewModel(private val container: AppContainer, private val id: String) : ViewModel() {
    private val _state = MutableStateFlow<ReportLoad>(ReportLoad.Loading)
    val state: StateFlow<ReportLoad> = _state

    init {
        viewModelScope.launch {
            val report = container.history.get(id)
            _state.value = if (report != null) ReportLoad.Ready(report) else ReportLoad.Missing
        }
    }
}
