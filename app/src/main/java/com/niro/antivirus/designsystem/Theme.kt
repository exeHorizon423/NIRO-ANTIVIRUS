package com.niro.antivirus.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Layout mode: the normal phone layout or the desktop-style layout (sidebar, split panes, tables). */
enum class UiMode { Mobile, Desktop }

val LocalUiMode = compositionLocalOf { UiMode.Mobile }

/** Window width buckets used for responsive layouts. */
enum class WidthClass { Compact, Medium, Expanded }

@Composable
fun currentWidthClass(): WidthClass {
    val w = LocalConfiguration.current.screenWidthDp
    return when {
        w < 600 -> WidthClass.Compact
        w < 840 -> WidthClass.Medium
        else -> WidthClass.Expanded
    }
}

/** Spacing scale (dp) used everywhere so spacing stays consistent. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Semantic colours that Material 3 has no slot for. */
@Immutable
data class NiroColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val neutral: Color,
    val neutralContainer: Color,
    val accent: Color,
    val gradientTop: Color,
    val gradientBottom: Color,
    val border: Color,
)

private val LightNiro = NiroColors(
    success = Color(0xFF1E8E5E), successContainer = Color(0xFFDDF4E9),
    warning = Color(0xFF9A6200), warningContainer = Color(0xFFFFEFCF),
    danger = Color(0xFFC62F36), dangerContainer = Color(0xFFFCE3E4),
    neutral = Color(0xFF5B6B80), neutralContainer = Color(0xFFE6ECF3),
    accent = Color(0xFF1E6FE0),
    gradientTop = Color(0xFFE3F4FA), gradientBottom = Color(0xFFF5F8FB),
    border = Color(0xFFD5DEE9),
)

private val DarkNiro = NiroColors(
    success = Color(0xFF4CD6A0), successContainer = Color(0xFF0F3B2C),
    warning = Color(0xFFF5B94A), warningContainer = Color(0xFF3F2E0A),
    danger = Color(0xFFFF7378), dangerContainer = Color(0xFF47161A),
    neutral = Color(0xFF9FB0C6), neutralContainer = Color(0xFF1B2840),
    accent = Color(0xFF6AA8FF),
    gradientTop = Color(0xFF0E2236), gradientBottom = Color(0xFF08101C),
    border = Color(0xFF26364F),
)

val LocalNiroColors = staticCompositionLocalOf { LightNiro }

object Niro {
    val colors: NiroColors @Composable get() = LocalNiroColors.current
}

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0B6E8A), onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F1F8), onPrimaryContainer = Color(0xFF00313D),
    secondary = Color(0xFF3F5A73), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE7F2), onSecondaryContainer = Color(0xFF0E2233),
    tertiary = Color(0xFF1E6FE0), onTertiary = Color.White,
    background = Color(0xFFF5F8FB), onBackground = Color(0xFF0E1726),
    surface = Color.White, onSurface = Color(0xFF0E1726),
    surfaceVariant = Color(0xFFE8EEF5), onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFEBF0F6), surfaceContainerHigh = Color(0xFFE4EAF2),
    surfaceContainerHighest = Color(0xFFDCE4EE),
    outline = Color(0xFF8795A8), outlineVariant = Color(0xFFD5DEE9),
    error = Color(0xFFC62F36), onError = Color.White,
    errorContainer = Color(0xFFFCE3E4), onErrorContainer = Color(0xFF410006),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF4FD8EB), onPrimary = Color(0xFF00323C),
    primaryContainer = Color(0xFF0F3D4A), onPrimaryContainer = Color(0xFFBDEFF8),
    secondary = Color(0xFFA9C0D8), onSecondary = Color(0xFF12283B),
    secondaryContainer = Color(0xFF223850), onSecondaryContainer = Color(0xFFD6E5F5),
    tertiary = Color(0xFF6AA8FF), onTertiary = Color(0xFF002D6B),
    background = Color(0xFF08101C), onBackground = Color(0xFFE4EBF5),
    surface = Color(0xFF0F1A2B), onSurface = Color(0xFFE4EBF5),
    surfaceVariant = Color(0xFF182437), onSurfaceVariant = Color(0xFFA2B1C6),
    surfaceContainerLowest = Color(0xFF060C16), surfaceContainerLow = Color(0xFF0C1626),
    surfaceContainer = Color(0xFF122033), surfaceContainerHigh = Color(0xFF182840),
    surfaceContainerHighest = Color(0xFF1F314C),
    outline = Color(0xFF6C7D94), outlineVariant = Color(0xFF26364F),
    error = Color(0xFFFF7378), onError = Color(0xFF4A0008),
    errorContainer = Color(0xFF47161A), onErrorContainer = Color(0xFFFFDAD9),
)

private val NiroShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private fun niroTypography(): Typography {
    val base = Typography()
    val sans = FontFamily.SansSerif
    fun TextStyle.niro(weight: FontWeight, tracking: Double = 0.0) =
        copy(fontFamily = sans, fontWeight = weight, letterSpacing = tracking.sp)
    return base.copy(
        displayMedium = base.displayMedium.niro(FontWeight.Bold, -0.5),
        headlineLarge = base.headlineLarge.niro(FontWeight.Bold, -0.4),
        headlineMedium = base.headlineMedium.niro(FontWeight.SemiBold, -0.3),
        headlineSmall = base.headlineSmall.niro(FontWeight.SemiBold, -0.2),
        titleLarge = base.titleLarge.niro(FontWeight.SemiBold, -0.1),
        titleMedium = base.titleMedium.niro(FontWeight.SemiBold, 0.1),
        titleSmall = base.titleSmall.niro(FontWeight.Medium, 0.1),
        bodyLarge = base.bodyLarge.niro(FontWeight.Normal, 0.1),
        bodyMedium = base.bodyMedium.niro(FontWeight.Normal, 0.1),
        bodySmall = base.bodySmall.niro(FontWeight.Normal, 0.2),
        labelLarge = base.labelLarge.niro(FontWeight.SemiBold, 0.3),
        labelMedium = base.labelMedium.niro(FontWeight.Medium, 0.4),
        labelSmall = base.labelSmall.niro(FontWeight.Medium, 0.5),
    )
}

@Composable
fun NiroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    uiMode: UiMode = UiMode.Mobile,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(
        LocalNiroColors provides if (darkTheme) DarkNiro else LightNiro,
        LocalUiMode provides uiMode,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = niroTypography(),
            shapes = NiroShapes,
            content = content,
        )
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
