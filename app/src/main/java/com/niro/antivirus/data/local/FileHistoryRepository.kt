package com.niro.antivirus.data.local

import android.content.Context
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.repository.HistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keeps one JSON file per report inside the app-private `reports/` folder. Reports contain only
 * VirusTotal results and file metadata - never the scanned file itself.
 */
class FileHistoryRepository(private val directory: File, private val maxEntries: Int = 200) : HistoryRepository {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, "reports"))

    private val lock = Mutex()

    override suspend fun all(): List<ScanReport> = lock.withLock {
        withContext(Dispatchers.IO) {
            directory.listFiles { f -> f.extension == "json" }
                ?.mapNotNull { runCatching { ReportJson.fromJson(it.readText()) }.getOrNull() }
                ?.sortedByDescending { it.savedAt }
                .orEmpty()
        }
    }

    override suspend fun get(id: String): ScanReport? = lock.withLock {
        withContext(Dispatchers.IO) {
            val f = fileFor(id)
            if (f.exists()) runCatching { ReportJson.fromJson(f.readText()) }.getOrNull() else null
        }
    }

    override suspend fun save(report: ScanReport) {
        lock.withLock {
            withContext(Dispatchers.IO) {
                directory.mkdirs()
                fileFor(report.id).writeText(ReportJson.toJson(report))
                val files = directory.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.lastModified() }
                files.dropLast(maxEntries).forEach { it.delete() }
            }
        }
    }

    override suspend fun delete(id: String) {
        lock.withLock { withContext(Dispatchers.IO) { fileFor(id).delete() } }
    }

    override suspend fun clear() {
        lock.withLock {
            withContext(Dispatchers.IO) { directory.listFiles()?.forEach { it.delete() } }
        }
    }

    private fun fileFor(id: String) = File(directory, id.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")
}
