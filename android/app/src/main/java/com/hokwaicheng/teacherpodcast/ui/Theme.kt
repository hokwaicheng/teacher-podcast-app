package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Appearance choice persisted in SharedPreferences (see AppState). */
enum class ThemeMode(val label: String) {
    Light("浅色"),
    Dark("深色"),
    System("跟随系统"),
}

// A 克制留白 dark counterpart: near-black ink ground, vermilion accent.
private val NightColors = darkColorScheme(
    primary = Color(0xFFF2F1EA),
    onPrimary = Color(0xFF141412),
    primaryContainer = Color(0xFF26261F),
    onPrimaryContainer = Color(0xFFF2F1EA),
    secondary = Color(0xFFE88A52),
    onSecondary = Color(0xFF1B1208),
    secondaryContainer = Color(0xFF3A2415),
    onSecondaryContainer = Color(0xFFF0C9A8),
    background = Color(0xFF141412),
    onBackground = Color(0xFFF2F1EA),
    surface = Color(0xFF1C1C19),
    onSurface = Color(0xFFF2F1EA),
    surfaceVariant = Color(0xFF26261F),
    onSurfaceVariant = Color(0xFFB8B8AC),
    outline = Color(0xFF4A4A40),
    outlineVariant = Color(0xFF33332B),
)

// A 克制留白 (design-demos/A): paper white, ink black, vermilion
// only on progress and hot counts; hairline lists, no heavy cards.
private val LedgerColors = lightColorScheme(
    primary = Color(0xFF1B1B18),
    onPrimary = Color(0xFFFCFCF9),
    primaryContainer = Color(0xFFF1F0E8),
    onPrimaryContainer = Color(0xFF1B1B18),
    secondary = Color(0xFFB4552D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3D8),
    onSecondaryContainer = Color(0xFF6E2F14),
    background = Color(0xFFFCFCF9),
    onBackground = Color(0xFF1B1B18),
    surface = Color(0xFFFCFCF9),
    onSurface = Color(0xFF1B1B18),
    surfaceVariant = Color(0xFFF1F0E8),
    onSurfaceVariant = Color(0xFF6E6E66),
    outline = Color(0xFFDDDCD2),
    outlineVariant = Color(0xFFECEBE2),
)

// Large type by default: the teacher reads and taps one-handed.
private val LargeTypography = Typography(
    headlineMedium = TextStyle(fontSize = 27.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
    titleLarge = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 25.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
)

@Composable
fun TeacherPodcastTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) NightColors else LedgerColors,
        typography = LargeTypography,
        content = content,
    )
}
