package com.niro.antivirus.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.niro.antivirus.data.local.DataStoreSettingsRepository
import com.niro.antivirus.data.local.FileHistoryRepository
import com.niro.antivirus.data.local.SecureApiKeyStore
import com.niro.antivirus.data.remote.VirusTotalClient
import com.niro.antivirus.data.storage.StorageBrowser
import com.niro.antivirus.domain.repository.ApiKeyStore
import com.niro.antivirus.domain.repository.HistoryRepository
import com.niro.antivirus.domain.repository.SettingsRepository
import com.niro.antivirus.domain.repository.VirusTotalRepository
import com.niro.antivirus.domain.usecase.ScanFileUseCase

/** Hand-written dependency container (no DI framework needed for an app this size). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val apiKeyStore: ApiKeyStore = SecureApiKeyStore(appContext)
    val settings: SettingsRepository = DataStoreSettingsRepository(appContext)
    val history: HistoryRepository = FileHistoryRepository(appContext)
    val virusTotal: VirusTotalRepository = VirusTotalClient(apiKeyProvider = { apiKeyStore.get() })
    val storageBrowser = StorageBrowser(appContext)
    val scanFile = ScanFileUseCase(virusTotal)
}

class NiroApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as NiroApp).container

/** Creates a ViewModel from a lambda; keeps screens free of boilerplate factories. */
fun <T : ViewModel> viewModelFactory(producer: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <V : ViewModel> create(modelClass: Class<V>): V = producer() as V
    }
