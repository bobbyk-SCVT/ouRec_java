package com.local.recipebook.core.theme

import androidx.compose.ui.graphics.Color

data class ThemeTokens(
    val id: String,
    val name: String,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val timerActive: Color,
    val border: Color,
    val isDark: Boolean
)

object BuiltInThemes {
    val HighContrastDark = ThemeTokens(
        id = "high_contrast_dark",
        name = "High-Contrast Dark",
        background = Color(0xFF121417),
        surface = Color(0xFF1B1E23),
        surfaceElevated = Color(0xFF252A31),
        textPrimary = Color(0xFFF8F7F4),
        textSecondary = Color(0xFFB0B5BD),
        accent = Color(0xFFE07A5F),       // Warm terracotta/copper
        timerActive = Color(0xFFF2A65A),  // Glowing amber
        border = Color(0xFF323842),
        isDark = true
    )

    val OutdoorSunlight = ThemeTokens(
        id = "outdoor_sunlight",
        name = "Outdoor Sunlight",
        background = Color(0xFFFFFFFF),
        surface = Color(0xFFF3F4F6),
        surfaceElevated = Color(0xFFE5E7EB),
        textPrimary = Color(0xFF000000),
        textSecondary = Color(0xFF1F2937),
        accent = Color(0xFFC2410C),
        timerActive = Color(0xFFB45309),
        border = Color(0xFF111827),
        isDark = false
    )

    val WarmPaper = ThemeTokens(
        id = "warm_paper",
        name = "Warm Paper",
        background = Color(0xFFF6F1E7),
        surface = Color(0xFFEDE5D5),
        surfaceElevated = Color(0xFFE3D8C3),
        textPrimary = Color(0xFF2B241D),
        textSecondary = Color(0xFF5C4F42),
        accent = Color(0xFFB85D3B),
        timerActive = Color(0xFFC87D32),
        border = Color(0xFFC7B9A5),
        isDark = false
    )

    val NightVisionRed = ThemeTokens(
        id = "night_vision_red",
        name = "Campfire Night-Vision",
        background = Color(0xFF0A0202),
        surface = Color(0xFF160505),
        surfaceElevated = Color(0xFF240808),
        textPrimary = Color(0xFFFF4D4D),
        textSecondary = Color(0xFFB32424),
        accent = Color(0xFFFF2A2A),
        timerActive = Color(0xFFFF6B35),
        border = Color(0xFF4A0E0E),
        isDark = true
    )

    val all = listOf(HighContrastDark, OutdoorSunlight, WarmPaper, NightVisionRed)
}