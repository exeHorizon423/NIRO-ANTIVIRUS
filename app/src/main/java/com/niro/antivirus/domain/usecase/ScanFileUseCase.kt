package com.niro.antivirus.domain.usecase

import com.niro.antivirus.core.Sha256
import com.niro.antivirus.domain.model.AnalysisSnapshot
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.ReportOrigin
import com.niro.antivirus.domain.model.ScanEvent
import com.niro.antivirus.domain.model.ScanOutcome
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.model.ScanStage
import com.niro.antivirus.domain.model.ScanTarget
import com.niro.antivirus.domain.model.VtErrorKind
import com.niro.antivirus.domain.model.VtException
import com.niro.antivirus.domain.repository.VirusTotalRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/**
 * Orchestrates the whole VirusTotal workflow:
 * hash -> look for an existing report -> (upload -> poll) -> final report.
 *
 * Every [ScanEvent] reflects something that really happened (bytes hashed, bytes uploaded,
 * the status string VirusTotal returned). Nothing is simulated.
 */
class ScanFileUseCase(
    private val repository: VirusTotalRepository,
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    /** Delays (ms) between status polls; the last value repeats. Free API keys allow only 4 requests/min. */
    private val pollDelaysMs: List<Long> = listOf(8_000, 12_000, 15_000, 20_000),
    private val maxWaitMs: Long = 12 * 60_000L,
) {
    /**
     * Scans [target]. If [knownSha256] is supplied it is trusted (it was computed from the same file).
     * When [allowExistingReport] is false the existing report is ignored and a fresh analysis is requested.
     */
    suspend fun scan(
        target: ScanTarget,
        knownSha256: String?,
        onEvent: (ScanEvent) -> Unit,
    ): ScanOutcome {
        onEvent(ScanEvent(ScanStage.PREPARING, 1, "Reading file information"))
        if (target.sizeBytes > MAX_UPLOAD_BYTES) {
            throw VtException(
                VtErrorKind.FILE_TOO_LARGE,
                "This file is larger than the 650 MB limit that VirusTotal accepts.",
            )
        }

        val sha = knownSha256 ?: run {
            onEvent(ScanEvent(ScanStage.HASHING, 4, "Calculating SHA-256 on this device"))
            val size = target.sizeBytes
            Sha256.compute(target.openStream()) { read ->
                val fraction = if (size > 0) read.toDouble() / size else 1.0
                onEvent(ScanEvent(ScanStage.HASHING, 4 + (fraction * 10).toInt().coerceIn(0, 10)))
            }
        }
        onEvent(ScanEvent(ScanStage.HASHING, 15, "SHA-256 ready"))

        currentCoroutineContext().ensureActive()
        onEvent(ScanEvent(ScanStage.CHECKING, 18, "Looking up the hash on VirusTotal (the file is not sent)"))
        val existing = repository.getFile(sha)
        if (existing != null && existing.hasAnalysis) {
            onEvent(ScanEvent(ScanStage.RETRIEVING, 92, "A report already exists - no upload needed"))
            val report = ScanReport(
                id = newId(sha),
                sha256 = sha,
                fileName = target.displayName,
                fileSize = target.sizeBytes.takeIf { it >= 0 } ?: existing.size ?: -1,
                fileType = existing.typeDescription ?: target.mimeType ?: "Unknown",
                analysisDate = existing.lastAnalysisDate ?: nowSeconds(),
                savedAt = nowSeconds(),
                analysisStatus = "completed",
                stats = existing.stats,
                engines = existing.engines,
                origin = ReportOrigin.EXISTING_REPORT,
            )
            onEvent(ScanEvent(ScanStage.COMPLETED, 100))
            return ScanOutcome.Completed(report)
        }

        currentCoroutineContext().ensureActive()
        onEvent(ScanEvent(ScanStage.UPLOADING, 25, "Uploading file to VirusTotal"))
        val analysisId = repository.uploadFile(target) { sent, total ->
            val fraction = if (total > 0) sent.toDouble() / total else 1.0
            onEvent(
                ScanEvent(
                    ScanStage.UPLOADING,
                    25 + (fraction * 35).toInt().coerceIn(0, 35),
                    "Uploaded $sent of $total bytes",
                ),
            )
        }
        onEvent(ScanEvent(ScanStage.SUBMITTING, 62, "VirusTotal accepted the file and queued an analysis"))
        return pollAndBuild(analysisId, sha, target.displayName, target.sizeBytes, target.mimeType, onEvent)
    }

    /** Asks VirusTotal to rescan an already-known file by hash (no upload). */
    suspend fun rescan(
        sha256: String,
        fileName: String,
        fileSize: Long,
        onEvent: (ScanEvent) -> Unit,
    ): ScanOutcome {
        onEvent(ScanEvent(ScanStage.SUBMITTING, 30, "Requesting a fresh analysis by hash (no upload)"))
        val id = repository.requestRescan(sha256)
        return pollAndBuild(id, sha256, fileName, fileSize, null, onEvent)
    }

    /** Resumes waiting for an analysis that was previously reported as incomplete. */
    suspend fun resume(
        analysisId: String,
        sha256: String,
        fileName: String,
        fileSize: Long,
        onEvent: (ScanEvent) -> Unit,
    ): ScanOutcome = pollAndBuild(analysisId, sha256, fileName, fileSize, null, onEvent)

    private suspend fun pollAndBuild(
        analysisId: String,
        sha: String,
        fileName: String,
        fileSize: Long,
        mime: String?,
        onEvent: (ScanEvent) -> Unit,
    ): ScanOutcome {
        var waited = 0L
        var attempt = 0
        var snapshot: AnalysisSnapshot
        while (true) {
            currentCoroutineContext().ensureActive()
            snapshot = repository.getAnalysis(analysisId)
            if (snapshot.isCompleted) break
            val percent = if (snapshot.status == "in-progress") 80 else 68
            onEvent(
                ScanEvent(
                    ScanStage.WAITING,
                    percent,
                    "VirusTotal reports the analysis as \"${snapshot.status}\" (check ${attempt + 1})",
                ),
            )
            val pause = pollDelaysMs[minOf(attempt, pollDelaysMs.lastIndex)]
            if (waited + pause > maxWaitMs) {
                return ScanOutcome.Incomplete(analysisId, sha, fileName, fileSize, snapshot.status)
            }
            sleep(pause)
            waited += pause
            attempt++
        }

        onEvent(ScanEvent(ScanStage.RETRIEVING, 92, "Analysis finished - collecting engine results"))
        // File metadata (type description) is best-effort: the verdicts always come from the analysis itself.
        val meta = try {
            repository.getFile(sha)
        } catch (e: VtException) {
            if (e.kind == VtErrorKind.INVALID_API_KEY) throw e
            null
        }
        val engines: List<EngineResult> = snapshot.engines
        val report = ScanReport(
            id = newId(sha),
            sha256 = sha,
            fileName = fileName,
            fileSize = fileSize.takeIf { it >= 0 } ?: snapshot.size ?: meta?.size ?: -1,
            fileType = meta?.typeDescription ?: mime ?: "Unknown",
            analysisDate = snapshot.date ?: nowSeconds(),
            savedAt = nowSeconds(),
            analysisStatus = snapshot.status,
            stats = snapshot.stats,
            engines = engines,
            origin = ReportOrigin.NEW_ANALYSIS,
        )
        onEvent(ScanEvent(ScanStage.COMPLETED, 100))
        return ScanOutcome.Completed(report)
    }

    private fun newId(sha: String) = "${sha.take(12)}-${nowSeconds()}"

    companion object {
        /** VirusTotal accepts files up to 32 MB directly and up to 650 MB through an upload URL. */
        const val DIRECT_UPLOAD_LIMIT_BYTES = 32L * 1024 * 1024
        const val MAX_UPLOAD_BYTES = 650L * 1024 * 1024
    }
}
