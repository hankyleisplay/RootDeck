package com.hankyleisplay.rootdeck.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.hankyleisplay.rootdeck.domain.model.ThemeMode

@Immutable
data class RootDeckExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val ringStart: Color,
    val ringMid: Color,
    val ringEnd: Color,
    val ringTrack: Color,
    val cardBorder: Color,
    val heroGlow: Color,
    val isDark: Boolean,
)

private val DarkExtendedColors = RootDeckExtendedColors(
    success = EmeraldSuccessDark,
    successContainer = EmeraldSuccessContainerDark,
    warning = AmberWarningDark,
    warningContainer = AmberWarningContainerDark,
    ringStart = Color(0xFF06B6D4),
    ringMid = Color(0xFF22D3EE),
    ringEnd = Color(0xFF60A5FA),
    ringTrack = Color(0xFF1A2D4D),
    cardBorder = Color(0xFF203456),
    heroGlow = Color(0xFF0E3B55),
    isDark = true,
)

private val LightExtendedColors = RootDeckExtendedColors(
    success = EmeraldSuccessLight,
    successContainer = EmeraldSuccessContainerLight,
    warning = AmberWarningLight,
    warningContainer = AmberWarningContainerLight,
    ringStart = Color(0xFF0284C7),
    ringMid = Color(0xFF06B6D4),
    ringEnd = Color(0xFF0D9488),
    ringTrack = Color(0xFFD5E3F2),
    cardBorder = Color(0xFFD2E0EE),
    heroGlow = Color(0xFFD6F1FA),
    isDark = false,
)

val LocalRootDeckColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanPrimaryContainer,
    onPrimaryContainer = CyanOnPrimaryContainer,
    secondary = BlueSecondary,
    onSecondary = BlueOnSecondary,
    secondaryContainer = BlueSecondaryContainer,
    onSecondaryContainer = BlueOnSecondaryContainer,
    tertiary = TealTertiary,
    onTertiary = TealOnTertiary,
    tertiaryContainer = TealTertiaryContainer,
    onTertiaryContainer = TealOnTertiaryContainer,
    error = RoseError,
    onError = RoseOnError,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseOnErrorContainer,
    background = NavyBackground,
    onBackground = DarkOnSurface,
    surface = NavySurface,
    onSurface = DarkOnSurface,
    surfaceVariant = NavySurfaceContainerHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = NavySurfaceContainerLowest,
    surfaceContainerLow = NavySurfaceContainerLow,
    surfaceContainer = NavySurfaceContainer,
    surfaceContainerHigh = NavySurfaceContainerHigh,
    surfaceContainerHighest = NavySurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = LightCyanOnPrimary,
    primaryContainer = LightCyanPrimaryContainer,
    onPrimaryContainer = LightCyanOnPrimaryContainer,
    secondary = LightBlueSecondary,
    onSecondary = LightBlueOnSecondary,
    secondaryContainer = LightBlueSecondaryContainer,
    onSecondaryContainer = LightBlueOnSecondaryContainer,
    tertiary = LightTealTertiary,
    onTertiary = LightTealOnTertiary,
    tertiaryContainer = LightTealTertiaryContainer,
    onTertiaryContainer = LightTealOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = ArcticBackground,
    onBackground = LightOnSurface,
    surface = ArcticSurface,
    onSurface = LightOnSurface,
    surfaceVariant = ArcticSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = ArcticSurfaceContainerLowest,
    surfaceContainerLow = ArcticSurfaceContainerLow,
    surfaceContainer = ArcticSurfaceContainer,
    surfaceContainerHigh = ArcticSurfaceContainerHigh,
    surfaceContainerHighest = ArcticSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

object RootDeckThemeDefaults {
    val colors: RootDeckExtendedColors
        @Composable get() = LocalRootDeckColors.current
}

@Composable
fun RootDeckTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalRootDeckColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RootDeckTypography,
            content = content,
        )
    }
}
