package com.hydro.salimvand.ui.theme

import androidx.compose.material3.MaterialTheme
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

/** اپلیکیشن همیشه با پالت روشن نمایش داده می‌شود، مستقل از تم سیستم. */
@Composable
fun SalimvandTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppColors provides LightAppColors) {
        MaterialTheme(
            colorScheme = LightScheme,
            typography = AppTypography,
            content = content
        )
    }
}
