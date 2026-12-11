package com.niro.antivirus.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niro.antivirus.domain.repository.AppSettings
import com.niro.antivirus.domain.repository.ThemeChoice
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Holds app-wide preferences. `settings` is null until the first value has been read from disk. */
class MainViewModel(private val container: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings?> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch { container.settings.setDesktopMode(enabled) }
    }

    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch { container.settings.setTheme(theme) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { container.settings.setOnboardingCompleted(true) }
    }
}
