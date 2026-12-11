package com.niro.antivirus.feature.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.EmptyState
import com.niro.antivirus.designsystem.LocalUiMode
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.SectionHeader
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.UiMode
import com.niro.antivirus.feature.history.HistoryRow
import com.niro.antivirus.feature.history.HistorySkeleton
import com.niro.antivirus.feature.history.HistoryViewModel

@Composable
fun FileScanScreen(
    history: HistoryViewModel,
    onBack: () -> Unit,
    onSystemPicker: () -> Unit,
    onBrowser: () -> Unit,
    onOpenReport: (String) -> Unit,
    onAllHistory: () -> Unit,
) {
    val items by history.items.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { history.refresh() }
    val desktop = LocalUiMode.current == UiMode.Desktop

    NiroScreen(title = "File Scan", onBack = onBack) {
        CenteredContent {
            val methods: @Composable (Modifier) -> Unit = { mod ->
                Column(mod, verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    SectionHeader("Choose how to select a file")
                    MethodCard(
                        Icons.Outlined.PhoneAndroid,
                        "Android file picker",
                        "Use the system file picker. Recommended: it works on every Android version without extra access.",
                        onSystemPicker,
                    )
                    MethodCard(
                        Icons.Outlined.FolderOpen,
                        "Niro file browser",
                        "Browse folders inside Niro with search and sorting. May need storage access or a granted folder.",
                        onBrowser,
                    )
                }
            }
            val recent: @Composable (Modifier) -> Unit = { mod ->
                Column(mod, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("Recent scans", Modifier.weight(1f))
                        if (!items.isNullOrEmpty()) TextButton(onClick = onAllHistory) { Text("View all") }
                    }
                    val list = items
                    when {
                        list == null -> HistorySkeleton()
                        list.isEmpty() -> EmptyState(Icons.Outlined.History, "No scans yet", "Your finished scans appear here.")
                        else -> list.take(6).forEach { r -> HistoryRow(r, onClick = { onOpenReport(r.id) }) }
                    }
                }
            }
            if (desktop) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
                    methods(Modifier.weight(1f))
                    recent(Modifier.weight(1f))
                }
            } else {
                methods(Modifier)
                recent(Modifier)
            }
        }
    }
}

@Composable
private fun MethodCard(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    NiroCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp).size(28.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
