package com.niro.antivirus.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.niro.antivirus.designsystem.Niro
import com.niro.antivirus.designsystem.NiroBackdrop
import com.niro.antivirus.designsystem.NiroShieldLogo
import com.niro.antivirus.designsystem.NiroTheme
import com.niro.antivirus.designsystem.Space
import com.niro.antivirus.designsystem.UiMode
import com.niro.antivirus.domain.repository.AppSettings
import com.niro.antivirus.domain.repository.ThemeChoice
import com.niro.antivirus.feature.history.HistoryScreen
import com.niro.antivirus.feature.history.HistoryViewModel
import com.niro.antivirus.feature.history.ReportViewModel
import com.niro.antivirus.feature.home.HomeScreen
import com.niro.antivirus.feature.legal.LegalScreen
import com.niro.antivirus.feature.legal.LicensesScreen
import com.niro.antivirus.feature.onboarding.ApiKeyViewModel
import com.niro.antivirus.feature.onboarding.OnboardingScreen
import com.niro.antivirus.feature.report.ReportScreen
import com.niro.antivirus.feature.scan.BrowserScreen
import com.niro.antivirus.feature.scan.BrowserViewModel
import com.niro.antivirus.feature.scan.DetailsScreen
import com.niro.antivirus.feature.scan.FileScanScreen
import com.niro.antivirus.feature.scan.ScanFlowViewModel
import com.niro.antivirus.feature.scan.ScanningScreen
import com.niro.antivirus.feature.settings.SettingsScreen
import com.niro.antivirus.feature.settings.SettingsViewModel
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SCAN = "scan"
    const val BROWSER = "browser"
    const val DETAILS = "details"
    const val SCANNING = "scanning"
    const val REPORT = "report/{id}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val LEGAL = "legal"
    const val LICENSES = "licenses"
    fun report(id: String) = "report/$id"
}

/** Root composable: waits for saved settings, applies the theme and layout mode, then shows navigation. */
@Composable
fun NiroRoot(mainVm: MainViewModel) {
    val settings by mainVm.settings.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val s = settings
    if (s == null) {
        NiroTheme(darkTheme = systemDark) { NiroBackdrop {} }
        return
    }
    val dark = when (s.theme) {
        ThemeChoice.SYSTEM -> systemDark
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    }
    NiroTheme(darkTheme = dark, uiMode = if (s.desktopMode) UiMode.Desktop else UiMode.Mobile) {
        AppNavigation(s, mainVm)
    }
}

