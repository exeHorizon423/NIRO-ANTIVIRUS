package com.niro.antivirus.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niro.antivirus.app.AppContainer
import com.niro.antivirus.domain.model.KeyValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface KeyUiState {
    data object Idle : KeyUiState
    data object Checking : KeyUiState

    /** Key accepted and stored. [note] explains special cases such as an exhausted quota. */
    data class Saved(val note: String?) : KeyUiState
    data object Invalid : KeyUiState
    data class Error(val message: String) : KeyUiState
}

/** Validates a VirusTotal API key against the real API and stores it in the Keystore-backed store. */
class ApiKeyViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<KeyUiState>(KeyUiState.Idle)
    val state: StateFlow<KeyUiState> = _state

    fun submit(rawKey: String) {
        val key = rawKey.trim()
        if (key.length < 16) {
            _state.value = KeyUiState.Error("An API key is a long string of letters and digits. Please paste the full key.")
            return
        }
        _state.value = KeyUiState.Checking
        viewModelScope.launch {
            when (val result = container.virusTotal.validateApiKey(key)) {
                KeyValidation.Valid -> {
                    container.apiKeyStore.save(key)
                    _state.value = KeyUiState.Saved(null)
                }
                is KeyValidation.LimitedButValid -> {
                    container.apiKeyStore.save(key)
                    _state.value = KeyUiState.Saved(result.message)
                }
                KeyValidation.Invalid -> _state.value = KeyUiState.Invalid
                is KeyValidation.Unreachable -> _state.value = KeyUiState.Error(result.message)
            }
        }
    }

    fun reset() {
        _state.value = KeyUiState.Idle
    }
}
