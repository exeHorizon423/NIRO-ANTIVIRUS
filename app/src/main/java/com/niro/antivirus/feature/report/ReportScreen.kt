package com.niro.antivirus.feature.report

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.niro.antivirus.core.Formatters
import com.niro.antivirus.designsystem.BannerKind
import com.niro.antivirus.designsystem.DetectionGauge
import com.niro.antivirus.designsystem.EmptyState
import com.niro.antivirus.designsystem.InfoBanner
import com.niro.antivirus.designsystem.KeyValueRow
import com.niro.antivirus.designsystem.Niro
import com.niro.antivirus.designsystem.NiroBackdrop
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroTopBar
import com.niro.antivirus.designsystem.SectionHeader
import com.niro.antivirus.designsystem.SegmentedBar
import com.niro.antivirus.designsystem.SkeletonBox
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.StatusPill
import com.niro.antivirus.domain.model.Category
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.ReportOrigin
import com.niro.antivirus.domain.model.ScanReport
import com.niro.antivirus.domain.model.Verdict
import com.niro.antivirus.feature.history.ReportLoad
import com.niro.antivirus.feature.report.vendor.VendorLogo

private data class VerdictUi(val title: String, val detail: String, val fg: Color, val bg: Color, val icon: ImageVector)

@Composable
private fun verdictUi(v: Verdict): VerdictUi {
    val c = Niro.colors
    return when (v) {
        Verdict.NO_DETECTIONS -> VerdictUi(
            "No engines flagged this file",
            "No security vendor reported a detection. This is not a guarantee that the file is safe.",
            c.success, c.successContainer, Icons.Outlined.CheckCircle,
        )
        Verdict.SUSPICIOUS -> VerdictUi(
            "Possible threat - review",
            "At least one engine flagged this file. Detections can be false positives, so check the vendor results below.",
            c.warning, c.warningContainer, Icons.Outlined.WarningAmber,
        )
        Verdict.MALICIOUS -> VerdictUi(
            "Likely malicious",
            "Several engines identified this file as malicious. Do not open or run it.",
            c.danger, c.dangerContainer, Icons.Outlined.ErrorOutline,
        )
        Verdict.INCONCLUSIVE -> VerdictUi(
            "No verdict available",
            "VirusTotal did not return a usable verdict for this file.",
            c.neutral, c.neutralContainer, Icons.Outlined.HelpOutline,
        )
    }
}

private enum class VendorFilter(val label: String) {
    ALL("All"), FLAGGED("Flagged"), CLEAN("Clean"), UNAVAILABLE("No verdict")
}

private fun EngineResult.matches(f: VendorFilter): Boolean = when (f) {
    VendorFilter.ALL -> true
    VendorFilter.FLAGGED -> category == Category.MALICIOUS || category == Category.SUSPICIOUS
    VendorFilter.CLEAN -> category == Category.HARMLESS || category == Category.UNDETECTED
    VendorFilter.UNAVAILABLE -> category !in setOf(Category.MALICIOUS, Category.SUSPICIOUS, Category.HARMLESS, Category.UNDETECTED)
}

private fun severity(category: String): Int = when (category) {
    Category.MALICIOUS -> 0
    Category.SUSPICIOUS -> 1
    Category.HARMLESS -> 3
    Category.UNDETECTED -> 4
    else -> 5
}

@Composable
fun ReportScreen(
    state: ReportLoad,
    desktop: Boolean,
    onBack: () -> Unit,
    onRescan: (ScanReport) -> Unit,
    onDelete: (ScanReport) -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NiroTopBar("Scan report", onBack) },
    ) { padding ->
        NiroBackdrop {
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (state) {
                    ReportLoad.Loading -> ReportSkeleton()
                    ReportLoad.Missing -> EmptyState(
                        Icons.Outlined.HelpOutline,
                        "Report not found",
                        "This report is no longer stored on this device.",
                    )
                    is ReportLoad.Ready -> ReportContent(state.report, desktop, onRescan, onDelete)
                }
            }
        }
    }
}

