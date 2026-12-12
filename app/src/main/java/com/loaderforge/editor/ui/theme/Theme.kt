package com.loaderforge.editor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ForgeColors = darkColorScheme(
    primary = Color(0xFFFFB35C),
    onPrimary = Color(0xFF161006),
    primaryContainer = Color(0xFF3A2811),
    onPrimaryContainer = Color(0xFFFFDFB9),
    secondary = Color(0xFF8FD3B6),
    onSecondary = Color(0xFF082016),
    secondaryContainer = Color(0xFF163A2C),
    onSecondaryContainer = Color(0xFFB5F0D3),
    tertiary = Color(0xFF8DB9FF),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF11151D),
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1B202A),
    onSurfaceVariant = Color(0xFFAAB4C4),
    outline = Color(0xFF39414F),
    outlineVariant = Color(0xFF252C38),
    error = Color(0xFFFF7A7A),
    onError = Color(0xFF2A0606),
    errorContainer = Color(0xFF3D1515),
    onErrorContainer = Color(0xFFFFD7D7)
)

@Composable
fun LoaderForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ForgeColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
