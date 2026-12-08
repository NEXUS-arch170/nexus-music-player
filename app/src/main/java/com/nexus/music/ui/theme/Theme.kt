package com.nexus.music.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val Violet = Color(0xFF7C5CFF)
private val Teal = Color(0xFF4ED8C2)
private val Rose = Color(0xFFFF7A9C)
private val Ink = Color(0xFF0B0B10)
private val InkRaised = Color(0xFF15151F)

private val NexusDark = darkColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A1F5C),
    onPrimaryContainer = Color(0xFFE2DBFF),
    secondary = Teal,
    onSecondary = Color(0xFF00322B),
    tertiary = Rose,
    onTertiary = Color(0xFF3D0A1B),
    background = Ink,
    onBackground = Color(0xFFECEAF4),
    surface = Ink,
    onSurface = Color(0xFFECEAF4),
    surfaceVariant = InkRaised,
    onSurfaceVariant = Color(0xFFA8A4BE),
    outline = Color(0xFF3A3A4C),
)

private val NexusLight = lightColorScheme(
    primary = Color(0xFF5B3FD6),
    onPrimary = Color.White,
    secondary = Color(0xFF13897A),
    tertiary = Color(0xFFC94A6D),
    background = Color(0xFFFBFAFF),
    onBackground = Color(0xFF16151C),
    surface = Color(0xFFFBFAFF),
    onSurface = Color(0xFF16151C),
    surfaceVariant = Color(0xFFEDEAF6),
    onSurfaceVariant = Color(0xFF4A4758),
)

@Composable
fun NexusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) NexusDark else NexusLight
    val view = LocalView.current

    if (!view.isInEditMode) {
        val context = LocalContext.current
        SideEffect {
            (context as? Activity)?.window?.let { window ->
                window.statusBarColor = Color.Transparent.toArgb()
                window.navigationBarColor = Color.Transparent.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}
