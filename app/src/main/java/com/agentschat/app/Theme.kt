package com.agentschat.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B6E5A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB7E9D9),
    onPrimaryContainer = Color(0xFF002019),
    secondary = Color(0xFF4B635B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE8DE),
    onSecondaryContainer = Color(0xFF072019),
    tertiary = Color(0xFF6A5E2F),
    tertiaryContainer = Color(0xFFF3E3A6),
    onTertiaryContainer = Color(0xFF221B00),
    background = Color(0xFFF4FBF7),
    onBackground = Color(0xFF161D1A),
    surface = Color(0xFFF4FBF7),
    onSurface = Color(0xFF161D1A),
    surfaceVariant = Color(0xFFDCE5E0),
    onSurfaceVariant = Color(0xFF404944),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9BD1C0),
    onPrimary = Color(0xFF003829),
    primaryContainer = Color(0xFF00513D),
    onPrimaryContainer = Color(0xFFB7E9D9),
    secondary = Color(0xFFB1CCC2),
    onSecondary = Color(0xFF21342D),
    secondaryContainer = Color(0xFF344B43),
    onSecondaryContainer = Color(0xFFCDE8DE),
    tertiary = Color(0xFFD6C785),
    tertiaryContainer = Color(0xFF514700),
    onTertiaryContainer = Color(0xFFF3E3A6),
    background = Color(0xFF0F1512),
    onBackground = Color(0xFFDEE4E0),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDEE4E0),
    surfaceVariant = Color(0xFF404944),
    onSurfaceVariant = Color(0xFFBFC9C3),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun AgentsChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
