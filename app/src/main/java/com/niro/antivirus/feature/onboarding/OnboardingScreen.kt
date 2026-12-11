package com.niro.antivirus.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.niro.antivirus.app.container
import com.niro.antivirus.data.storage.StorageAccess
import com.niro.antivirus.designsystem.BannerKind
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.InfoBanner
import com.niro.antivirus.designsystem.Niro
import com.niro.antivirus.designsystem.NiroBackdrop
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroShieldLogo
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.feature.storage.rememberStorageRequester

@Composable
fun OnboardingScreen(apiKeyVm: ApiKeyViewModel, onFinished: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(if (context.container.apiKeyStore.hasKey()) 1 else 0) }

    NiroBackdrop {
        Box(Modifier.systemBarsPadding().fillMaxWidth()) {
            CenteredContent(maxWidth = 560.dp) {
                Spacer(Modifier.height(Space.md))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    NiroShieldLogo(size = 44.dp)
                    Column {
                        Text("Niro Antivirus", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Quick setup",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StepIndicator(step)
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                    label = "onboarding-step",
                ) { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        when (s) {
                            0 -> ApiKeyStep(apiKeyVm, onNext = { step = 1 })
                            1 -> StorageStep(onNext = { step = 2 })
                            else -> FinishStep(onFinished)
                        }
                    }
                }
                Spacer(Modifier.height(Space.xl))
            }
        }
    }
}

@Composable
private fun StepIndicator(step: Int) {
    val labels = listOf("API key", "Storage", "Privacy")
    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, label ->
            val active = i <= step
            Box(
                Modifier.size(22.dp).clip(CircleShape)
                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${i + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (i == step) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (i < labels.lastIndex) {
                Box(Modifier.weight(1f).height(1.dp).background(Niro.colors.border))
            }
        }
    }
}

@Composable
private fun ApiKeyStep(vm: ApiKeyViewModel, onNext: () -> Unit) {
    val state by vm.state.collectAsState()
    var key by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    val saved = state is KeyUiState.Saved

    Text("Connect VirusTotal", style = MaterialTheme.typography.headlineMedium)
    Text(
        "Niro checks files with VirusTotal using your personal API key. Sign in at virustotal.com, open your profile and copy the key from the API key section.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            OutlinedTextField(
                value = key,
                onValueChange = {
                    key = it
                    if (state !is KeyUiState.Idle) vm.reset()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("VirusTotal API key") },
                singleLine = true,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (visible) "Hide key" else "Show key",
                        )
                    }
                },
            )
            ConnectionStatus(state)
            Text(
                "The key is encrypted with the Android Keystore and stored only on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (saved) {
                Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
            } else {
                Button(
                    onClick = { vm.submit(key) },
                    enabled = key.isNotBlank() && state !is KeyUiState.Checking,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Validate and save") }
            }
        }
    }
}

@Composable
internal fun ConnectionStatus(state: KeyUiState) {
    when (state) {
        KeyUiState.Idle -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Niro.colors.neutral))
            Text("Not connected", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        KeyUiState.Checking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Checking connection to VirusTotal...", style = MaterialTheme.typography.bodyMedium)
        }
        is KeyUiState.Saved -> InfoBanner(
            if (state.note == null) BannerKind.Success else BannerKind.Warning,
            if (state.note == null) "Connected" else "Key saved",
            state.note ?: "VirusTotal accepted your API key.",
        )
        KeyUiState.Invalid -> InfoBanner(
            BannerKind.Error,
            "Invalid API key",
            "VirusTotal rejected this key. Check that you copied the whole key without spaces.",
        )
        is KeyUiState.Error -> InfoBanner(BannerKind.Error, "Could not verify the key", state.message)
    }
}

@Composable
private fun StorageStep(onNext: () -> Unit) {
    val context = LocalContext.current
    var requested by rememberSaveable { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var granted by remember { mutableStateOf(StorageAccess.isOnboardingSatisfied(context)) }
    val mode = StorageAccess.mode()

    fun evaluate() {
        granted = StorageAccess.isOnboardingSatisfied(context)
        if (requested) {
            if (granted) onNext() else denied = true
        }
    }

    val requester = rememberStorageRequester(onResult = { evaluate() })
    // Detect changes made on the system settings page as soon as the user returns to the app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { evaluate() }
    LaunchedEffect(Unit) { granted = StorageAccess.isOnboardingSatisfied(context) }

    Text("Storage access", style = MaterialTheme.typography.headlineMedium)
    Text(
        when (mode) {
            StorageAccess.Mode.LEGACY_PERMISSION ->
                "Allow storage access so Niro's file browser can open the files on your phone. Niro only reads files you pick."
            StorageAccess.Mode.SCOPED_FOLDERS ->
                "Android 10 uses scoped storage. Grant a folder (for example your main storage) and Niro's file browser can open it. Niro only reads files you pick."
            StorageAccess.Mode.ALL_FILES ->
                "Android 11 and newer needs the \"All files access\" setting for Niro's own file browser. It is optional: the system file picker works without it. Niro only reads files you pick."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (granted) {
        InfoBanner(BannerKind.Success, "Access granted", "Storage access is already available.")
    }
    if (denied && !granted) {
        InfoBanner(
            BannerKind.Warning,
            "Access not granted",
            when (mode) {
                StorageAccess.Mode.LEGACY_PERMISSION ->
                    "Open the app settings, choose Permissions, then Storage and allow access. You can also continue and use the system file picker."
                StorageAccess.Mode.SCOPED_FOLDERS ->
                    "Choose a folder and tap \"Use this folder\" at the bottom of the picker. You can also continue and use the system file picker."
                StorageAccess.Mode.ALL_FILES ->
                    "On the settings page, switch on \"Allow access to manage all files\" for Niro Antivirus, then come back. You can also continue and use the system file picker."
            },
        )
        if (mode == StorageAccess.Mode.LEGACY_PERMISSION) {
            TextButton(onClick = requester.openAppSettings) { Text("Open app settings") }
        }
    }
    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Button(
                onClick = {
                    requested = true
                    denied = false
                    requester.requestAccess()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Internal Storage Permission") }
            OutlinedButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
            Text(
                "Continue skips this step. You can change storage access later in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FinishStep(onFinished: () -> Unit) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    Text("Before you start", style = MaterialTheme.typography.headlineMedium)
    NiroCard {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Bullet("Niro scans only the files you choose. It is not a real-time, device-wide antivirus.")
            Bullet("Niro first looks up the file's SHA-256 hash on VirusTotal. Only if VirusTotal does not know the file is it uploaded, and only after you confirm.")
            Bullet("Uploaded files may be shared by VirusTotal with security vendors. Never upload private or confidential files.")
            Bullet("A clean result is not a guarantee that a file is safe.")
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = agreed, onCheckedChange = { agreed = it })
        Text(
            "I understand this and accept the Terms of Service and Privacy Policy (available any time in the app).",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
    Button(onClick = onFinished, enabled = agreed, modifier = Modifier.fillMaxWidth()) { Text("Start using Niro") }
}

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
