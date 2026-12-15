package com.shortsmaker.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val StudioBackground = Color(0xFF0E0F14)
val StudioSurface = Color(0xFF161822)
val StudioSurfaceVariant = Color(0xFF212434)
val ShortsCrimson = Color(0xFFFF2E54)
val ShortsCrimsonContainer = Color(0xFF471221)
val ElectricCyan = Color(0xFF00E5FF)
val WarmGold = Color(0xFFFFD166)
val MintSuccess = Color(0xFF2EE59D)
val TextPrimary = Color(0xFFF5F6FA)
val TextSecondary = Color(0xFFA0A5B9)
val OutlineSubtle = Color(0xFF2E3247)

private val ShortsDarkColorScheme = darkColorScheme(
    primary = ShortsCrimson,
    onPrimary = Color.White,
    primaryContainer = ShortsCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = ElectricCyan,
    onSecondary = Color(0xFF002026),
    secondaryContainer = Color(0xFF11323A),
    onSecondaryContainer = Color(0xFFB5F4FF),
    tertiary = WarmGold,
    onTertiary = Color(0xFF281C00),
    background = StudioBackground,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2D0000)
)

private val ShortsTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun ShortsMakerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ShortsDarkColorScheme,
        typography = ShortsTypography,
        content = content
    )
}
