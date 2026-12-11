package com.niro.antivirus.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.niro.antivirus.core.Formatters
import com.niro.antivirus.designsystem.EmptyState
import com.niro.antivirus.designsystem.Niro
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.SkeletonBox
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.StatusPill
import com.niro.antivirus.designsystem.contentMaxWidth
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.model.Verdict
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Color

/** Short status label + colours for a saved report. */
@Composable
fun verdictChip(report: ScanReport): Triple<String, Color, Color> {
    val c = Niro.colors
    return when (report.verdict) {
        Verdict.NO_DETECTIONS -> Triple("No detections", c.success, c.successContainer)
        Verdict.SUSPICIOUS -> Triple("Review", c.warning, c.warningContainer)
        Verdict.MALICIOUS -> Triple("Likely malicious", c.danger, c.dangerContainer)
        Verdict.INCONCLUSIVE -> Triple("No verdict", c.neutral, c.neutralContainer)
    }
}

/** One saved scan: file name, date, detection ratio and final status. */
@Composable
fun HistoryRow(report: ScanReport, onClick: () -> Unit, modifier: Modifier = Modifier, onDelete: (() -> Unit)? = null) {
    val (label, fg, bg) = verdictChip(report)
    NiroCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(report.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    Formatters.dateTime(report.analysisDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${report.detections} / ${report.ratioTotal}", style = MaterialTheme.typography.titleSmall)
                StatusPill(label, fg, bg)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete report") }
            }
        }
    }
}

@Composable
fun HistorySkeleton(rows: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        repeat(rows) { SkeletonBox(Modifier.fillMaxWidth().height(64.dp), MaterialTheme.shapes.medium) }
    }
}

@Composable
fun HistoryScreen(vm: HistoryViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val items by vm.items.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    NiroScreen(
        title = "Scan history",
        onBack = onBack,
        actions = {
            if (!items.isNullOrEmpty()) {
                TextButton(onClick = { confirmClear = true }) { Text("Clear all") }
            }
        },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = contentMaxWidth()).fillMaxWidth().padding(horizontal = Space.lg)) {
                val list = items
                when {
                    list == null -> HistorySkeleton(5)
                    list.isEmpty() -> EmptyState(Icons.Outlined.History, "No scans yet", "Reports you create are saved here on this device.")
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxSize()) {
                        items(list, key = { it.id }) { r ->
                            HistoryRow(r, onClick = { onOpen(r.id) }, onDelete = { vm.delete(r.id) })
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear scan history?") },
            text = { Text("All saved reports will be removed from this device. Your files are not touched.") },
            confirmButton = { TextButton(onClick = { vm.clearAll(); confirmClear = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}
