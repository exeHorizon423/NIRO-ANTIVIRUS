package com.niro.antivirus.data.remote

import com.niro.antivirus.domain.model.AnalysisSnapshot
import com.niro.antivirus.domain.model.DetectionStats
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.RemoteFile
import org.json.JSONException
import org.json.JSONObject

/** Pure JSON parsing for VirusTotal API v3 responses (easy to unit test, no Android types). */
object VtParsers {

    fun parseStats(stats: JSONObject?): DetectionStats {
        if (stats == null) return DetectionStats()
        return DetectionStats(
            malicious = stats.optInt("malicious"),
            suspicious = stats.optInt("suspicious"),
            harmless = stats.optInt("harmless"),
            undetected = stats.optInt("undetected"),
            timeout = stats.optInt("timeout") + stats.optInt("confirmed-timeout"),
            failure = stats.optInt("failure"),
            unsupported = stats.optInt("type-unsupported"),
        )
    }

    /** Parses the `results` / `last_analysis_results` object (engine name -> verdict). */
    fun parseEngines(results: JSONObject?): List<EngineResult> {
        if (results == null) return emptyList()
        val out = ArrayList<EngineResult>(results.length())
        val keys = results.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val o = results.optJSONObject(key) ?: continue
            out += EngineResult(
                engineName = o.optString("engine_name").ifBlank { key },
                category = o.optString("category"),
                result = o.optStringOrNull("result"),
                method = o.optStringOrNull("method"),
                engineVersion = o.optStringOrNull("engine_version"),
                engineUpdate = o.optStringOrNull("engine_update"),
            )
        }
        return out.sortedBy { it.engineName.lowercase() }
    }

    /** Parses `GET /files/{sha256}`. */
    fun parseFile(body: String): RemoteFile {
        val data = try {
            JSONObject(body).getJSONObject("data")
        } catch (e: JSONException) {
            throw IllegalArgumentException("Unexpected file response", e)
        }
        val attrs = data.optJSONObject("attributes") ?: JSONObject()
        val engines = parseEngines(attrs.optJSONObject("last_analysis_results"))
        val stats = if (attrs.has("last_analysis_stats")) {
            parseStats(attrs.optJSONObject("last_analysis_stats"))
        } else {
            DetectionStats.fromEngines(engines)
        }
        return RemoteFile(
            sha256 = attrs.optString("sha256").ifBlank { data.optString("id") },
            size = if (attrs.has("size")) attrs.optLong("size") else null,
            typeDescription = attrs.optStringOrNull("type_description"),
            lastAnalysisDate = if (attrs.has("last_analysis_date")) attrs.optLong("last_analysis_date") else null,
            stats = stats,
            engines = engines,
        )
    }

    /** Parses `GET /analyses/{id}`. */
    fun parseAnalysis(body: String): AnalysisSnapshot {
        val root = try {
            JSONObject(body)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Unexpected analysis response", e)
        }
        val attrs = root.optJSONObject("data")?.optJSONObject("attributes") ?: JSONObject()
        val engines = parseEngines(attrs.optJSONObject("results"))
        val stats = if (attrs.has("stats")) parseStats(attrs.optJSONObject("stats")) else DetectionStats.fromEngines(engines)
        val fileInfo = root.optJSONObject("meta")?.optJSONObject("file_info")
        return AnalysisSnapshot(
            status = attrs.optString("status", "queued"),
            stats = stats,
            engines = engines,
            date = if (attrs.has("date")) attrs.optLong("date") else null,
            sha256 = fileInfo?.optStringOrNull("sha256"),
            size = if (fileInfo != null && fileInfo.has("size")) fileInfo.optLong("size") else null,
        )
    }

    /** `{"data":{"type":"analysis","id":"..."}}` -> id */
    fun parseAnalysisId(body: String): String {
        val id = try {
            JSONObject(body).getJSONObject("data").optString("id")
        } catch (e: JSONException) {
            ""
        }
        require(id.isNotBlank()) { "Response did not contain an analysis id" }
        return id
    }

    /** `{"data":"https://..."}` -> url */
    fun parseUploadUrl(body: String): String {
        val url = try {
            JSONObject(body).optString("data")
        } catch (e: JSONException) {
            ""
        }
        require(url.startsWith("https://")) { "Response did not contain a secure upload URL" }
        return url
    }

    /** Returns `(code, message)` of a VirusTotal error body such as `{"error":{"code":"QuotaExceededError"}}`. */
    fun parseError(body: String?): Pair<String?, String?> {
        if (body.isNullOrBlank()) return null to null
        return try {
            val e = JSONObject(body).optJSONObject("error")
            e?.optStringOrNull("code") to e?.optStringOrNull("message")
        } catch (ex: JSONException) {
            null to null
        }
    }

    private fun JSONObject.optStringOrNull(name: String): String? {
        if (!has(name) || isNull(name)) return null
        return optString(name).takeIf { it.isNotBlank() }
    }
}
