package com.auraring.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AuraColors {
    val Background = Color(0xFF07080C)
    val Surface = Color(0xFF11131A)
    val SurfaceElevated = Color(0xFF191C26)
    val SurfaceBorder = Color(0xFF222634)

    val Teal = Color(0xFF34D399)       // Calm Sage Mint
    val Cyan = Color(0xFF60A5FA)       // Soft Sky Blue
    val Coral = Color(0xFFFB7185)      // Warm Rose
    val Amber = Color(0xFFFBBF24)      // Warm Gold
    val Violet = Color(0xFF818CF8)     // Soft Indigo
    val Emerald = Color(0xFF4ADE80)    // Healthy Green

    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
}

private val AuraDarkScheme = darkColorScheme(
    primary = AuraColors.Teal,
    onPrimary = Color(0xFF052E16),
    secondary = AuraColors.Violet,
    onSecondary = Color(0xFF1E1B4B),
    tertiary = AuraColors.Cyan,
    background = AuraColors.Background,
    onBackground = AuraColors.TextPrimary,
    surface = AuraColors.Surface,
    onSurface = AuraColors.TextPrimary,
    surfaceVariant = AuraColors.SurfaceElevated,
    onSurfaceVariant = AuraColors.TextSecondary,
    error = AuraColors.Coral,
    outline = AuraColors.SurfaceBorder
)

private val AuraTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 34.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp)
)

@Composable
fun AuraRingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkScheme,
        typography = AuraTypography,
        content = content
    )
}
