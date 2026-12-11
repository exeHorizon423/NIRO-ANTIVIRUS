package com.niro.antivirus.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.niro.antivirus.designsystem.CenteredContent
import com.niro.antivirus.designsystem.LocalUiMode
import com.niro.antivirus.designsystem.NiroBackdrop
import com.niro.antivirus.designsystem.NiroCard
import com.niro.antivirus.designsystem.NiroShieldLogo
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.UiMode
import com.niro.antivirus.designsystem.WidthClass
import com.niro.antivirus.designsystem.currentWidthClass

@Composable
fun HomeScreen(
    onFileScan: () -> Unit,
    onSettings: () -> Unit,
    onLegal: () -> Unit,
    onLicenses: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val wide = currentWidthClass() != WidthClass.Compact || LocalUiMode.current == UiMode.Desktop

    NiroBackdrop {
        Box(Modifier.systemBarsPadding().fillMaxWidth()) {
            CenteredContent(maxWidth = if (LocalUiMode.current == UiMode.Desktop) 1100.dp else 760.dp) {
                Spacer(Modifier.height(Space.sm))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    NiroShieldLogo(size = 40.dp)
                    Column {
                        Text("Niro Antivirus", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "File scanning powered by VirusTotal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                AnimatedVisibility(shown, enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 10 }) {
                    FileScanHero(onFileScan)
                }
                AnimatedVisibility(shown, enter = fadeIn(tween(650)) + slideInVertically(tween(650)) { it / 8 }) {
                    if (wide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                            NavTile(Icons.Outlined.Settings, "Settings", "API key, theme, Desktop Mode", onSettings, Modifier.weight(1f))
                            NavTile(Icons.Outlined.Gavel, "Terms & Privacy Policy", "How your data is handled", onLegal, Modifier.weight(1f))
                            NavTile(Icons.Outlined.Source, "Open Source Licenses", "Libraries used by Niro", onLicenses, Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            NavTile(Icons.Outlined.Settings, "Settings", "API key, theme, Desktop Mode", onSettings, Modifier.fillMaxWidth())
                            NavTile(Icons.Outlined.Gavel, "Terms & Privacy Policy", "How your data is handled", onLegal, Modifier.fillMaxWidth())
                            NavTile(Icons.Outlined.Source, "Open Source Licenses", "Libraries used by Niro", onLicenses, Modifier.fillMaxWidth())
                        }
                    }
                }
                Text(
                    "Niro scans only the files you choose. It is not real-time, device-wide protection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.sm),
                )
            }
        }
    }
}

@Composable
private fun FileScanHero(onClick: () -> Unit) {
    val brush = Brush.linearGradient(listOf(Color(0xFF0B6E8A), Color(0xFF1B55CC)))
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
    ) {
        Box(Modifier.background(brush)) {
            Row(
                Modifier.padding(Space.xl),
                horizontalArrangement = Arrangement.spacedBy(Space.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("File Scan", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Text(
                        "Check any file against dozens of antivirus engines before you open it.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    Spacer(Modifier.height(Space.sm))
                    Surface(shape = MaterialTheme.shapes.small, color = Color.White) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Scan a file", style = MaterialTheme.typography.labelLarge, color = Color(0xFF0B3D52))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = Color(0xFF0B3D52), modifier = Modifier.size(18.dp))
                        }
                    }
                }
                NiroShieldLogo(size = 96.dp)
            }
        }
    }
}

@Composable
private fun NavTile(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier) {
    NiroCard(modifier = modifier, onClick = onClick) {
        Row(Modifier.padding(Space.lg), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(8.dp).size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
