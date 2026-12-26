package com.hydro.salimvand.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** دسترسی به توکن‌های برند در هر کامپوزبل: LocalAppColors.current */
val LocalAppColors = staticCompositionLocalOf { LightAppColors }

private val LightScheme = lightColorScheme(
    primary = LightAppColors.primary,
    onPrimary = LightAppColors.primaryFg,
    primaryContainer = LightAppColors.brand100,
    onPrimaryContainer = LightAppColors.brand900,
    secondary = LightAppColors.brand600,
    onSecondary = Color.White,
    secondaryContainer = LightAppColors.brand50,
    onSecondaryContainer = LightAppColors.brand900,
    background = LightAppColors.background,
    onBackground = LightAppColors.text,
    surface = LightAppColors.surface,
    onSurface = LightAppColors.text,
    surfaceContainer = LightAppColors.surface,
    surfaceContainerHigh = LightAppColors.surface2,
    surfaceContainerHighest = LightAppColors.surface3,
    surfaceContainerLow = LightAppColors.surface2,
    surfaceContainerLowest = LightAppColors.background,
    surfaceVariant = LightAppColors.surface3,
    onSurfaceVariant = LightAppColors.text2,
    outline = LightAppColors.border2,
    outlineVariant = LightAppColors.border,
    error = LightAppColors.danger,
    onError = Color.White,
    errorContainer = LightAppColors.dangerSoft,
    onErrorContainer = LightAppColors.danger,
    scrim = Color(0xFF071C30)
)

private val DarkScheme = darkColorScheme(
    primary = DarkAppColors.primary,
    onPrimary = DarkAppColors.primaryFg,
    primaryContainer = DarkAppColors.brand900,
    onPrimaryContainer = DarkAppColors.brand100,
    secondary = DarkAppColors.brand400,
    onSecondary = DarkAppColors.brand950,
    secondaryContainer = DarkAppColors.surface3,
    onSecondaryContainer = DarkAppColors.brand100,
    background = DarkAppColors.background,
    onBackground = DarkAppColors.text,
    surface = DarkAppColors.surface,
    onSurface = DarkAppColors.text,
    surfaceContainer = DarkAppColors.surface,
    surfaceContainerHigh = DarkAppColors.surface2,
    surfaceContainerHighest = DarkAppColors.surface3,
    surfaceContainerLow = DarkAppColors.surface2,
    surfaceContainerLowest = DarkAppColors.background,
    surfaceVariant = DarkAppColors.surface3,
    onSurfaceVariant = DarkAppColors.text2,
    outline = DarkAppColors.border2,
    outlineVariant = DarkAppColors.border,
    error = DarkAppColors.danger,
    onError = DarkAppColors.brand950,
    errorContainer = DarkAppColors.dangerSoft,
    onErrorContainer = DarkAppColors.danger,
    scrim = Color(0xFF071C30)
)

@Composable
fun SalimvandTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val appColors = if (darkTheme) DarkAppColors else LightAppColors
    val scheme = if (darkTheme) DarkScheme else LightScheme
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
