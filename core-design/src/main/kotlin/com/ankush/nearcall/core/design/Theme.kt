package com.ankush.nearcall.core.design

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NearCallPalette {
    val DeepNavy = Color(0xFF050D24)
    val MidnightBlue = Color(0xFF0A1B45)
    val OceanBlue = Color(0xFF1E3A8A)
    val RoyalBlue = Color(0xFF2563EB)
    val ElectricCyan = Color(0xFF38BDF8)
    val SoftSky = Color(0xFFBAE6FD)
    val LightIce = Color(0xFFEFF6FF)
    val GlassSurfaceDark = Color(0x18FFFFFF)
    val GlassBorderDark = Color(0x4094C5FF)
    val GlassSurfaceLight = Color(0xECFFFFFF)
    val EmeraldOnline = Color(0xFF10B981)
    val AmberGold = Color(0xFFF59E0B)
    val RoseAlert = Color(0xFFEF4444)
    val TextPrimaryDark = Color(0xFFF8FAFC)
    val TextMutedDark = Color(0xFFCBD5E1)
    val TextPrimaryLight = Color(0xFF0F172A)
    val TextMutedLight = Color(0xFF475569)
}

private val NearCallColorScheme = darkColorScheme(
    primary = NearCallPalette.RoyalBlue,
    onPrimary = Color.White,
    secondary = NearCallPalette.ElectricCyan,
    onSecondary = NearCallPalette.DeepNavy,
    tertiary = NearCallPalette.AmberGold,
    onTertiary = NearCallPalette.TextPrimaryLight,
    background = NearCallPalette.DeepNavy,
    onBackground = NearCallPalette.TextPrimaryDark,
    surface = NearCallPalette.MidnightBlue,
    onSurface = NearCallPalette.TextPrimaryDark,
    surfaceVariant = Color(0xFF132656),
    onSurfaceVariant = NearCallPalette.TextMutedDark,
    error = NearCallPalette.RoseAlert,
    onError = Color.White
)

private val NearCallTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 16.sp
    )
)

@Composable
fun NearCallTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NearCallColorScheme,
        typography = NearCallTypography
    ) {
        CompositionLocalProvider(
            LocalContentColor provides NearCallPalette.TextPrimaryDark,
            content = content
        )
    }
}
