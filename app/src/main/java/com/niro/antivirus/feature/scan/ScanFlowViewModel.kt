package com.niro.antivirus.feature.scan

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niro.antivirus.app.AppContainer
import com.niro.antivirus.core.Sha256
import com.niro.antivirus.data.storage.UriScanTarget
import com.niro.antivirus.domain.model.ScanOutcome
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.model.ScanStage
import com.niro.antivirus.domain.model.ScanTarget
import com.niro.antivirus.domain.model.VtErrorKind
import com.niro.antivirus.domain.model.VtException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface HashState {
    data object Idle : HashState
    data class Computing(val progress: Float) : HashState
    data class Done(val sha256: String) : HashState
    data class Failed(val message: String) : HashState
}

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Running(val stage: ScanStage, val percent: Int, val detail: String?) : ScanUiState
    data class Completed(val reportId: String) : ScanUiState
    data class Incomplete(val outcome: ScanOutcome.Incomplete) : ScanUiState
    data object Cancelled : ScanUiState
    data class Failed(val kind: VtErrorKind?, val message: String) : ScanUiState
}

/**
 * Activity-scoped so the selected file and a running scan survive screen rotation and navigation.
 * A scan never starts by itself: [startScan] is only called after the user confirmed the upload dialog.
 */
class ScanFlowViewModel(private val container: AppContainer) : ViewModel() {
    private val _selected = MutableStateFlow<ScanTarget?>(null)
    val selected: StateFlow<ScanTarget?> = _selected

    private val _hash = MutableStateFlow<HashState>(HashState.Idle)
    val hash: StateFlow<HashState> = _hash

    private val _scan = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scan: StateFlow<ScanUiState> = _scan

    private var hashJob: Job? = null
    private var scanJob: Job? = null

    fun select(target: ScanTarget) {
        scanJob?.cancel()
        hashJob?.cancel()
        _selected.value = target
        _scan.value = ScanUiState.Idle
        _hash.value = HashState.Computing(0f)
        hashJob = viewModelScope.launch {
            try {
                val size = target.sizeBytes
                val sha = Sha256.compute(target.openStream()) { read ->
                    _hash.value = HashState.Computing(if (size > 0) (read.toFloat() / size).coerceIn(0f, 1f) else 0f)
                }
                _hash.value = HashState.Done(sha)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _hash.value = HashState.Failed("The file could not be read: ${e.message ?: "unknown error"}")
            }
        }
    }

    /** Handles a document chosen with the system file picker (metadata is read off the main thread). */
    fun selectUri(uri: Uri) {
        scanJob?.cancel()
        hashJob?.cancel()
        _selected.value = null
        _hash.value = HashState.Idle
        _scan.value = ScanUiState.Idle
        viewModelScope.launch {
            val target = withContext(Dispatchers.IO) { UriScanTarget.from(container.appContext.contentResolver, uri) }
            select(target)
        }
    }

    fun clearSelection() {
        scanJob?.cancel()
        hashJob?.cancel()
        _selected.value = null
        _hash.value = HashState.Idle
        _scan.value = ScanUiState.Idle
    }

    /** Called only after the user pressed "Upload" and confirmed the "Continue Upload?" dialog. */
    fun startScan() {
        val target = _selected.value ?: return
        val sha = (_hash.value as? HashState.Done)?.sha256 ?: return
        launchScan { container.scanFile.scan(target, sha, ::onEvent) }
    }

    /** Requests a fresh analysis for a known hash without uploading the file again. */
    fun rescan(report: ScanReport) {
        launchScan { container.scanFile.rescan(report.sha256, report.fileName, report.fileSize, ::onEvent) }
    }

    fun resume(incomplete: ScanOutcome.Incomplete) {
        launchScan {
            container.scanFile.resume(
                incomplete.analysisId, incomplete.sha256, incomplete.fileName, incomplete.fileSize, ::onEvent,
            )
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
    }

    fun resetScanState() {
        if (_scan.value !is ScanUiState.Running) _scan.value = ScanUiState.Idle
    }

    private fun onEvent(e: com.niro.antivirus.domain.model.ScanEvent) {
        _scan.value = ScanUiState.Running(e.stage, e.percent.coerceIn(1, 100), e.detail)
    }

    private fun launchScan(block: suspend () -> ScanOutcome) {
        scanJob?.cancel()
        _scan.value = ScanUiState.Running(ScanStage.PREPARING, 1, null)
        scanJob = viewModelScope.launch {
            try {
                when (val outcome = block()) {
                    is ScanOutcome.Completed -> {
                        container.history.save(outcome.report)
                        _scan.value = ScanUiState.Completed(outcome.report.id)
                    }
                    is ScanOutcome.Incomplete -> _scan.value = ScanUiState.Incomplete(outcome)
                }
            } catch (e: CancellationException) {
                _scan.value = ScanUiState.Cancelled
                throw e
            } catch (e: VtException) {
                _scan.value = ScanUiState.Failed(e.kind, e.message)
            } catch (e: IOException) {
                _scan.value = ScanUiState.Failed(VtErrorKind.FILE_UNREADABLE, "The file could not be read: ${e.message ?: "I/O error"}")
            } catch (e: Exception) {
                _scan.value = ScanUiState.Failed(null, "Something went wrong: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
}
