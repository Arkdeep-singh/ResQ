package com.example.resqv2.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = ResQRedPrimary,
    onPrimary = Color.White,
    primaryContainer = ResQRedLight,
    onPrimaryContainer = ResQTextPrimary,
    secondary = ResQRedDark,
    onSecondary = Color.White,
    background = ResQBackground,
    onBackground = ResQTextPrimary,
    surface = ResQCardBackground,
    onSurface = ResQTextPrimary,
    surfaceVariant = ResQSecondaryBackground,
    onSurfaceVariant = ResQTextSecondary,
    outline = ResQBorder,
    error = ResQErrorRed
)

private val DarkColorScheme = darkColorScheme(
    primary = ResQRedPrimary,
    onPrimary = Color.White,
    primaryContainer = ResQRedDark,
    onPrimaryContainer = Color.White,
    secondary = ResQRedLight,
    onSecondary = Color.Black,
    background = Color(0xFF191919),
    onBackground = Color(0xFFFFF9F7),
    surface = Color(0xFF222222),
    onSurface = Color(0xFFFFF9F7),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFCCCCCC),
    outline = Color(0xFF444444),
    error = ResQErrorRed
)

@Composable
fun ResQV2Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
