package com.gnos.origin.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme()

/** Near-black, warm paper tones matching the Claude screenshots. */
private val ClaudeDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD97757),
    onPrimary = Color(0xFF1B1918),
    primaryContainer = Color(0xFF2C2927),
    onPrimaryContainer = Color(0xFFF2F0EB),
    secondary = Color(0xFFC4BDB2),
    secondaryContainer = Color(0xFF2E2C29),
    onSecondaryContainer = Color(0xFFF2F0EB),
    tertiary = Color(0xFFD9B8A0),
    background = Color(0xFF181818),
    onBackground = Color(0xFFF2F0EB),
    surface = Color(0xFF181818),
    onSurface = Color(0xFFF2F0EB),
    surfaceVariant = Color(0xFF2A2927),
    onSurfaceVariant = Color(0xFFB9B6AF),
    outline = Color(0xFF4A4845),
    outlineVariant = Color(0xFF34322F),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2A0A08),
)

@Composable
fun GnosTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ClaudeDarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
