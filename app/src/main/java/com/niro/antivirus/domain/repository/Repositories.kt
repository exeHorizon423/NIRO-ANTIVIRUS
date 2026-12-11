package com.niro.antivirus.domain.repository

import com.niro.antivirus.domain.model.AnalysisSnapshot
import com.niro.antivirus.domain.model.KeyValidation
import com.niro.antivirus.domain.model.RemoteFile
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.model.ScanTarget
import kotlinx.coroutines.flow.Flow

interface VirusTotalRepository {
    /** Tests [apiKey] with a lightweight request. Never throws for expected failures. */
    suspend fun validateApiKey(apiKey: String): KeyValidation

    /** `GET /files/{sha256}`; returns null when VirusTotal does not know the file. */
    suspend fun getFile(sha256: String): RemoteFile?

    /** `POST /files` (or the large-file upload URL). Returns the analysis id. */
    suspend fun uploadFile(target: ScanTarget, onProgress: (sent: Long, total: Long) -> Unit): String

    /** `POST /files/{sha256}/analyse`: asks VirusTotal to rescan a known file. Returns the analysis id. */
    suspend fun requestRescan(sha256: String): String

    suspend fun getAnalysis(analysisId: String): AnalysisSnapshot
}

interface ApiKeyStore {
    fun hasKey(): Boolean
    fun get(): String?
    fun save(apiKey: String)
    fun clear()

    /** Masked representation safe for display, e.g. `••••••••a1b2`. */
    fun masked(): String?
}

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val desktopMode: Boolean = false,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setOnboardingCompleted(done: Boolean)
    suspend fun setDesktopMode(enabled: Boolean)
    suspend fun setTheme(theme: ThemeChoice)
}

interface HistoryRepository {
    suspend fun all(): List<ScanReport>
    suspend fun get(id: String): ScanReport?
    suspend fun save(report: ScanReport)
    suspend fun delete(id: String)
    suspend fun clear()
}
