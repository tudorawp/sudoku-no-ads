package com.sudokunoads.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Editorial serene palette faithful to the screenshots
val BrandBlue = Color(0xFF1D5EE0)
val BrandBlueDark = Color(0xFF174BB5)
val BrandBlueSoft = Color(0xFFEAF1FF)
val LightCanvas = Color(0xFFF7F9FC)
val LightSurface = Color(0xFFFFFFFF)
val LightInk = Color(0xFF222933)
val LightMuted = Color(0xFF7B8594)
val LightDivider = Color(0xFFE9EEF5)

val DarkCanvas = Color(0xFF0F141C)
val DarkSurface = Color(0xFF18202C)
val DarkInk = Color(0xFFEBF0F7)
val DarkMuted = Color(0xFF93A0B4)
val DarkDivider = Color(0xFF273243)

val AccentGreen = Color(0xFF27AE60)
val AccentAmber = Color(0xFFF09D2B)
val AccentRed = Color(0xFFE03E36)
val AccentMint = Color(0xFF42C5AD)
val ArrowsCardTop = Color(0xFFF3C68F)
val ArrowsCardBottom = Color(0xFFD9985A)
val DailyCardTop = Color(0xFFEBF7FB)
val DailyCardBottom = Color(0xFFDCECF6)

val SerifFont = FontFamily.Serif
val SansFont = FontFamily.SansSerif

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueSoft,
    onPrimaryContainer = BrandBlue,
    secondary = AccentMint,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = LightMuted,
    outlineVariant = LightDivider,
    error = AccentRed
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5D94FF),
    onPrimary = Color(0xFF0B1933),
    primaryContainer = Color(0xFF1E3254),
    onPrimaryContainer = Color(0xFFD4E3FF),
    secondary = AccentMint,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = Color(0xFF222C3B),
    onSurfaceVariant = DarkMuted,
    outlineVariant = DarkDivider,
    error = Color(0xFFFF6B6B)
)

private val EditorialTypography = Typography(
    displaySmall = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = SansFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = SansFont, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = SansFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun SudokuNoAdsTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = EditorialTypography,
        content = content
    )
}
