package com.niro.antivirus.domain.model

import java.io.InputStream

/** A file the user picked. Implementations live in the data layer (content URI or plain file). */
interface ScanTarget {
    val displayName: String
    val sizeBytes: Long
    val mimeType: String?

    /** Opens a fresh read-only stream. The caller must close it. The file is never executed or modified. */
    fun openStream(): InputStream
}

/** VirusTotal verdict categories as returned per engine. */
object Category {
    const val MALICIOUS = "malicious"
    const val SUSPICIOUS = "suspicious"
    const val HARMLESS = "harmless"
    const val UNDETECTED = "undetected"
    const val TIMEOUT = "timeout"
    const val FAILURE = "failure"
    const val UNSUPPORTED = "type-unsupported"
}

data class EngineResult(
    val engineName: String,
    val category: String,
    val result: String?,
    val method: String?,
    val engineVersion: String?,
    val engineUpdate: String?,
)

data class DetectionStats(
    val malicious: Int = 0,
    val suspicious: Int = 0,
    val harmless: Int = 0,
    val undetected: Int = 0,
    val timeout: Int = 0,
    val failure: Int = 0,
    val unsupported: Int = 0,
) {
    /** Engines that produced an actual verdict - the denominator of the "5 / 70" ratio. */
    val verdictEngines: Int get() = malicious + suspicious + harmless + undetected

    /** Engines that were listed but could not give a verdict. */
    val notCompleted: Int get() = timeout + failure + unsupported

    companion object {
        fun fromEngines(engines: List<EngineResult>): DetectionStats {
            var s = DetectionStats()
            for (e in engines) {
                s = when (e.category) {
                    Category.MALICIOUS -> s.copy(malicious = s.malicious + 1)
                    Category.SUSPICIOUS -> s.copy(suspicious = s.suspicious + 1)
                    Category.HARMLESS -> s.copy(harmless = s.harmless + 1)
                    Category.UNDETECTED -> s.copy(undetected = s.undetected + 1)
                    "timeout", "confirmed-timeout" -> s.copy(timeout = s.timeout + 1)
                    Category.FAILURE -> s.copy(failure = s.failure + 1)
                    Category.UNSUPPORTED -> s.copy(unsupported = s.unsupported + 1)
                    else -> s
                }
            }
            return s
        }
    }
}

enum class ReportOrigin { EXISTING_REPORT, NEW_ANALYSIS }

/** Security status derived from detection counts. Never claims a file is guaranteed safe. */
enum class Verdict { NO_DETECTIONS, SUSPICIOUS, MALICIOUS, INCONCLUSIVE }

data class ScanReport(
    val id: String,
    val sha256: String,
    val fileName: String,
    val fileSize: Long,
    val fileType: String,
    /** Epoch seconds of the VirusTotal analysis this report is based on. */
    val analysisDate: Long,
    /** Epoch seconds at which the report was stored on this device. */
    val savedAt: Long,
    val analysisStatus: String,
    val stats: DetectionStats,
    val engines: List<EngineResult>,
    val origin: ReportOrigin,
) {
    /** Engines flagged as malicious, matching the VirusTotal "x / y" convention. */
    val detections: Int get() = stats.malicious
    val ratioTotal: Int get() = stats.verdictEngines
    val totalEngines: Int get() = maxOf(engines.size, stats.verdictEngines + stats.notCompleted)

    val verdict: Verdict
        get() = when {
            stats.verdictEngines == 0 -> Verdict.INCONCLUSIVE
            stats.malicious >= MALICIOUS_THRESHOLD -> Verdict.MALICIOUS
            stats.malicious + stats.suspicious >= 1 -> Verdict.SUSPICIOUS
            else -> Verdict.NO_DETECTIONS
        }

    companion object {
        /** Number of malicious engine verdicts from which a file is labelled "likely malicious". */
        const val MALICIOUS_THRESHOLD = 4
    }
}

/** Data returned for a hash lookup on VirusTotal. */
data class RemoteFile(
    val sha256: String,
    val size: Long?,
    val typeDescription: String?,
    val lastAnalysisDate: Long?,
    val stats: DetectionStats,
    val engines: List<EngineResult>,
) {
    val hasAnalysis: Boolean get() = engines.isNotEmpty() && stats.verdictEngines > 0
}

/** Snapshot of `GET /analyses/{id}`. */
data class AnalysisSnapshot(
    /** `queued`, `in-progress` or `completed`. */
    val status: String,
    val stats: DetectionStats,
    val engines: List<EngineResult>,
    val date: Long?,
    val sha256: String?,
    val size: Long?,
) {
    val isCompleted: Boolean get() = status == "completed"
}

/** Result of testing an API key. */
sealed interface KeyValidation {
    data object Valid : KeyValidation
    data object Invalid : KeyValidation

    /** The key is accepted but the quota or rate limit currently blocks requests. */
    data class LimitedButValid(val message: String) : KeyValidation
    data class Unreachable(val message: String) : KeyValidation
}

enum class VtErrorKind {
    NO_API_KEY, INVALID_API_KEY, QUOTA_EXCEEDED, RATE_LIMITED, NETWORK, TIMEOUT,
    FILE_TOO_LARGE, NOT_FOUND, SERVER, UPLOAD_FAILED, BAD_RESPONSE, FILE_UNREADABLE,
}

class VtException(
    val kind: VtErrorKind,
    override val message: String,
    val retryAfterSeconds: Long? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

enum class ScanStage(val label: String) {
    PREPARING("Preparing File"),
    HASHING("Calculating SHA-256"),
    CHECKING("Checking Existing Report"),
    UPLOADING("Uploading File"),
    SUBMITTING("Submitting Analysis"),
    WAITING("Waiting for Antivirus Engines"),
    RETRIEVING("Retrieving Results"),
    COMPLETED("Scan Completed"),
}

/** Progress notification emitted while a scan runs. [percent] is 1..100. */
data class ScanEvent(val stage: ScanStage, val percent: Int, val detail: String? = null)

sealed interface ScanOutcome {
    data class Completed(val report: ScanReport) : ScanOutcome

    /** The analysis was submitted but VirusTotal had not finished before we stopped waiting. */
    data class Incomplete(
        val analysisId: String,
        val sha256: String,
        val fileName: String,
        val fileSize: Long,
        val lastStatus: String,
    ) : ScanOutcome
}
