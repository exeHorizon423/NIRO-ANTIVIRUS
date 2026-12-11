package com.niro.antivirus.data.local

import com.niro.antivirus.domain.model.DetectionStats
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.ReportOrigin
import com.niro.antivirus.domain.model.ScanReport
import org.json.JSONArray
import org.json.JSONObject

/** JSON (de)serialisation of [ScanReport] for the on-device history. */
object ReportJson {
    fun toJson(r: ScanReport): String {
        val o = JSONObject()
        o.put("id", r.id)
        o.put("sha256", r.sha256)
        o.put("fileName", r.fileName)
        o.put("fileSize", r.fileSize)
        o.put("fileType", r.fileType)
        o.put("analysisDate", r.analysisDate)
        o.put("savedAt", r.savedAt)
        o.put("analysisStatus", r.analysisStatus)
        o.put("origin", r.origin.name)
        o.put(
            "stats",
            JSONObject()
                .put("malicious", r.stats.malicious)
                .put("suspicious", r.stats.suspicious)
                .put("harmless", r.stats.harmless)
                .put("undetected", r.stats.undetected)
                .put("timeout", r.stats.timeout)
                .put("failure", r.stats.failure)
                .put("unsupported", r.stats.unsupported),
        )
        val engines = JSONArray()
        for (e in r.engines) {
            engines.put(
                JSONObject()
                    .put("name", e.engineName)
                    .put("category", e.category)
                    .put("result", e.result ?: JSONObject.NULL)
                    .put("method", e.method ?: JSONObject.NULL)
                    .put("version", e.engineVersion ?: JSONObject.NULL)
                    .put("update", e.engineUpdate ?: JSONObject.NULL),
            )
        }
        o.put("engines", engines)
        return o.toString()
    }

    fun fromJson(text: String): ScanReport {
        val o = JSONObject(text)
        val s = o.getJSONObject("stats")
        val arr = o.getJSONArray("engines")
        val engines = (0 until arr.length()).map { i ->
            val e = arr.getJSONObject(i)
            EngineResult(
                engineName = e.getString("name"),
                category = e.getString("category"),
                result = e.optNullable("result"),
                method = e.optNullable("method"),
                engineVersion = e.optNullable("version"),
                engineUpdate = e.optNullable("update"),
            )
        }
        return ScanReport(
            id = o.getString("id"),
            sha256 = o.getString("sha256"),
            fileName = o.getString("fileName"),
            fileSize = o.getLong("fileSize"),
            fileType = o.getString("fileType"),
            analysisDate = o.getLong("analysisDate"),
            savedAt = o.getLong("savedAt"),
            analysisStatus = o.getString("analysisStatus"),
            stats = DetectionStats(
                malicious = s.optInt("malicious"),
                suspicious = s.optInt("suspicious"),
                harmless = s.optInt("harmless"),
                undetected = s.optInt("undetected"),
                timeout = s.optInt("timeout"),
                failure = s.optInt("failure"),
                unsupported = s.optInt("unsupported"),
            ),
            engines = engines,
            origin = runCatching { ReportOrigin.valueOf(o.getString("origin")) }.getOrDefault(ReportOrigin.NEW_ANALYSIS),
        )
    }

    private fun JSONObject.optNullable(name: String): String? =
        if (!has(name) || isNull(name)) null else getString(name)
}
