package dev.lainaux.prism.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PrismColors {
    val Ink = Color(0xFF08090D)
    val InkRaised = Color(0xFF101319)
    val Accent = Color(0xFF6C8CFF)
    val AccentWarm = Color(0xFFFF7AB6)
    val AccentCool = Color(0xFF48E0C0)
    val TextPrimary = Color(0xFFF4F6FB)
    val TextSecondary = Color(0xA6F4F6FB)
    val TextTertiary = Color(0x66F4F6FB)
    val Danger = Color(0xFFFF6B6B)
    val Success = Color(0xFF4ADE80)
    val Warning = Color(0xFFFFC46B)
}

private val PrismTypography = Typography(
    displayLarge = TextStyle(fontSize = 42.sp, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.2).sp),
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
)

@Composable
fun PrismTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = PrismColors.Accent,
            onPrimary = Color.White,
            background = PrismColors.Ink,
            onBackground = PrismColors.TextPrimary,
            surface = PrismColors.InkRaised,
            onSurface = PrismColors.TextPrimary,
            error = PrismColors.Danger,
        ),
        typography = PrismTypography,
        content = content,
    )
}