@Composable
private fun ReportSkeleton() {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        SkeletonBox(Modifier.fillMaxWidth().height(96.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(200.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(160.dp))
    }
}

@Composable
private fun ReportContent(
    report: ScanReport,
    desktop: Boolean,
    onRescan: (ScanReport) -> Unit,
    onDelete: (ScanReport) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(VendorFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    val engines = remember(report, filter, query) {
        report.engines
            .filter { it.matches(filter) && (query.isBlank() || it.engineName.contains(query.trim(), ignoreCase = true)) }
            .sortedWith(compareBy<EngineResult> { severity(it.category) }.thenBy { it.engineName.lowercase() })
    }

    if (desktop) {
        Row(Modifier.fillMaxSize().padding(horizontal = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            Column(
                Modifier.width(400.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                SummaryBlock(report, onRescan, onDelete)
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 340.dp),
                modifier = Modifier.weight(1f).fillMaxSize(),
                contentPadding = PaddingValues(bottom = Space.lg),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                vendorSection(report, engines, filter, { filter = it }, query, { query = it })
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 340.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.lg, end = Space.lg, bottom = Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) { SummaryBlock(report, onRescan, onDelete) }
            }
            vendorSection(report, engines, filter, { filter = it }, query, { query = it })
        }
    }
}

/** Verdict, detection statistics and file information - the "details" half of the report. */
@Composable
private fun SummaryBlock(report: ScanReport, onRescan: (ScanReport) -> Unit, onDelete: (ScanReport) -> Unit) {
    val ui = verdictUi(report.verdict)
    val c = Niro.colors

    NiroCard(containerColor = ui.bg) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
                Icon(ui.icon, null, tint = ui.fg, modifier = Modifier.size(28.dp))
                Text(ui.title, style = MaterialTheme.typography.titleLarge, color = ui.fg)
            }
            Text(ui.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }

    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            SectionHeader("Detection summary")
            Row(horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically) {
                DetectionGauge(report.detections, report.ratioTotal, ui.fg.takeIf { report.detections > 0 } ?: c.success)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Detection: ${report.detections} / ${report.ratioTotal}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Malicious verdicts out of the engines that returned a verdict.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SegmentedBar(
                listOf(
                    report.stats.malicious to c.danger,
                    report.stats.suspicious to c.warning,
                    report.stats.harmless to c.success,
                    report.stats.undetected to c.neutral,
                ),
            )
            StatRow("Malicious", report.stats.malicious, c.danger)
            StatRow("Suspicious", report.stats.suspicious, c.warning)
            StatRow("Harmless", report.stats.harmless, c.success)
            StatRow("Undetected", report.stats.undetected, c.neutral)
            if (report.stats.notCompleted > 0) StatRow("No verdict (timeout / failure / unsupported)", report.stats.notCompleted, c.neutral)
            StatRow("Total engines", report.totalEngines, MaterialTheme.colorScheme.onSurface)
        }
    }

    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionHeader("File information")
            KeyValueRow("File name", report.fileName)
            KeyValueRow("File size", Formatters.bytes(report.fileSize))
            KeyValueRow("File type", report.fileType)
            KeyValueRow("Scan date", Formatters.dateTime(report.analysisDate))
            KeyValueRow("Status", report.analysisStatus.replaceFirstChar { it.uppercase() })
            Row(verticalAlignment = Alignment.Top) {
                KeyValueRow("SHA-256", report.sha256, Modifier.weight(1f), mono = true)
                CopyHashButton(report.sha256)
            }
        }
    }

    if (report.origin == ReportOrigin.EXISTING_REPORT) {
        InfoBanner(
            BannerKind.Info,
            "Existing VirusTotal report",
            "VirusTotal already knew this file, so nothing was uploaded. The results are from ${Formatters.dateTime(report.analysisDate)}. You can request a fresh analysis below.",
        )
        OutlinedButton(onClick = { onRescan(report) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
            Text("  Request fresh analysis")
        }
    }
    Text(
        "Results reflect what VirusTotal's engines reported at the time of analysis. Niro Antivirus scans only the files you choose and does not provide real-time protection.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = { onDelete(report) }, modifier = Modifier.fillMaxWidth()) { Text("Remove from history") }
}

@Composable
private fun CopyHashButton(sha: String) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    IconButton(onClick = {
        clipboard.setText(AnnotatedString(sha))
        Toast.makeText(context, "SHA-256 copied", Toast.LENGTH_SHORT).show()
    }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy SHA-256", modifier = Modifier.size(18.dp)) }
}

@Composable
private fun StatRow(label: String, value: Int, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, Modifier.padding(start = 10.dp).weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value.toString(), style = MaterialTheme.typography.titleSmall, color = color)
    }
}

private fun LazyGridScope.vendorSection(
    report: ScanReport,
    engines: List<EngineResult>,
    filter: VendorFilter,
    onFilter: (VendorFilter) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.sm)) {
            SectionHeader("Antivirus vendor results (${engines.size} of ${report.engines.size})")
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search vendors") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                VendorFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { onFilter(f) }, label = { Text(f.label) })
                }
            }
        }
    }
    if (engines.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            EmptyState(
                Icons.Outlined.Search,
                "No vendors to show",
                if (report.engines.isEmpty()) "VirusTotal returned no engine results for this file." else "No vendor matches the current filter.",
            )
        }
    } else {
        items(engines, key = { it.engineName }) { engine -> VendorCard(engine) }
    }
}

@Composable
private fun VendorCard(engine: EngineResult) {
    val c = Niro.colors
    val (label, fg, bg) = when (engine.category) {
        Category.MALICIOUS -> Triple("Malicious", c.danger, c.dangerContainer)
        Category.SUSPICIOUS -> Triple("Suspicious", c.warning, c.warningContainer)
        Category.HARMLESS -> Triple("Harmless", c.success, c.successContainer)
        Category.UNDETECTED -> Triple("Undetected", c.neutral, c.neutralContainer)
        "timeout", "confirmed-timeout" -> Triple("Timed out", c.neutral, c.neutralContainer)
        Category.FAILURE -> Triple("Failed", c.neutral, c.neutralContainer)
        Category.UNSUPPORTED -> Triple("Unsupported", c.neutral, c.neutralContainer)
        else -> Triple(engine.category.ifBlank { "Unknown" }, c.neutral, c.neutralContainer)
    }
    NiroCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
            VendorLogo(engine.engineName)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(engine.engineName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    engine.result ?: "No detection name",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = if (engine.result != null) FontFamily.Monospace else FontFamily.Default),
                    color = if (engine.result != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    engine.engineVersion?.let { "v$it" },
                    engine.engineUpdate?.let { "updated ${formatEngineUpdate(it)}" },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            StatusPill(label, fg, bg)
        }
    }
}

/** VirusTotal reports engine updates as `yyyyMMdd`; show them as `yyyy-MM-dd`. */
internal fun formatEngineUpdate(raw: String): String =
    if (raw.length == 8 && raw.all { it.isDigit() }) "${raw.substring(0, 4)}-${raw.substring(4, 6)}-${raw.substring(6, 8)}" else raw
