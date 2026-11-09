package com.kiseki.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = KisekiColors.Primary,
    onPrimary = KisekiColors.OnPrimary,
    background = KisekiColors.Background,
    onBackground = KisekiColors.OnBackground,
    surface = KisekiColors.Surface,
    onSurface = KisekiColors.OnSurface,
    onSurfaceVariant = KisekiColors.OnSurfaceVariant,
    outline = KisekiColors.Outline,
    outlineVariant = KisekiColors.OutlineVariant,
    error = KisekiColors.Error,
    secondary = KisekiColors.Secondary
)

@Composable
fun KisekiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = KisekiTypography,
        content = content
    )
}