@Composable
private fun AppNavigation(settings: AppSettings, mainVm: MainViewModel) {
    val context = LocalContext.current
    val container = context.container
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val start = remember { if (settings.onboardingCompleted) Routes.HOME else Routes.ONBOARDING }

    val scanVm: ScanFlowViewModel = viewModel(factory = viewModelFactory { ScanFlowViewModel(container) })
    val browserVm: BrowserViewModel = viewModel(factory = viewModelFactory { BrowserViewModel(container) })
    val historyVm: HistoryViewModel = viewModel(factory = viewModelFactory { HistoryViewModel(container) })
    val settingsVm: SettingsViewModel = viewModel(factory = viewModelFactory { SettingsViewModel(container) })
    val onboardingKeyVm: ApiKeyViewModel = viewModel(key = "onboarding-key", factory = viewModelFactory { ApiKeyViewModel(container) })
    val settingsKeyVm: ApiKeyViewModel = viewModel(key = "settings-key", factory = viewModelFactory { ApiKeyViewModel(container) })

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    val systemPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scanVm.selectUri(uri)
            nav.navigate(Routes.DETAILS)
        }
    }

    val go: (String) -> Unit = { r -> nav.navigate(r) { launchSingleTop = true } }
    val sidebarGo: (String) -> Unit = { r ->
        if (r == Routes.HOME) {
            nav.popBackStack(Routes.HOME, inclusive = false)
        } else {
            nav.navigate(r) {
                popUpTo(Routes.HOME)
                launchSingleTop = true
            }
        }
    }
    val showSidebar = settings.desktopMode && route != null && route != Routes.ONBOARDING

    Row(Modifier.fillMaxSize()) {
        if (showSidebar) Sidebar(route.orEmpty(), sidebarGo)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            NavHost(
                navController = nav,
                startDestination = start,
                enterTransition = { fadeIn(tween(240)) + slideInHorizontally(tween(260)) { it / 14 } },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(240)) },
                popExitTransition = { fadeOut(tween(160)) + slideOutHorizontallyCompat() },
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onboardingKeyVm, onFinished = {
                        mainVm.completeOnboarding()
                        nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    })
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        onFileScan = { go(Routes.SCAN) },
                        onSettings = { go(Routes.SETTINGS) },
                        onLegal = { go(Routes.LEGAL) },
                        onLicenses = { go(Routes.LICENSES) },
                    )
                }
                composable(Routes.SCAN) {
                    FileScanScreen(
                        history = historyVm,
                        onBack = { nav.popBackStack() },
                        onSystemPicker = { systemPicker.launch(arrayOf("*/*")) },
                        onBrowser = { go(Routes.BROWSER) },
                        onOpenReport = { go(Routes.report(it)) },
                        onAllHistory = { go(Routes.HISTORY) },
                    )
                }
                composable(Routes.BROWSER) {
                    BrowserScreen(
                        vm = browserVm,
                        onBack = { nav.popBackStack() },
                        onFileSelected = { target ->
                            scanVm.select(target)
                            go(Routes.DETAILS)
                        },
                    )
                }
                composable(Routes.DETAILS) {
                    DetailsScreen(scanVm, onBack = { nav.popBackStack() }, onUploadConfirmed = { go(Routes.SCANNING) })
                }
                composable(Routes.SCANNING) {
                    ScanningScreen(
                        vm = scanVm,
                        onCompleted = { id ->
                            scanVm.resetScanState()
                            nav.navigate(Routes.report(id)) { popUpTo(Routes.SCAN) }
                        },
                        onBack = { nav.popBackStack() },
                        onOpenSettings = { go(Routes.SETTINGS) },
                    )
                }
                composable(Routes.REPORT, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backEntry ->
                    val id = backEntry.arguments?.getString("id").orEmpty()
                    val reportVm: ReportViewModel = viewModel(key = "report-$id", factory = viewModelFactory { ReportViewModel(container, id) })
                    val state by reportVm.state.collectAsState()
                    ReportScreen(
                        state = state,
                        desktop = settings.desktopMode,
                        onBack = { nav.popBackStack() },
                        onRescan = { report ->
                            scanVm.rescan(report)
                            go(Routes.SCANNING)
                        },
                        onDelete = { report ->
                            scope.launch { container.history.delete(report.id) }
                            nav.popBackStack()
                        },
                    )
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(historyVm, onBack = { nav.popBackStack() }, onOpen = { go(Routes.report(it)) })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        vm = settingsVm,
                        apiKeyVm = settingsKeyVm,
                        onBack = { nav.popBackStack() },
                        onDesktopMode = mainVm::setDesktopMode,
                        onTheme = mainVm::setTheme,
                        onPrivacy = { go(Routes.LEGAL) },
                        onLicenses = { go(Routes.LICENSES) },
                    )
                }
                composable(Routes.LEGAL) { LegalScreen(onBack = { nav.popBackStack() }) }
                composable(Routes.LICENSES) { LicensesScreen(onBack = { nav.popBackStack() }) }
            }
        }
    }
}

private fun slideOutHorizontallyCompat() =
    androidx.compose.animation.slideOutHorizontally(tween(220)) { it / 14 }

/** Desktop Mode navigation sidebar: full width on wide windows, a compact icon rail on narrow ones. */
@Composable
private fun Sidebar(route: String, onNavigate: (String) -> Unit) {
    val expanded = LocalConfiguration.current.screenWidthDp >= 840
    val selected = when (route) {
        Routes.HOME -> Routes.HOME
        Routes.SETTINGS -> Routes.SETTINGS
        Routes.LEGAL -> Routes.LEGAL
        Routes.LICENSES -> Routes.LICENSES
        else -> Routes.SCAN
    }
    Row(Modifier.fillMaxHeight()) {
        Column(
            Modifier
                .width(if (expanded) 248.dp else 76.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .systemBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                NiroShieldLogo(size = 36.dp)
                if (expanded) Text("Niro", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(Space.sm))
            SidebarItem(Icons.Outlined.Home, "Home", selected == Routes.HOME, expanded) { onNavigate(Routes.HOME) }
            SidebarItem(Icons.Outlined.Shield, "File Scan", selected == Routes.SCAN, expanded) { onNavigate(Routes.SCAN) }
            SidebarItem(Icons.Outlined.Settings, "Settings", selected == Routes.SETTINGS, expanded) { onNavigate(Routes.SETTINGS) }
            SidebarItem(Icons.Outlined.Gavel, "Terms & Privacy Policy", selected == Routes.LEGAL, expanded) { onNavigate(Routes.LEGAL) }
            SidebarItem(Icons.Outlined.Source, "Open Source Licenses", selected == Routes.LICENSES, expanded) { onNavigate(Routes.LICENSES) }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Niro.colors.border))
    }
}

@Composable
private fun SidebarItem(icon: ImageVector, label: String, selected: Boolean, expanded: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            if (expanded) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}
