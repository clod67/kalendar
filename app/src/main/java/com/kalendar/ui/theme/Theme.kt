package com.kalendar.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Void = Color(0xFF070A11)
val Ink = Color(0xFF0B0E14)
val SurfaceDeep = Color(0xFF111725)
val SurfaceCard = Color(0xFF161D2C)
val SurfaceRaised = Color(0xFF1D2536)
val Outline = Color(0xFF2A3448)

val Violet = Color(0xFF7C5CFF)
val VioletSoft = Color(0xFF9E86FF)
val Mint = Color(0xFF2DE1C2)
val Amber = Color(0xFFFFB86B)
val Sky = Color(0xFF6BB8FF)
val Rose = Color(0xFFFF6B81)

val TextPrimary = Color(0xFFF3F5FB)
val TextSecondary = Color(0xFF98A3BE)
val TextMuted = Color(0xFF67718A)

private val KalendarColors = darkColorScheme(
    primary = Violet,
    onPrimary = Ink,
    primaryContainer = Color(0xFF2A2154),
    onPrimaryContainer = VioletSoft,
    secondary = Mint,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF10322C),
    onSecondaryContainer = Mint,
    tertiary = Amber,
    onTertiary = Ink,
    background = Ink,
    onBackground = TextPrimary,
    surface = SurfaceDeep,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceRaised,
    outline = Outline,
    outlineVariant = Color(0xFF1F2739),
    error = Rose,
    onError = Ink,
)

private val KalendarTypography = Typography(
    displayLarge = Typography().displayLarge.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1).sp,
    ),
    displaySmall = Typography().displaySmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = Typography().headlineMedium.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    headlineSmall = Typography().headlineSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = Typography().titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    titleMedium = Typography().titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    titleSmall = Typography().titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodyLarge = Typography().bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = Typography().bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = Typography().bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = Typography().labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelMedium = Typography().labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 11.5.sp),
    labelSmall = Typography().labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 10.5.sp, letterSpacing = 0.6.sp),
)

@Composable
fun KalendarTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = KalendarColors,
        typography = KalendarTypography,
        content = content,
    )
}
