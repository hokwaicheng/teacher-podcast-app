package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Deep-green night palette from the ledger skin (账本皮肤深色版):
// restrained off-white / teal / gold, easy on the eyes at night.
private val NightColors = darkColorScheme(
    primary = Color(0xFF8FC7AC),
    onPrimary = Color(0xFF0E2A20),
    secondary = Color(0xFFC89B5E),
    onSecondary = Color(0xFF2A1E08),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFF0EBDD),
    surface = Color(0xFF16211C),
    onSurface = Color(0xFFF0EBDD),
    surfaceVariant = Color(0xFF1E2E26),
    onSurfaceVariant = Color(0xFFB9C4B8),
    outline = Color(0xFF3A4A40),
)

// Large type by default: the teacher reads and taps one-handed at night.
private val LargeTypography = Typography(
    headlineMedium = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp),
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp),
    titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    bodyLarge = TextStyle(fontSize = 19.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    labelLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
)

@Composable
fun TeacherPodcastTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NightColors,
        typography = LargeTypography,
        content = content,
    )
}
