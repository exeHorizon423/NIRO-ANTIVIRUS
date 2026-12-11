package com.niro.antivirus.feature.scan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.niro.antivirus.core.Formatters
import com.niro.antivirus.data.storage.BrowserEntry
import com.niro.antivirus.data.storage.BrowserRoot
import com.niro.antivirus.data.storage.StorageAccess
import com.niro.antivirus.designsystem.BannerKind
import com.niro.antivirus.designsystem.EmptyState
import com.niro.antivirus.designsystem.InfoBanner
import com.niro.antivirus.designsystem.LocalUiMode
import com.niro.antivirus.designsystem.Niro
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.SkeletonBox
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.UiMode
import com.niro.antivirus.designsystem.contentMaxWidth
import com.niro.antivirus.domain.model.ScanTarget
import com.niro.antivirus.feature.storage.StorageRequester
import com.niro.antivirus.feature.storage.rememberStorageRequester

@Composable
fun BrowserScreen(
    vm: BrowserViewModel,
    onBack: () -> Unit,
    onFileSelected: (ScanTarget) -> Unit,
) {
    val state by vm.state.collectAsState()
    val desktop = LocalUiMode.current == UiMode.Desktop
    val requester = rememberStorageRequester(onResult = { vm.refreshRoots() })
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { vm.refreshRoots() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshRoots() }
    BackHandler(enabled = state.path.isNotEmpty()) { vm.up() }

    NiroScreen(
        title = "Niro file browser",
        onBack = { if (!vm.up()) onBack() },
    ) {
        Box(
            Modifier.fillMaxSize().onPreviewKeyEvent { e ->
                when {
                    e.type == KeyEventType.KeyDown && e.isCtrlPressed && e.key == Key.F -> {
                        runCatching { searchFocus.requestFocus() }
                        true
                    }
                    e.type == KeyEventType.KeyDown && e.key == Key.Escape && state.path.isNotEmpty() -> {
                        vm.up()
                        true
                    }
                    else -> false
                }
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = contentMaxWidth()).fillMaxSize().padding(horizontal = Space.lg)) {
                if (state.path.isEmpty()) {
                    RootList(state.roots, requester, onOpen = vm::openRoot)
                } else {
                    Breadcrumbs(state.path.map { it.label }, onCrumb = vm::goToCrumb)
                    Toolbar(state, vm, searchFocus)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            state.loading -> ListSkeleton()
                            state.error != null -> Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                                InfoBanner(BannerKind.Warning, "Folder not available", state.error.orEmpty())
                                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                    OutlinedButton(onClick = vm::reload) { Text("Retry") }
                                    OutlinedButton(onClick = requester.pickFolder) { Text("Choose a folder") }
                                }
                            }
                            state.visible.isEmpty() -> EmptyState(
                                if (state.query.isBlank()) Icons.Outlined.FolderOpen else Icons.Outlined.Search,
                                if (state.query.isBlank()) "This folder is empty" else "No matches",
                                if (state.query.isBlank()) "There are no files or folders here." else "Nothing in this folder matches \"${state.query}\".",
                            )
                            else -> FileList(
                                entries = state.visible,
                                desktop = desktop,
                                state = state,
                                onSort = vm::setSort,
                                onClick = { entry ->
                                    if (entry.isDirectory) vm.openFolder(entry) else onFileSelected(vm.targetFor(entry))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RootList(roots: List<BrowserRoot>, requester: StorageRequester, onOpen: (BrowserRoot) -> Unit) {
    val context = LocalContext.current
    val mode = StorageAccess.mode()
    Column(
        Modifier.fillMaxSize().padding(top = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        if (roots.isEmpty()) {
            EmptyState(
                Icons.Outlined.Lock,
                "Storage access needed",
                when (mode) {
                    StorageAccess.Mode.LEGACY_PERMISSION -> "Allow storage access to browse your files here, or use the Android file picker instead."
                    StorageAccess.Mode.SCOPED_FOLDERS -> "Android 10 limits file access. Choose a folder to browse it here, or use the Android file picker instead."
                    StorageAccess.Mode.ALL_FILES -> "Allow \"All files access\" or choose a folder to browse it here. The Android file picker works without either."
                },
                action = {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        if (mode != StorageAccess.Mode.SCOPED_FOLDERS) {
                            Button(onClick = requester.requestAccess) {
                                Text(if (mode == StorageAccess.Mode.ALL_FILES) "Allow all files access" else "Allow storage access")
                            }
                        }
                        OutlinedButton(onClick = requester.pickFolder) { Text("Choose a folder") }
                    }
                },
            )
        } else {
            Text("Locations", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            roots.forEach { root ->
                NiroCard(Modifier.fillMaxWidth(), onClick = { onOpen(root) }) {
                    Row(Modifier.padding(Space.lg), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        Icon(Icons.Outlined.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
                        Text(root.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
                    }
                }
            }
            OutlinedButton(onClick = requester.pickFolder) { Text("Add another folder") }
            if (mode == StorageAccess.Mode.ALL_FILES && !StorageAccess.hasDirectAccess(context)) {
                OutlinedButton(onClick = requester.requestAccess) { Text("Allow all files access") }
            }
        }
    }
}

@Composable
private fun Breadcrumbs(labels: List<String>, onCrumb: (Int) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(labels) { scroll.animateScrollTo(scroll.maxValue) }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(vertical = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Storage",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { onCrumb(-1) }.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        labels.forEachIndexed { i, label ->
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (i == labels.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier.clickable { onCrumb(i) }.padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun Toolbar(state: BrowserUiState, vm: BrowserViewModel, focus: FocusRequester) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::setQuery,
            modifier = Modifier.weight(1f).focusRequester(focus),
            singleLine = true,
            placeholder = { Text("Search in this folder") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
        )
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.SwapVert, contentDescription = "Sort") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                SortKey.entries.forEach { key ->
                    DropdownMenuItem(
                        text = { Text(key.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        onClick = {
                            vm.setSort(key)
                            menu = false
                        },
                        trailingIcon = {
                            if (state.sort == key) {
                                Icon(if (state.ascending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward, null, Modifier.size(18.dp))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FileList(
    entries: List<BrowserEntry>,
    desktop: Boolean,
    state: BrowserUiState,
    onSort: (SortKey) -> Unit,
    onClick: (BrowserEntry) -> Unit,
) {
    NiroCard(Modifier.fillMaxSize()) {
        if (desktop) {
            TableHeader(state, onSort)
            HorizontalDivider(color = Niro.colors.border)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(entries, key = { it.location.toString() }) { entry ->
                if (desktop) TableRow(entry, onClick) else ListRow(entry, onClick)
                HorizontalDivider(color = Niro.colors.border.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun TableHeader(state: BrowserUiState, onSort: (SortKey) -> Unit) {
    @Composable
    fun Head(text: String, key: SortKey?, modifier: Modifier) {
        val active = key != null && state.sort == key
        Row(
            modifier.then(if (key != null) Modifier.clickable { onSort(key) } else Modifier).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            if (active) Icon(if (state.ascending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        Head("Name", SortKey.NAME, Modifier.weight(3f))
        Head("Type", null, Modifier.weight(1f))
        Head("Size", SortKey.SIZE, Modifier.weight(1f))
        Head("Modified", SortKey.DATE, Modifier.weight(1.6f))
    }
}

@Composable
private fun TableRow(entry: BrowserEntry, onClick: (BrowserEntry) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick(entry) }.padding(horizontal = Space.lg, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(3f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Icon(fileIcon(entry), null, tint = iconTint(entry), modifier = Modifier.size(22.dp))
            Text(entry.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(typeLabel(entry), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (entry.isDirectory) "-" else Formatters.bytes(entry.size), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(modified(entry), Modifier.weight(1.6f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ListRow(entry: BrowserEntry, onClick: (BrowserEntry) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick(entry) }.padding(horizontal = Space.lg, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(fileIcon(entry), null, tint = iconTint(entry), modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                typeLabel(entry),
                if (entry.isDirectory) null else Formatters.bytes(entry.size),
                modified(entry).takeIf { it != "-" },
            ).joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (entry.isDirectory) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ListSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        repeat(8) { SkeletonBox(Modifier.fillMaxWidth().height(48.dp), MaterialTheme.shapes.small) }
    }
}

private fun typeLabel(e: BrowserEntry): String = if (e.isDirectory) "Folder" else e.extension.uppercase().ifEmpty { "File" }

private fun modified(e: BrowserEntry): String = if (e.lastModified > 0) Formatters.dateTime(e.lastModified / 1000) else "-"

@Composable
private fun iconTint(e: BrowserEntry) =
    if (e.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

internal fun fileIcon(e: BrowserEntry): ImageVector {
    if (e.isDirectory) return Icons.Outlined.Folder
    return when (e.extension) {
        "apk", "xapk", "apks", "aab" -> Icons.Outlined.Android
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "jar" -> Icons.Outlined.FolderZip
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg" -> Icons.Outlined.Image
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Icons.Outlined.Movie
        "mp3", "wav", "flac", "ogg", "m4a", "aac" -> Icons.Outlined.MusicNote
        "pdf" -> Icons.Outlined.PictureAsPdf
        "doc", "docx", "txt", "rtf", "odt", "xls", "xlsx", "ppt", "pptx", "csv" -> Icons.Outlined.Description
        "exe", "dll", "bat", "cmd", "sh", "js", "py", "ps1", "vbs", "msi", "so" -> Icons.Outlined.Code
        else -> Icons.Outlined.InsertDriveFile
    }
}
