package com.niro.antivirus

import com.niro.antivirus.core.Formatters
import com.niro.antivirus.core.Sha256
import com.niro.antivirus.data.local.ReportJson
import com.niro.antivirus.data.remote.VtParsers
import com.niro.antivirus.domain.model.DetectionStats
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.ReportOrigin
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.model.Verdict
import com.niro.antivirus.feature.report.vendor.VendorLogoMatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreAndParserTest {
    private val analysisJson = """
        {"data":{"type":"analysis","id":"abc","attributes":{"status":"completed","date":1700000000,
        "stats":{"malicious":1,"suspicious":0,"undetected":1,"harmless":1,"timeout":0,"confirmed-timeout":1,"failure":0,"type-unsupported":2},
        "results":{
          "Kaspersky":{"engine_name":"Kaspersky","category":"malicious","result":"Trojan.Test","method":"blacklist","engine_version":"22.0","engine_update":"20241210"},
          "Microsoft":{"engine_name":"Microsoft","category":"undetected","result":null,"method":"blacklist","engine_version":"1.1","engine_update":"20241209"},
          "Google":{"engine_name":"Google","category":"harmless","result":null}
        }},"meta":{"file_info":{"sha256":"aa","size":42}}}}
    """.trimIndent()

    @Test fun parsesAnalysis() {
        val a = VtParsers.parseAnalysis(analysisJson)
        assertTrue(a.isCompleted)
        assertEquals(1, a.stats.malicious)
        assertEquals(1, a.stats.timeout)
        assertEquals(2, a.stats.unsupported)
        assertEquals(3, a.engines.size)
        assertEquals(42L, a.size)
        val k = a.engines.first { it.engineName == "Kaspersky" }
        assertEquals("Trojan.Test", k.result)
        assertEquals("20241210", k.engineUpdate)
        assertNull(a.engines.first { it.engineName == "Microsoft" }.result)
    }

    @Test fun parsesFileReport() {
        val body = """{"data":{"id":"x","attributes":{"sha256":"x","size":10,"type_description":"Win32 EXE","last_analysis_date":5,
            "last_analysis_stats":{"malicious":2,"suspicious":1,"harmless":0,"undetected":3},
            "last_analysis_results":{"A":{"engine_name":"A","category":"malicious","result":"R"}}}}}"""
        val f = VtParsers.parseFile(body)
        assertEquals("Win32 EXE", f.typeDescription)
        assertEquals(6, f.stats.verdictEngines)
        assertTrue(f.hasAnalysis)
    }

    @Test fun fileWithoutAnalysisIsNotUsable() {
        val f = VtParsers.parseFile("""{"data":{"id":"x","attributes":{"sha256":"x"}}}""")
        assertFalse(f.hasAnalysis)
    }

    @Test fun parsesErrorsAndIds() {
        assertEquals("QuotaExceededError", VtParsers.parseError("""{"error":{"code":"QuotaExceededError","message":"m"}}""").first)
        assertEquals("abc", VtParsers.parseAnalysisId("""{"data":{"id":"abc"}}"""))
        assertEquals("https://u/x", VtParsers.parseUploadUrl("""{"data":"https://u/x"}"""))
    }

    @Test fun sha256OfKnownInput() = runBlocking {
        val hash = Sha256.compute("abc".byteInputStream())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
        assertTrue(Sha256.isValid(hash))
    }

    @Test fun formatsSizes() {
        assertEquals("0 B", Formatters.bytes(0))
        assertEquals("1.0 KB", Formatters.bytes(1024))
        assertEquals("1.5 MB", Formatters.bytes(1_572_864))
        assertEquals("Unknown", Formatters.bytes(-1))
        assertEquals("exe", Formatters.extension("Setup.EXE"))
        assertEquals("", Formatters.extension(".hidden"))
        assertEquals("TM", Formatters.initials("Trend Micro"))
    }

    @Test fun matchesVendorNames() {
        assertEquals("bitdefender", VendorLogoMatcher.logoIdFor("BitDefenderTheta"))
        assertEquals("trendmicro", VendorLogoMatcher.logoIdFor("TrendMicro-HouseCall"))
        assertEquals("trendmicro", VendorLogoMatcher.logoIdFor("Trend Micro"))
        assertEquals("avast", VendorLogoMatcher.logoIdFor("Avast-Mobile"))
        assertEquals("mcafee", VendorLogoMatcher.logoIdFor("McAfee-GW-Edition"))
        assertEquals(VendorLogoMatcher.MICROSOFT, VendorLogoMatcher.logoIdFor("Microsoft"))
        assertEquals("google", VendorLogoMatcher.logoIdFor("Google"))
        assertNull(VendorLogoMatcher.logoIdFor("SomeUnknownVendor"))
    }

    private fun report(mal: Int, sus: Int, clean: Int) = ScanReport(
        "id", "sha", "f.bin", 10, "bin", 1, 2, "completed",
        DetectionStats(malicious = mal, suspicious = sus, harmless = clean),
        listOf(EngineResult("A", "malicious", "R", null, "1", "20240101"), EngineResult("B", "undetected", null, null, null, null)),
        ReportOrigin.NEW_ANALYSIS,
    )

    @Test fun verdictNeverClaimsSafe() {
        assertEquals(Verdict.NO_DETECTIONS, report(0, 0, 70).verdict)
        assertEquals(Verdict.SUSPICIOUS, report(1, 0, 69).verdict)
        assertEquals(Verdict.SUSPICIOUS, report(0, 2, 68).verdict)
        assertEquals(Verdict.MALICIOUS, report(ScanReport.MALICIOUS_THRESHOLD, 0, 60).verdict)
        assertEquals(Verdict.INCONCLUSIVE, report(0, 0, 0).verdict)
        assertEquals(5, report(5, 0, 65).detections)
        assertEquals(70, report(5, 0, 65).ratioTotal)
    }

    @Test fun reportJsonRoundTrips() {
        val r = report(1, 0, 3)
        assertEquals(r, ReportJson.fromJson(ReportJson.toJson(r)))
    }
}
