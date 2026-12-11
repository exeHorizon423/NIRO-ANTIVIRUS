package com.niro.antivirus.feature.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.Space

private data class Section(val title: String, val body: String)

private val termsSections = listOf(
    Section(
        "1. What Niro Antivirus is",
        "Niro Antivirus is a tool that lets you check files you choose with the VirusTotal service. It is not real-time or device-wide antivirus software, it does not monitor your device in the background, and it cannot remove malware.",
    ),
    Section(
        "2. Your VirusTotal account",
        "You supply your own VirusTotal API key. You are responsible for following the VirusTotal Terms of Service and API usage rules. The free public API is limited and is meant for personal, non-commercial use.",
    ),
    Section(
        "3. Results are informational",
        "Results are produced by third-party engines and can contain false positives and false negatives. A file with no detections is not guaranteed to be safe, and a detection does not prove a file is malicious. You decide what to do with a file.",
    ),
    Section(
        "4. Your files",
        "Niro only reads files you select. It never executes, modifies, moves or deletes them. A file is uploaded to VirusTotal only after you confirm, and only when VirusTotal does not already have a report for its hash.",
    ),
    Section(
        "5. No warranty",
        "The app is provided \"as is\", without warranty of any kind. To the extent permitted by law, the authors are not liable for damage resulting from the use of the app or from decisions based on its results.",
    ),
)

private val privacySections = listOf(
    Section(
        "What stays on your device",
        "Your VirusTotal API key is encrypted with a key held in the Android Keystore and stored only in the app's private storage. Your scan history (file names, hashes and engine results) is stored locally and can be cleared at any time in Settings. Niro has no account system, no analytics and no advertising.",
    ),
    Section(
        "What is sent to VirusTotal",
        "For every scan Niro sends the SHA-256 hash of the selected file to VirusTotal to look for an existing report. If none exists, and only after you confirm, the file itself and its file name are uploaded. Files uploaded to VirusTotal can be viewed and shared by VirusTotal with security vendors and researchers, so never upload private or confidential files. Your API key is sent with each request so VirusTotal can authenticate you.",
    ),
    Section(
        "Permissions",
        "Niro asks for internet access to reach VirusTotal. Storage access is optional and read-only: it lets Niro's own file browser list your folders. Without it you can still pick files with the Android file picker. Niro never writes to your storage.",
    ),
    Section(
        "Your choices",
        "You can remove your API key, clear your scan history and revoke storage access at any time. Removing the app deletes all locally stored data. To manage files already uploaded to VirusTotal, use your VirusTotal account.",
    ),
    Section(
        "Third parties",
        "VirusTotal (a Google company) processes the data you send it under its own terms and privacy policy. Niro does not send data anywhere else.",
    ),
)

@Composable
fun LegalScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    NiroScreen(title = "Terms & Privacy Policy", onBack = onBack) {
        CenteredContent(maxWidth = 820.dp) {
            TabRow(selectedTabIndex = tab, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Terms of Service") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Privacy Policy") })
            }
            val sections = if (tab == 0) termsSections else privacySections
            sections.forEach { s ->
                NiroCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.title, style = MaterialTheme.typography.titleSmall)
                        Text(s.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private data class Library(val name: String, val license: String, val note: String)

private val libraries = listOf(
    Library("Kotlin and kotlinx.coroutines", "Apache License 2.0", "JetBrains"),
    Library("AndroidX (Core, Activity, Lifecycle, Navigation, DataStore)", "Apache License 2.0", "Google / Android Open Source Project"),
    Library("Jetpack Compose and Material 3", "Apache License 2.0", "Google / Android Open Source Project"),
    Library("Material Icons Extended", "Apache License 2.0", "Google"),
    Library("OkHttp and Okio", "Apache License 2.0", "Square, Inc."),
    Library(
        "Simple Icons (vendor logo glyphs)",
        "CC0 1.0 Universal",
        "simpleicons.org. The brand names and logos shown next to engine results are trademarks of their respective owners and are used only to identify the vendor.",
    ),
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    NiroScreen(title = "Open Source Licenses", onBack = onBack) {
        CenteredContent(maxWidth = 820.dp) {
            Text(
                "Niro Antivirus is built with these open source components.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            libraries.forEach { lib ->
                NiroCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(lib.name, style = MaterialTheme.typography.titleSmall)
                        Text(lib.license, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(lib.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
