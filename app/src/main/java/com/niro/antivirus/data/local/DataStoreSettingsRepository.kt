package com.niro.antivirus.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.niro.antivirus.domain.repository.AppSettings
import com.niro.antivirus.domain.repository.SettingsRepository
import com.niro.antivirus.domain.repository.ThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "niro_settings")

/** Persists non-secret preferences (onboarding state, Desktop Mode, theme) with Jetpack DataStore. */
class DataStoreSettingsRepository(context: Context) : SettingsRepository {
    private val store = context.applicationContext.dataStore

    override val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            onboardingCompleted = p[ONBOARDING] ?: false,
            desktopMode = p[DESKTOP] ?: false,
            theme = p[THEME]?.let { name -> ThemeChoice.entries.firstOrNull { it.name == name } } ?: ThemeChoice.SYSTEM,
        )
    }

    override suspend fun setOnboardingCompleted(done: Boolean) {
        store.edit { it[ONBOARDING] = done }
    }

    override suspend fun setDesktopMode(enabled: Boolean) {
        store.edit { it[DESKTOP] = enabled }
    }

    override suspend fun setTheme(theme: ThemeChoice) {
        store.edit { it[THEME] = theme.name }
    }

    private companion object {
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val DESKTOP = booleanPreferencesKey("desktop_mode")
        val THEME = stringPreferencesKey("theme")
    }
}
