package com.niro.antivirus.feature.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niro.antivirus.app.AppContainer
import com.niro.antivirus.data.storage.BrowserEntry
import com.niro.antivirus.data.storage.BrowserRoot
import com.niro.antivirus.data.storage.Location
import com.niro.antivirus.domain.model.ScanTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SortKey { NAME, SIZE, DATE }

data class Crumb(val label: String, val location: Location)

data class BrowserUiState(
    val roots: List<BrowserRoot> = emptyList(),
    /** Empty means "show the list of storage roots". */
    val path: List<Crumb> = emptyList(),
    val entries: List<BrowserEntry> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val sort: SortKey = SortKey.NAME,
    val ascending: Boolean = true,
) {
    /** Entries after search and sorting. Folders always come first. */
    val visible: List<BrowserEntry>
        get() {
            val filtered = if (query.isBlank()) entries else entries.filter { it.name.contains(query.trim(), ignoreCase = true) }
            val base: Comparator<BrowserEntry> = when (sort) {
                SortKey.NAME -> compareBy { it.name.lowercase() }
                SortKey.SIZE -> compareBy { it.size }
                SortKey.DATE -> compareBy { it.lastModified }
            }
            val directed = if (ascending) base else base.reversed()
            return filtered.sortedWith(compareByDescending<BrowserEntry> { it.isDirectory }.then(directed))
        }
}

class BrowserViewModel(private val container: AppContainer) : ViewModel() {
    private val browser = container.storageBrowser
    private val _state = MutableStateFlow(BrowserUiState())
    val state: StateFlow<BrowserUiState> = _state
    private var listJob: Job? = null

    /** Re-reads the available storage roots (permissions may have changed while the app was away). */
    fun refreshRoots() {
        val roots = browser.roots()
        val current = _state.value
        _state.value = current.copy(roots = roots)
        if (current.path.isNotEmpty()) {
            // If access was revoked while browsing, fall back to the root list.
            val stillValid = roots.any { it.location.sameRootAs(current.path.first().location) }
            if (!stillValid) goToRootList()
        }
    }

    fun openRoot(root: BrowserRoot) = navigate(listOf(Crumb(root.label, root.location)))

    fun openFolder(entry: BrowserEntry) {
        if (!entry.isDirectory) return
        navigate(_state.value.path + Crumb(entry.name, entry.location))
    }

    /** Breadcrumb tap: `-1` goes to the root list, otherwise to that path segment. */
    fun goToCrumb(index: Int) {
        if (index < 0) goToRootList() else navigate(_state.value.path.take(index + 1))
    }

    /** Back inside the browser. Returns false when already at the root list. */
    fun up(): Boolean {
        val path = _state.value.path
        if (path.isEmpty()) return false
        if (path.size == 1) goToRootList() else navigate(path.dropLast(1))
        return true
    }

    fun reload() {
        val path = _state.value.path
        if (path.isNotEmpty()) navigate(path)
    }

    fun setQuery(q: String) {
        _state.value = _state.value.copy(query = q)
    }

    fun setSort(key: SortKey) {
        val s = _state.value
        _state.value = if (s.sort == key) s.copy(ascending = !s.ascending) else s.copy(sort = key, ascending = true)
    }

    fun targetFor(entry: BrowserEntry): ScanTarget = browser.toTarget(entry)

    private fun goToRootList() {
        listJob?.cancel()
        _state.value = _state.value.copy(path = emptyList(), entries = emptyList(), error = null, loading = false, query = "")
    }

    private fun navigate(path: List<Crumb>) {
        listJob?.cancel()
        _state.value = _state.value.copy(path = path, loading = true, error = null, query = "", entries = emptyList())
        listJob = viewModelScope.launch {
            try {
                val entries = browser.list(path.last().location)
                _state.value = _state.value.copy(entries = entries, loading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    entries = emptyList(),
                    loading = false,
                    error = e.message ?: "This folder cannot be opened.",
                )
            }
        }
    }

    private fun Location.sameRootAs(other: Location): Boolean = when {
        this is Location.FilePath && other is Location.FilePath -> true
        this is Location.Tree && other is Location.Tree -> tree == other.tree
        else -> false
    }
}
