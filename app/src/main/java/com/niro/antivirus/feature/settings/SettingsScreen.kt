package com.niro.antivirus.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import com.niro.antivirus.app.AppContainer
import com.niro.antivirus.data.storage.StorageAccess
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroScreen
import com.niro.antivirus.designsystem.SectionHeader
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.domain.repository.AppSettings
import com.niro.antivirus.domain.repository.ThemeChoice
import com.niro.antivirus.feature.onboarding.ApiKeyViewModel
import com.niro.antivirus.feature.onboarding.ConnectionStatus
import com.niro.antivirus.feature.onboarding.KeyUiState
import com.niro.antivirus.feature.storage.rememberStorageRequester
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val _maskedKey = MutableStateFlow(container.apiKeyStore.masked())
    val maskedKey: StateFlow<String?> = _maskedKey

    fun refreshKey() {
        _maskedKey.value = container.apiKeyStore.masked()
    }

    fun removeKey() {
        container.apiKeyStore.clear()
        refreshKey()
    }

    fun clearHistory() {
        viewModelScope.launch { container.history.clear() }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    vm: SettingsViewModel,
    apiKeyVm: ApiKeyViewModel,
    onBack: () -> Unit,
    onDesktopMode: (Boolean) -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onPrivacy: () -> Unit,
    onLicenses: () -> Unit,
) {
    val context = LocalContext.current
    val masked by vm.maskedKey.collectAsState()
    var storageStatus by remember { mutableStateOf(StorageAccess.statusText(context)) }
    var keyDialog by rememberSaveable { mutableStateOf(false) }
    var confirmRemoveKey by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var aboutDialog by rememberSaveable { mutableStateOf(false) }
    var historyCleared by rememberSaveable { mutableStateOf(false) }

    val requester = rememberStorageRequester(onResult = { storageStatus = StorageAccess.statusText(context) })
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        storageStatus = StorageAccess.statusText(context)
        vm.refreshKey()
    }

    NiroScreen(title = "Settings", onBack = onBack) {
        CenteredContent(maxWidth = if (settings.desktopMode) 900.dp else 640.dp) {
            Group("VirusTotal") {
                Text("API key", style = MaterialTheme.typography.titleSmall)
                Text(
                    masked ?: "No key saved",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Button(onClick = { apiKeyVm.reset(); keyDialog = true }) { Text(if (masked == null) "Add key" else "Change key") }
                    if (masked != null) OutlinedButton(onClick = { confirmRemoveKey = true }) { Text("Remove key") }
                }
            }

            Group("Appearance") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Desktop Mode", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Sidebar navigation, split-screen reports and multi-column vendor results. A desktop-style layout inside this Android app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.desktopMode, onCheckedChange = onDesktopMode)
                }
                HorizontalDivider()
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    ThemeChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = settings.theme == choice,
                            onClick = { onTheme(choice) },
                            label = { Text(choice.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Group("Storage") {
                Text("Storage permission status", style = MaterialTheme.typography.titleSmall)
                Text(storageStatus, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Button(onClick = requester.requestAccess) { Text("Change storage access") }
                    OutlinedButton(onClick = requester.pickFolder) { Text("Grant a folder") }
                }
                Text(
                    "Niro never writes, moves or deletes your files. Without broad access you can still pick files with the Android file picker.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Group("Data and privacy") {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedButton(onClick = { confirmClear = true }) { Text("Clear scan history") }
                    OutlinedButton(onClick = onPrivacy) { Text("Privacy information") }
                }
                if (historyCleared) Text("Scan history cleared.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            Group("About") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Application version", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(appVersion(context), style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedButton(onClick = { aboutDialog = true }) { Text("About Niro Antivirus") }
                    OutlinedButton(onClick = onLicenses) { Text("Open Source Licenses") }
                }
            }
        }
    }

    if (keyDialog) {
        ApiKeyDialog(apiKeyVm, onDismiss = { keyDialog = false }, onSaved = {
            vm.refreshKey()
            keyDialog = false
        })
    }
    if (confirmRemoveKey) {
        AlertDialog(
            onDismissRequest = { confirmRemoveKey = false },
            title = { Text("Remove API key?") },
            text = { Text("Scanning stops working until you add a key again.") },
            confirmButton = { TextButton(onClick = { vm.removeKey(); confirmRemoveKey = false }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemoveKey = false }) { Text("Cancel") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear scan history?") },
            text = { Text("All saved reports will be deleted from this device. Your files are not touched.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    historyCleared = true
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    if (aboutDialog) {
        AlertDialog(
            onDismissRequest = { aboutDialog = false },
            title = { Text("Niro Antivirus") },
            text = {
                Text(
                    "Version ${appVersion(context)}\n\nNiro Antivirus lets you check files you choose with VirusTotal's antivirus engines. " +
                        "It is not a real-time, device-wide antivirus and cannot remove malware. " +
                        "Detection results come from third-party engines through VirusTotal.",
                )
            },
            confirmButton = { TextButton(onClick = { aboutDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        SectionHeader(title)
        NiroCard {
            Column(Modifier.fillMaxWidth().padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                content()
            }
        }
    }
}

@Composable
private fun ApiKeyDialog(vm: ApiKeyViewModel, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val state by vm.state.collectAsState()
    var key by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) { if (state is KeyUiState.Saved) onSaved() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("VirusTotal API key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                OutlinedTextField(
                    value = key,
                    onValueChange = {
                        key = it
                        if (state !is KeyUiState.Idle) vm.reset()
                    },
                    singleLine = true,
                    label = { Text("New API key") },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Show or hide key")
                        }
                    },
                )
                ConnectionStatus(state)
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.submit(key) }, enabled = key.isNotBlank() && state !is KeyUiState.Checking) { Text("Validate and save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun appVersion(context: android.content.Context): String = try {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.versionName ?: "unknown"
} catch (e: Exception) {
    "unknown"
}
