package com.nexus.music.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Pulled straight from the icon: obsidian body, cyan waveguide, violet/coral harmonic.
val Cyan = Color(0xFF22D3EE)
val Sky = Color(0xFF38BDF8)
val Violet = Color(0xFF8B5CF6)
val Coral = Color(0xFFF43F5E)
val Amber = Color(0xFFFB923C)

val Ink = Color(0xFF07090F)
val InkSoft = Color(0xFF0D1018)
val Panel = Color(0xFF12151F)
val PanelHigh = Color(0xFF1A1F2D)
val Hairline = Color(0x12FFFFFF)
val HairlineBright = Color(0x26FFFFFF)

val TextHigh = Color(0xFFF3F5FA)
val TextMid = Color(0xFF99A1B5)
val TextLow = Color(0xFF666E82)

val AccentBrush = Brush.linearGradient(listOf(Cyan, Sky, Violet))
val WarmBrush = Brush.linearGradient(listOf(Violet, Coral, Amber))

private val scheme = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF00222B),
    primaryContainer = Color(0xFF0E3A45),
    onPrimaryContainer = Color(0xFFCDF6FF),
    secondary = Violet,
    onSecondary = Color.White,
    tertiary = Coral,
    onTertiary = Color.White,
    background = Ink,
    onBackground = TextHigh,
    surface = Panel,
    onSurface = TextHigh,
    surfaceVariant = PanelHigh,
    onSurfaceVariant = TextMid,
    outline = Hairline,
    error = Coral,
    onError = Color.White,
)

private val typography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
        color = TextHigh,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        color = TextHigh,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextHigh,
    ),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = TextHigh),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, color = TextMid),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextHigh),
    labelMedium = TextStyle(fontSize = 12.sp, color = TextMid),
    // Small caps-ish section markers.
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        color = TextLow,
    ),
)

@Composable
fun NexusTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
