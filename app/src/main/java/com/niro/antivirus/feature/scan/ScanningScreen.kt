package com.niro.antivirus.feature.scan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.niro.antivirus.designsystem.BannerKind
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.InfoBanner
import com.niro.antivirus.designsystem.Niro
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.domain.model.ScanStage
import com.niro.antivirus.domain.model.VtErrorKind

@Composable
fun ScanningScreen(
    vm: ScanFlowViewModel,
    onCompleted: (String) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by vm.scan.collectAsState()
    val visited = remember { mutableStateListOf<ScanStage>() }

    val running = state as? ScanUiState.Running
    LaunchedEffect(running?.stage) { running?.stage?.let { if (it !in visited) visited.add(it) } }
    LaunchedEffect(state) {
        (state as? ScanUiState.Completed)?.let { onCompleted(it.reportId) }
    }
    // Leaving while a scan runs cancels it, which is safe: nothing on the device is changed.
    BackHandler(enabled = running != null) { vm.cancelScan() }

    NiroScreen(title = "Scanning", onBack = if (running == null) onBack else null) {
        CenteredContent(maxWidth = 640.dp) {
            when (val s = state) {
                is ScanUiState.Running -> RunningContent(s, visited, onCancel = vm::cancelScan)
                is ScanUiState.Completed -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is ScanUiState.Incomplete -> {
                    InfoBanner(
                        BannerKind.Warning,
                        "Analysis not finished yet",
                        "VirusTotal has not completed this analysis (status: ${s.outcome.lastStatus}). The file was submitted successfully and the analysis continues on VirusTotal. You can check again now or later.",
                    )
                    Button(onClick = { vm.resume(s.outcome) }, modifier = Modifier.fillMaxWidth()) { Text("Check again") }
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
                }
                ScanUiState.Cancelled -> {
                    InfoBanner(
                        BannerKind.Info,
                        "Scan cancelled",
                        "The scan was stopped. If the upload had already finished, VirusTotal may still analyse the file.",
                    )
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
                }
                is ScanUiState.Failed -> {
                    InfoBanner(BannerKind.Error, errorTitle(s.kind), s.message)
                    if (s.kind == VtErrorKind.INVALID_API_KEY || s.kind == VtErrorKind.NO_API_KEY) {
                        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) { Text("Open Settings") }
                    }
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
                }
                ScanUiState.Idle -> {
                    InfoBanner(BannerKind.Info, "No scan in progress", "Select a file and confirm the upload to start a scan.")
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
                }
            }
        }
    }
}

private fun errorTitle(kind: VtErrorKind?): String = when (kind) {
    VtErrorKind.INVALID_API_KEY, VtErrorKind.NO_API_KEY -> "API key problem"
    VtErrorKind.QUOTA_EXCEEDED -> "API quota reached"
    VtErrorKind.RATE_LIMITED -> "Rate limit reached"
    VtErrorKind.NETWORK, VtErrorKind.TIMEOUT -> "Connection problem"
    VtErrorKind.UPLOAD_FAILED -> "Upload failed"
    VtErrorKind.FILE_TOO_LARGE -> "File too large"
    VtErrorKind.FILE_UNREADABLE -> "File unreadable"
    else -> "Scan failed"
}

@Composable
private fun RunningContent(state: ScanUiState.Running, visited: List<ScanStage>, onCancel: () -> Unit) {
    val progress by animateFloatAsState(state.percent / 100f, tween(350), label = "scan-progress")
    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(state.stage.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${state.percent}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp))
            if (state.detail != null) {
                Text(state.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ScanStage.entries.forEach { stage ->
                val status = when {
                    stage == state.stage -> StageStatus.Active
                    stage in visited -> StageStatus.Done
                    stage.ordinal < state.stage.ordinal -> StageStatus.Skipped
                    else -> StageStatus.Pending
                }
                StageRow(stage.label, status)
            }
        }
    }
    Text(
        "Progress reflects real steps and the status VirusTotal reports. Individual engine progress is not available while an analysis runs.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel scan") }
}

private enum class StageStatus { Pending, Active, Done, Skipped }

@Composable
private fun StageRow(label: String, status: StageStatus) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            when (status) {
                StageStatus.Active -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                StageStatus.Done -> Icon(Icons.Outlined.CheckCircle, null, tint = Niro.colors.success, modifier = Modifier.size(20.dp))
                StageStatus.Skipped -> Icon(Icons.Outlined.Remove, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                StageStatus.Pending -> Icon(Icons.Outlined.RadioButtonUnchecked, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            if (status == StageStatus.Skipped) "$label (not needed)" else label,
            style = MaterialTheme.typography.bodyLarge,
            color = when (status) {
                StageStatus.Pending, StageStatus.Skipped -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
