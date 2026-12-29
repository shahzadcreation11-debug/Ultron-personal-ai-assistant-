package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.AppThemeMode
import com.example.model.UltronTab

@Immutable
data class UltronPalette(
    val isDark: Boolean = true,
    val bgBase: Color,
    val ambientTop: Color,
    val ambientBottom: Color,
    val accent: Color,
    val accentBright: Color,
    val accentGlow: Color,
    val cardFill: Color,
    val cardBorder: Color,
    val pillStart: Color,
    val pillEnd: Color,
    val onAccent: Color = Color.White,
    val textPrimary: Color = Color.White,
    val textSecondary: Color = Color(0xFFE0EAFF),
    val textMuted: Color = Color(0xFF9EB0D4),
    val barBgTop: Color = Color(0x9E050914),
    val barBgBottom: Color = Color(0xC2050914),
    val drawerBg: Color = Color(0xEB050914),
    val dialogBg: Color = Color(0xEB0B1224),
    val composerFill: Color = Color(0x620B152C),
    val chipFill: Color = Color(0x40101D36),
)

// DARK LIGHTNING LIQUID GLASS PALETTES
val RedUltronPalette = UltronPalette(
    isDark = true,
    bgBase = ObsidianBg,
    ambientTop = UltronRedAmbient,
    ambientBottom = UltronBlueAmbient,
    accent = UltronRed,
    accentBright = UltronRedBright,
    accentGlow = UltronRedGlow,
    cardFill = GlassSurface,
    cardBorder = GlassBorder,
    pillStart = UltronPillGradStart,
    pillEnd = UltronPillGradEnd,
)

val BluePhotoPalette = UltronPalette(
    isDark = true,
    bgBase = PhotoBg,
    ambientTop = PhotoAmbientTop,
    ambientBottom = PhotoAmbientBottom,
    accent = PhotoAccent,
    accentBright = PhotoAccentBright,
    accentGlow = Color(0xAA00D4FF),
    cardFill = PhotoGlassFill,
    cardBorder = PhotoGlassBorder,
    pillStart = Color(0xFF007BFF),
    pillEnd = Color(0xFF00EEFF),
)

val YellowVideoPalette = UltronPalette(
    isDark = true,
    bgBase = VideoBg,
    ambientTop = VideoAmbientTop,
    ambientBottom = VideoAmbientBottom,
    accent = VideoAccent,
    accentBright = VideoAccentBright,
    accentGlow = Color(0xAAFFD600),
    cardFill = VideoGlassFill,
    cardBorder = VideoGlassBorder,
    pillStart = Color(0xFFFFB700),
    pillEnd = Color(0xFFFFF24A),
    onAccent = Color(0xFF1A1404),
)

// LIGHT CRYSTAL LIQUID GLASS PALETTES
val LightRedUltronPalette = UltronPalette(
    isDark = false,
    bgBase = Color(0xFFEEF3FC),
    ambientTop = Color(0xFFFFB8C8),
    ambientBottom = Color(0xFFB5DCFF),
    accent = Color(0xFFE60032),
    accentBright = Color(0xFFFF1744),
    accentGlow = Color(0x88FF1744),
    cardFill = Color(0xA6FFFFFF),
    cardBorder = Color(0xD9FFFFFF),
    pillStart = Color(0xFFFF1744),
    pillEnd = Color(0xFF0088FF),
    onAccent = Color.White,
    textPrimary = Color(0xFF0A1224),
    textSecondary = Color(0xFF283652),
    textMuted = Color(0xFF566685),
    barBgTop = Color(0xC2FFFFFF),
    barBgBottom = Color(0xDEEEF4FF),
    drawerBg = Color(0xF0F4F7FE),
    dialogBg = Color(0xF7F7FAFF),
    composerFill = Color(0xB8FFFFFF),
    chipFill = Color(0x99EBF2FF),
)

val LightBluePhotoPalette = UltronPalette(
    isDark = false,
    bgBase = Color(0xFFEAF5FF),
    ambientTop = Color(0xFF9AD8FF),
    ambientBottom = Color(0xFFA0F4FF),
    accent = Color(0xFF0077E6),
    accentBright = Color(0xFF0099FF),
    accentGlow = Color(0x8800A2FF),
    cardFill = Color(0xA6FFFFFF),
    cardBorder = Color(0xD980DEFF),
    pillStart = Color(0xFF007BFF),
    pillEnd = Color(0xFF00C8FF),
    onAccent = Color.White,
    textPrimary = Color(0xFF081A33),
    textSecondary = Color(0xFF213C5E),
    textMuted = Color(0xFF527092),
    barBgTop = Color(0xC2F4FAFF),
    barBgBottom = Color(0xDEEAF5FF),
    drawerBg = Color(0xF0F0F8FF),
    dialogBg = Color(0xF7F4FAFF),
    composerFill = Color(0xB8FFFFFF),
    chipFill = Color(0x99E3F3FF),
)

val LightYellowVideoPalette = UltronPalette(
    isDark = false,
    bgBase = Color(0xFFFBF7E8),
    ambientTop = Color(0xFFFFE57F),
    ambientBottom = Color(0xFFFFF3B0),
    accent = Color(0xFFD99B00),
    accentBright = Color(0xFFFFC400),
    accentGlow = Color(0x88FFD600),
    cardFill = Color(0xB0FFFFFF),
    cardBorder = Color(0xE0FFE066),
    pillStart = Color(0xFFFFAB00),
    pillEnd = Color(0xFFFFE135),
    onAccent = Color(0xFF1A1404),
    textPrimary = Color(0xFF261C02),
    textSecondary = Color(0xFF4F3E10),
    textMuted = Color(0xFF7B6730),
    barBgTop = Color(0xC8FFFBF0),
    barBgBottom = Color(0xE0FBF7E8),
    drawerBg = Color(0xF2FFFDF5),
    dialogBg = Color(0xF7FFFDF5),
    composerFill = Color(0xB8FFFFFF),
    chipFill = Color(0x99FFF7DC),
)

val LocalUltronPalette = staticCompositionLocalOf { RedUltronPalette }

fun paletteForTab(tab: UltronTab, isDark: Boolean = true): UltronPalette = when (tab) {
    UltronTab.PHOTO_AI -> if (isDark) BluePhotoPalette else LightBluePhotoPalette
    UltronTab.VIDEO -> if (isDark) YellowVideoPalette else LightYellowVideoPalette
    UltronTab.ULTRON, UltronTab.APPS -> if (isDark) RedUltronPalette else LightRedUltronPalette
}

@Composable
fun UltronTheme(
    activeTab: UltronTab = UltronTab.ULTRON,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.AUTO -> isSystemInDarkTheme()
    }
    val palette = paletteForTab(activeTab, isDark)
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = UltronCyan,
            onSecondary = ObsidianDeep,
            background = palette.bgBase,
            onBackground = palette.textPrimary,
            surface = GlassSurfaceStrong,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardFill,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = UltronRedBright,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = Color(0xFF0088B8),
            onSecondary = Color.White,
            background = palette.bgBase,
            onBackground = palette.textPrimary,
            surface = Color(0xEBFFFFFF),
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardFill,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = Color(0xFFD9002B),
            onError = Color.White,
        )
    }

    CompositionLocalProvider(LocalUltronPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UltronTypography,
            content = content,
        )
    }
}
