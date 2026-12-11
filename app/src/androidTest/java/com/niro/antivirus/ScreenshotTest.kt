package com.niro.antivirus

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.niro.antivirus.designsystem.NiroTheme
import com.niro.antivirus.designsystem.UiMode
import com.niro.antivirus.domain.model.DetectionStats
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.ReportOrigin
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.feature.history.ReportLoad
import com.niro.antivirus.feature.home.HomeScreen
import com.niro.antivirus.feature.report.ReportScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Renders real screens with a TEST FIXTURE report (clearly not shipped in the app) so the layouts,
 * vendor logos and Desktop Mode can be inspected. PNGs are written to the app's external files dir.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String) {
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val engines = listOf(
        EngineResult("Kaspersky", "malicious", "HEUR:Trojan.Test.Gen", "blacklist", "22.0.1", "20241210"),
        EngineResult("Microsoft", "malicious", "Trojan:Win32/Test.A!ml", "blacklist", "1.1.24", "20241210"),
        EngineResult("Google", "suspicious", "Detected", "blacklist", "1733", "20241210"),
        EngineResult("BitDefender", "harmless", null, "blacklist", "7.2", "20241210"),
        EngineResult("Avast", "undetected", null, "blacklist", "23.9", "20241209"),
        EngineResult("McAfee", "undetected", null, "blacklist", "6.0", "20241209"),
        EngineResult("TrendMicro-HouseCall", "undetected", null, "blacklist", "17.0", "20241209"),
        EngineResult("Malwarebytes", "undetected", null, "blacklist", "4.5", "20241208"),
        EngineResult("ESET-NOD32", "undetected", null, "blacklist", "29000", "20241210"),
        EngineResult("Sophos", "undetected", null, "blacklist", "2.5", "20241210"),
        EngineResult("CrowdStrike", "timeout", null, null, null, null),
        EngineResult("SentinelOne (Static ML)", "undetected", null, "blacklist", "24.2", "20241201"),
        EngineResult("Symantec", "undetected", null, "blacklist", "1.21", "20241210"),
        EngineResult("Fortinet", "undetected", null, "blacklist", "7.0", "20241210"),
        EngineResult("Avira", "undetected", null, "blacklist", "8.3", "20241210"),
        EngineResult("ClamAV", "type-unsupported", null, null, null, null),
        EngineResult("SomeUnknownVendor", "undetected", null, "blacklist", "1.0", "20241210"),
    )

    private val report = ScanReport(
        id = "fixture", sha256 = "275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f",
        fileName = "sample-fixture.bin", fileSize = 68, fileType = "Test fixture", analysisDate = 1733800000,
        savedAt = 1733800000, analysisStatus = "completed",
        stats = DetectionStats.fromEngines(engines), engines = engines, origin = ReportOrigin.NEW_ANALYSIS,
    )

    @Test fun homeLight() {
        rule.setContent { NiroTheme(darkTheme = false) { HomeScreen({}, {}, {}, {}) } }
        shot("home-light")
    }

    @Test fun homeDark() {
        rule.setContent { NiroTheme(darkTheme = true) { HomeScreen({}, {}, {}, {}) } }
        shot("home-dark")
    }

    @Test fun reportMobileLight() {
        rule.setContent { NiroTheme(darkTheme = false) { ReportScreen(ReportLoad.Ready(report), false, {}, {}, {}) } }
        shot("report-mobile-light")
    }

    @Test fun reportMobileDark() {
        rule.setContent { NiroTheme(darkTheme = true) { ReportScreen(ReportLoad.Ready(report), false, {}, {}, {}) } }
        shot("report-mobile-dark")
    }

    @Test fun reportDesktopDark() {
        rule.setContent { NiroTheme(darkTheme = true, uiMode = UiMode.Desktop) { ReportScreen(ReportLoad.Ready(report), true, {}, {}, {}) } }
        shot("report-desktop-dark")
    }

    @Test fun reportDesktopLight() {
        rule.setContent { NiroTheme(darkTheme = false, uiMode = UiMode.Desktop) { ReportScreen(ReportLoad.Ready(report), true, {}, {}, {}) } }
        shot("report-desktop-light")
    }
}
