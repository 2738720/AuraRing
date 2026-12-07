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
    val Background = Color(0xFF0F1115)
    val Surface = Color(0xFF171A21)
    val SurfaceElevated = Color(0xFF21252F)
    val SurfaceBorder = Color(0xFF2E3442)

    val Teal = Color(0xFF6DD58C)       // Material 3 Sage Primary
    val Cyan = Color(0xFF8AB4F8)       // Material 3 Soft Blue Secondary
    val Coral = Color(0xFFF28B82)      // Material 3 Soft Red/Coral
    val Amber = Color(0xFFFDD663)      // Material 3 Warm Amber
    val Violet = Color(0xFFC58AF9)     // Material 3 Lavender Tertiary
    val Emerald = Color(0xFF81C995)    // Material 3 Healthy Green

    val TextPrimary = Color(0xFFE3E5EA)
    val TextSecondary = Color(0xFFA0A5B1)
    val TextMuted = Color(0xFF707584)
}

private val AuraDarkScheme = darkColorScheme(
    primary = AuraColors.Teal,
    onPrimary = Color(0xFF062E16),
    primaryContainer = Color(0xFF1D442B),
    onPrimaryContainer = Color(0xFFC4EED0),
    secondary = AuraColors.Cyan,
    onSecondary = Color(0xFF062E6F),
    secondaryContainer = Color(0xFF1F3557),
    onSecondaryContainer = Color(0xFFD3E3FD),
    tertiary = AuraColors.Violet,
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
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
)

@Composable
fun AuraRingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkScheme,
        typography = AuraTypography,
        content = content
    )
}
