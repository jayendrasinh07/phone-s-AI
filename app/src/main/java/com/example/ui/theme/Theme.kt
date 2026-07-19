package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ElegantDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2D7FF9), // Electric Blue
    onPrimary = Color.White,
    primaryContainer = Color(0x1F2D7FF9),
    onPrimaryContainer = Color(0xFF2D7FF9),
    secondary = Color(0xFF1A3A6B),
    onSecondary = Color(0xFFE0E0E0),
    background = Color(0xFF0B0F17), // Deep dark background
    onBackground = Color(0xFFE0E0E0),
    surface = Color(0x0DFFFFFF), // Semi-translucent glass card
    onSurface = Color(0xFFE0E0E0),
    surfaceVariant = Color(0x1AFFFFFF),
    onSurfaceVariant = Color(0xFFE0E0E0),
    outline = Color(0x1AFFFFFF),
    error = Color(0xFFFF3366)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force dark theme for the Elegant Dark experience
    dynamicColor: Boolean = false, // Disable dynamic colors to maintain branding integrity
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ElegantDarkColorScheme,
        typography = Typography,
        content = content
    )
}
