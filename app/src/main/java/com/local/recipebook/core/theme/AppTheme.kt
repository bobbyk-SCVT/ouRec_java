package com.local.recipebook.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val LocalThemeTokens = staticCompositionLocalOf { BuiltInThemes.HighContrastDark }

@Composable
fun AppTheme(
    tokens: ThemeTokens = BuiltInThemes.HighContrastDark,
    content: @Composable () -> Unit
) {
    val onAccent = if (tokens.accent.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White

    val colorScheme = if (tokens.isDark) {
        darkColorScheme(
            background = tokens.background,
            surface = tokens.surface,
            surfaceVariant = tokens.surfaceElevated,
            primary = tokens.accent,
            secondary = tokens.accent,
            outline = tokens.border,
            onPrimary = onAccent,
            onSecondary = onAccent,
            onBackground = tokens.textPrimary,
            onSurface = tokens.textPrimary,
            onSurfaceVariant = tokens.textSecondary
        )
    } else {
        lightColorScheme(
            background = tokens.background,
            surface = tokens.surface,
            surfaceVariant = tokens.surfaceElevated,
            primary = tokens.accent,
            secondary = tokens.accent,
            outline = tokens.border,
            onPrimary = onAccent,
            onSecondary = onAccent,
            onBackground = tokens.textPrimary,
            onSurface = tokens.textPrimary,
            onSurfaceVariant = tokens.textSecondary
        )
    }

    CompositionLocalProvider(LocalThemeTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}