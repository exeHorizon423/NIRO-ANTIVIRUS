package com.niro.antivirus.feature.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.niro.antivirus.core.Formatters
import com.niro.antivirus.designsystem.BannerKind
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.InfoBanner
import com.niro.antivirus.designsystem.KeyValueRow
import com.niro.antivirus.designsystem.LocalUiMode
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.SectionHeader
import com.niro.antivirus.designsystem.SkeletonBox
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.UiMode
import com.niro.antivirus.domain.model.ScanTarget
import com.niro.antivirus.domain.usecase.ScanFileUseCase

@Composable
fun DetailsScreen(
    vm: ScanFlowViewModel,
    onBack: () -> Unit,
    onUploadConfirmed: () -> Unit,
) {
    val target by vm.selected.collectAsState()
    val hash by vm.hash.collectAsState()
    var confirm by rememberSaveable { mutableStateOf(false) }
    val desktop = LocalUiMode.current == UiMode.Desktop

    NiroScreen(title = "File details", onBack = {
        vm.clearSelection()
        onBack()
    }) {
        CenteredContent {
            val t = target
            if (t == null) {
                SkeletonBox(Modifier.fillMaxWidth().height(180.dp), MaterialTheme.shapes.medium)
                SkeletonBox(Modifier.fillMaxWidth().height(90.dp), MaterialTheme.shapes.medium)
            } else {
                val info: @Composable (Modifier) -> Unit = { mod -> FileInfoCard(t, hash, mod) }
                val actions: @Composable (Modifier) -> Unit = { mod ->
                    UploadPanel(t, hash, mod, onUpload = { confirm = true })
                }
                if (desktop) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                        info(Modifier.weight(3f))
                        actions(Modifier.weight(2f))
                    }
                } else {
                    info(Modifier)
                    actions(Modifier)
                }
            }
        }
    }

    val t = target
    if (confirm && t != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            icon = { Icon(Icons.Outlined.CloudUpload, null) },
            title = { Text("Continue Upload?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("Niro will first look up this file's SHA-256 hash on VirusTotal. If VirusTotal already has a report, nothing is uploaded.")
                    Text(
                        "Otherwise \"${t.displayName}\" (${Formatters.bytes(t.sizeBytes)}) will be sent to VirusTotal for external security analysis. " +
                            "VirusTotal may share uploaded files with security vendors. Do not upload private or confidential files.",
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    vm.startScan()
                    onUploadConfirmed()
                }) { Text("Upload") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun FileInfoCard(target: ScanTarget, hash: HashState, modifier: Modifier) {
    NiroCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            SectionHeader("Selected file")
            KeyValueRow("File name", target.displayName)
            KeyValueRow("File size", Formatters.bytes(target.sizeBytes))
            KeyValueRow("File type", describeType(target))
            when (hash) {
                is HashState.Done -> KeyValueRow("SHA-256", hash.sha256, mono = true)
                is HashState.Computing -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Calculating SHA-256 on this device...", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { hash.progress }, modifier = Modifier.fillMaxWidth())
                }
                is HashState.Failed -> InfoBanner(BannerKind.Error, "Could not read the file", hash.message)
                HashState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun UploadPanel(target: ScanTarget, hash: HashState, modifier: Modifier, onUpload: () -> Unit) {
    val size = target.sizeBytes
    val tooLarge = size > ScanFileUseCase.MAX_UPLOAD_BYTES
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        if (tooLarge) {
            InfoBanner(BannerKind.Error, "File too large", "VirusTotal accepts files up to 650 MB. This file is ${Formatters.bytes(size)}.")
        } else if (size > ScanFileUseCase.DIRECT_UPLOAD_LIMIT_BYTES) {
            InfoBanner(
                BannerKind.Info,
                "Large file",
                "Files over 32 MB use VirusTotal's large-file upload. It can take a while on a slow connection.",
            )
        }
        if (size == 0L) {
            InfoBanner(BannerKind.Warning, "Empty file", "This file has no content, so there is nothing meaningful to scan.")
        }
        InfoBanner(
            BannerKind.Info,
            "Nothing is sent yet",
            "Tapping Upload asks for confirmation first. The file is only sent if VirusTotal does not already know its hash.",
        )
        Button(
            onClick = onUpload,
            enabled = hash is HashState.Done && !tooLarge && size != 0L,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
            Text("  Upload")
        }
        if (hash is HashState.Computing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Upload becomes available once the hash is ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun describeType(target: ScanTarget): String {
    val ext = Formatters.extension(target.displayName).uppercase()
    val mime = target.mimeType
    return when {
        mime != null && ext.isNotEmpty() -> "$ext · $mime"
        mime != null -> mime
        ext.isNotEmpty() -> "$ext file"
        else -> "Unknown"
    }
}
