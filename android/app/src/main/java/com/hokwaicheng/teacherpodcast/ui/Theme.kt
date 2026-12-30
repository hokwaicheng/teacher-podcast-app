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

// Deep-green night palette: restrained off-white / mint / gold,
// easy on the eyes at night. Secondary text keeps enough contrast.
private val NightColors = darkColorScheme(
    primary = Color(0xFF8FC7AC),
    onPrimary = Color(0xFF0E2A20),
    primaryContainer = Color(0xFF1E3D33),
    onPrimaryContainer = Color(0xFFBFE3D2),
    secondary = Color(0xFFC89B5E),
    onSecondary = Color(0xFF2A1E08),
    secondaryContainer = Color(0xFF3A2E18),
    onSecondaryContainer = Color(0xFFE8CF9F),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFF0EBDD),
    surface = Color(0xFF16211C),
    onSurface = Color(0xFFF0EBDD),
    surfaceVariant = Color(0xFF1E2E26),
    onSurfaceVariant = Color(0xFFC3CFC0),
    outline = Color(0xFF46564B),
    outlineVariant = Color(0xFF2C3A31),
)

// Ledger skin (账本皮肤): rice-paper background, deep green, gold.
private val LedgerColors = lightColorScheme(
    primary = Color(0xFF2F5D50),
    onPrimary = Color(0xFFF5F1E8),
    primaryContainer = Color(0xFFDCE8DF),
    onPrimaryContainer = Color(0xFF1E3D33),
    secondary = Color(0xFF9A7434),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF0E2C8),
    onSecondaryContainer = Color(0xFF4A360F),
    background = Color(0xFFF5F1E8),
    onBackground = Color(0xFF22312A),
    surface = Color(0xFFFBF8F0),
    onSurface = Color(0xFF22312A),
    surfaceVariant = Color(0xFFEAE2D0),
    onSurfaceVariant = Color(0xFF43564B),
    outline = Color(0xFF8A9A8C),
    outlineVariant = Color(0xFFD8CDB2),
)

// Large type by default: the teacher reads and taps one-handed.
private val LargeTypography = Typography(
    headlineMedium = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp),
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp),
    titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    bodyLarge = TextStyle(fontSize = 19.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    labelMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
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
